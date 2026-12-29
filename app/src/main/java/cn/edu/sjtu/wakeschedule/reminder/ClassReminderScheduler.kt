package cn.edu.sjtu.wakeschedule.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cn.edu.sjtu.wakeschedule.MainActivity
import cn.edu.sjtu.wakeschedule.R
import cn.edu.sjtu.wakeschedule.data.AppDatabase
import cn.edu.sjtu.wakeschedule.data.ThemePreferencesRepository
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class NextReminderInfo(
    val triggerDateTime: LocalDateTime,
    val classStartDateTime: LocalDateTime,
    val courses: List<CourseEntity>,
    val timeRangeText: String,
    val minutesBefore: Int
)

object ClassReminderScheduler {

    const val CHANNEL_ID = "wake_class_reminders"
    const val ACTION_CLASS_REMINDER = "cn.edu.sjtu.wakeschedule.ACTION_CLASS_REMINDER"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_CONTENT = "extra_content"
    private const val ALARM_REQUEST_CODE = 7701

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "上课提醒通知",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "课前 0–30 分钟发送上课时间、课程名称与教室提醒"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * 纯函数计算从 now 起未来 14 天内最近一次待触发的上课提醒（便于单元测试与 UI 实时预览）
     */
    fun findNextReminderOccurrence(
        schedule: ScheduleEntity,
        slots: List<TimeSlotEntity>,
        courses: List<CourseEntity>,
        minutesBefore: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): NextReminderInfo? {
        if (courses.isEmpty()) return null
        val safeMinutes = minutesBefore.coerceIn(0, 30)
        val slotMap = slots.associateBy { it.nodeIndex }
        val startDate = LocalDate.ofEpochDay(schedule.startDateEpochDay)
        val alignedStartMonday = startDate.minusDays((startDate.dayOfWeek.value - 1).toLong())

        val minTrigger = now.plusSeconds(3)
        val candidates = mutableListOf<Triple<LocalDateTime, LocalDateTime, CourseEntity>>()

        for (dayOffset in 0L..13L) {
            val date = now.toLocalDate().plusDays(dayOffset)
            val diffDays = ChronoUnit.DAYS.between(alignedStartMonday, date)
            if (diffDays < 0) continue
            val week = (diffDays / 7).toInt() + 1
            if (week !in 1..schedule.totalWeeks) continue

            val dow = date.dayOfWeek.value
            val dayCourses = courses.filter { it.dayOfWeek == dow && it.isActiveInWeek(week) }
            for (course in dayCourses) {
                val startMin = course.resolveStartMinute(slotMap)
                val classStart = LocalDateTime.of(
                    date,
                    LocalTime.of((startMin / 60).coerceIn(0, 23), startMin % 60)
                )
                val triggerAt = classStart.minusMinutes(safeMinutes.toLong())
                if (triggerAt.isAfter(minTrigger)) {
                    candidates += Triple(triggerAt, classStart, course)
                }
            }
        }

        if (candidates.isEmpty()) return null
        val earliestTrigger = candidates.minOf { it.first }
        val matching = candidates.filter { it.first == earliestTrigger }
        val firstCourse = matching.first().third
        val sMin = firstCourse.resolveStartMinute(slotMap)
        val eMin = firstCourse.resolveEndMinute(slotMap)
        val rangeText = "${TimeSlotEntity.formatMinute(sMin)}-${TimeSlotEntity.formatMinute(eMin)}"

        return NextReminderInfo(
            triggerDateTime = earliestTrigger,
            classStartDateTime = matching.first().second,
            courses = matching.map { it.third },
            timeRangeText = rangeText,
            minutesBefore = safeMinutes
        )
    }

    suspend fun rescheduleNextReminder(context: Context): NextReminderInfo? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val theme = ThemePreferencesRepository(appContext).readThemeSnapshotSync()
        val reminder = theme.reminderConfig
        if (!reminder.enabled) {
            cancelPendingAlarm(appContext, alarmManager)
            return@withContext null
        }

        val dao = AppDatabase.getInstance(appContext).scheduleDao()
        AppDatabase.ensureSeeded(dao)
        val schedule = dao.getActiveScheduleSync() ?: run {
            cancelPendingAlarm(appContext, alarmManager)
            return@withContext null
        }
        val slots = dao.getTimeSlotsSync(schedule.timeSchemeId)
        val courses = dao.getCoursesSync(schedule.id)

        val next = findNextReminderOccurrence(
            schedule = schedule,
            slots = slots,
            courses = courses,
            minutesBefore = reminder.minutesBefore
        )

        if (next == null) {
            cancelPendingAlarm(appContext, alarmManager)
            return@withContext null
        }

        val primary = next.courses.first()
        val prefix = if (next.minutesBefore == 0) "现在开始上课" else "${next.minutesBefore}分钟后上课"
        val title = if (next.courses.size == 1) {
            "$prefix：${primary.courseName}"
        } else {
            "$prefix：${primary.courseName} 等${next.courses.size}门"
        }
        val content = next.courses.joinToString("\n") { c ->
            listOfNotNull(
                next.timeRangeText,
                c.room.takeIf { it.isNotBlank() }?.let { "@$it" },
                c.teacher.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
        }

        val triggerMillis = next.triggerDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val intent = Intent(appContext, ClassReminderReceiver::class.java).apply {
            action = ACTION_CLASS_REMINDER
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_CONTENT, content)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }

        next
    }

    private fun cancelPendingAlarm(context: Context, alarmManager: AlarmManager) {
        val intent = Intent(context, ClassReminderReceiver::class.java).apply {
            action = ACTION_CLASS_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun showReminderNotification(
        context: Context,
        title: String,
        content: String,
        notificationId: Int = (System.currentTimeMillis() % 100_000).toInt()
    ): Boolean {
        ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }
}
