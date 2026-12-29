package cn.edu.sjtu.wakeschedule.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import cn.edu.sjtu.wakeschedule.MainActivity
import cn.edu.sjtu.wakeschedule.R
import cn.edu.sjtu.wakeschedule.data.AppDatabase
import cn.edu.sjtu.wakeschedule.data.ThemePreferencesRepository
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.TimeAxisMode
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import cn.edu.sjtu.wakeschedule.ui.theme.PatternRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

class WeekScheduleWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetUpdater.ACTION_REFRESH_WIDGETS) {
            WidgetUpdater.notifyAllWidgets(context)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for (id in appWidgetIds) {
                    updateWeekWidget(context, appWidgetManager, id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWeekWidget(context, appWidgetManager, appWidgetId, newOptions)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun updateWeekWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            optionsOverride: Bundle? = null
        ) {
            val dao = AppDatabase.getInstance(context).scheduleDao()
            AppDatabase.ensureSeeded(dao)

            val theme = ThemePreferencesRepository(context).readThemeSnapshotSync()
            val schedule = dao.getActiveScheduleSync()
            val slots = if (schedule != null) dao.getTimeSlotsSync(schedule.timeSchemeId) else emptyList()
            val courses = if (schedule != null) dao.getCoursesSync(schedule.id) else emptyList()

            val options = optionsOverride ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val density = context.resources.displayMetrics.density.coerceAtLeast(1.5f)
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320).coerceAtLeast(220)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 320).coerceAtLeast(220)

            val bitmap = WeekWidgetRenderer.renderWeekScheduleBitmap(
                widthPx = (minW * density).toInt(),
                heightPx = (minH * density).toInt(),
                density = density,
                schedule = schedule,
                slots = slots,
                courses = courses,
                theme = theme,
                today = LocalDate.now()
            )

            val views = RemoteViews(context.packageName, R.layout.widget_week_schedule)
            views.setImageViewBitmap(R.id.week_widget_canvas_image, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                appWidgetId + 20_000,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.week_widget_root, openPending)

            val refreshIntent = Intent(context, WeekScheduleWidgetProvider::class.java).apply {
                action = WidgetUpdater.ACTION_REFRESH_WIDGETS
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 30_000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.week_widget_refresh_btn, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

object WeekWidgetRenderer {

    private val DAY_NAMES = arrayOf("", "一", "二", "三", "四", "五", "六", "日")

    fun renderWeekScheduleBitmap(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        schedule: ScheduleEntity?,
        slots: List<TimeSlotEntity>,
        courses: List<CourseEntity>,
        theme: ThemeConfig,
        today: LocalDate = LocalDate.now()
    ): Bitmap {
        val wt = theme.widgetTheme
        val surface = PatternRenderer.createWidgetSurfaceBitmap(
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            useGradient = wt.useGradient,
            bgStartHex = wt.backgroundColorHex,
            bgEndHex = wt.backgroundEndColorHex,
            gradientAngleDeg = wt.gradientAngleDeg,
            bgAlpha = wt.backgroundAlpha,
            patternStyle = wt.patternStyle,
            patternColorHex = wt.patternColorHex,
            patternAlpha = wt.patternAlpha,
            patternScale = wt.patternScale,
            patternStrokeDp = wt.patternStrokeDp,
            cornerRadiusDp = wt.cornerRadiusDp,
            borderEnabled = wt.borderEnabled,
            borderColorHex = wt.borderColorHex,
            borderAlpha = wt.borderAlpha
        )

        val w = surface.width.toFloat()
        val h = surface.height.toFloat()
        val effDensity = density * (w / widthPx.coerceAtLeast(1).toFloat())
        val canvas = Canvas(surface)

        val pad = 10f * effDensity
        val headerH = 26f * effDensity
        val dayBarH = 28f * effDensity
        val timeColW = 30f * effDensity

        val currentWeek = schedule?.calculateCurrentWeek(today) ?: 1
        val primaryArgb = ColorUtils.hexToAndroidArgb(wt.primaryTextColorHex)
        val secondaryArgb = ColorUtils.hexToAndroidArgb(wt.secondaryTextColorHex)
        val accentArgb = ColorUtils.hexToAndroidArgb(wt.accentColorHex)

        // 1. 顶部标题栏：课表名 + 第 X 周
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            textSize = 12.5f * effDensity
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val weekBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            textSize = 11.5f * effDensity
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val scheduleTitle = schedule?.name ?: "上海交大课表"
        canvas.drawText(scheduleTitle, pad, pad + 14f * effDensity, titlePaint)
        canvas.drawText("第 $currentWeek 周 ↻", w - pad, pad + 14f * effDensity, weekBadgePaint)

        // 2. 横轴星期栏（双行上下排布：周X + MM/dd，清爽不拥挤）
        val daysToShow = if (wt.showWeekendInWeekWidget) (1..7).toList() else (1..5).toList()
        val gridLeft = pad + timeColW
        val gridRight = w - pad
        val gridTop = pad + headerH + dayBarH
        val gridBottom = h - pad
        val colW = ((gridRight - gridLeft) / daysToShow.size).coerceAtLeast(12f)

        val dayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.2f * effDensity
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dateSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 7.6f * effDensity
            textAlign = Paint.Align.CENTER
        }
        val todayHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.hexToAndroidArgb(wt.accentColorHex, 0.18f)
            style = Paint.Style.FILL
        }

        val todayDow = today.dayOfWeek.value
        daysToShow.forEachIndexed { idx, dow ->
            val cx = gridLeft + idx * colW + colW / 2f
            if (dow == todayDow) {
                val pillRect = RectF(
                    gridLeft + idx * colW + 2f * effDensity,
                    pad + headerH + 1.5f * effDensity,
                    gridLeft + (idx + 1) * colW - 2f * effDensity,
                    gridTop - 2.5f * effDensity
                )
                canvas.drawRoundRect(pillRect, 6f * effDensity, 6f * effDensity, todayHighlightPaint)
                dayTextPaint.color = accentArgb
                dateSubPaint.color = accentArgb
            } else {
                dayTextPaint.color = primaryArgb
                dateSubPaint.color = secondaryArgb
            }
            val dateLabel = schedule?.dateForWeekAndDay(currentWeek, dow)?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: ""
            if (dateLabel.isNotEmpty()) {
                canvas.drawText("周${DAY_NAMES[dow]}", cx, pad + headerH + dayBarH * 0.43f, dayTextPaint)
                canvas.drawText(dateLabel, cx, pad + headerH + dayBarH * 0.80f, dateSubPaint)
            } else {
                canvas.drawText("周${DAY_NAMES[dow]}", cx, pad + headerH + dayBarH * 0.62f, dayTextPaint)
            }
        }

        // 3. 纵轴时间/节次刻度与网格线
        val activeCourses = courses.filter { it.isActiveInWeek(currentWeek) && it.dayOfWeek in daysToShow }
        val slotMap = slots.associateBy { it.nodeIndex }
        val maxCourseNode = activeCourses.maxOfOrNull { it.endNode } ?: 12
        val maxSlotNode = slots.maxOfOrNull { it.nodeIndex } ?: 14
        val totalNodes = maxOf(minOf(maxSlotNode, 12), minOf(maxCourseNode, maxSlotNode)).coerceAtLeast(8)
        val visibleSlots = slots.filter { it.nodeIndex <= totalNodes }.sortedBy { it.nodeIndex }

        val useProportional = theme.timeAxisMode == TimeAxisMode.PROPORTIONAL_TIME && visibleSlots.isNotEmpty()
        val minDayMin = if (useProportional) {
            val sMin = visibleSlots.first().startMinute
            val cMin = activeCourses.minOfOrNull { it.resolveStartMinute(slotMap) } ?: sMin
            minOf(sMin, cMin)
        } else 0
        val maxDayMin = if (useProportional) {
            val sMax = visibleSlots.last().endMinute
            val cMax = activeCourses.maxOfOrNull { it.resolveEndMinute(slotMap) } ?: sMax
            maxOf(sMax, cMax).coerceAtLeast(minDayMin + 60)
        } else 1
        val pxPerMin = ((gridBottom - gridTop) / (maxDayMin - minDayMin).toFloat()).coerceAtLeast(0.1f)
        val rowH = ((gridBottom - gridTop) / totalNodes).coerceAtLeast(10f)

        val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.hexToAndroidArgb(wt.secondaryTextColorHex, 0.14f)
            strokeWidth = 0.8f * effDensity
        }
        val slotNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryArgb
            textSize = 8.8f * effDensity
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val slotTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryArgb
            textSize = 7.0f * effDensity
            textAlign = Paint.Align.CENTER
        }

        for (node in 1..totalNodes) {
            val slot = slotMap[node]
            val yTop = if (useProportional && slot != null) {
                gridTop + (slot.startMinute - minDayMin) * pxPerMin
            } else {
                gridTop + (node - 1) * rowH
            }
            val cellH = if (useProportional && slot != null) {
                (slot.durationMinutes * pxPerMin).coerceAtLeast(10f)
            } else rowH

            canvas.drawLine(gridLeft, yTop, gridRight, yTop, gridLinePaint)
            val timeCx = pad + timeColW * 0.46f
            canvas.drawText(node.toString(), timeCx, yTop + cellH * 0.45f, slotNumPaint)
            val startTxt = slot?.startTimeText
            if (startTxt != null && cellH >= 14f * effDensity) {
                canvas.drawText(startTxt, timeCx, yTop + cellH * 0.86f, slotTimePaint)
            }
        }

        // 4. 绘制各门课程色块
        val cardGap = 1.4f * effDensity
        val cardRadius = (theme.cardCornerRadiusDp * 0.65f * effDensity).coerceIn(2f * effDensity, 10f * effDensity)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        for (course in activeCourses) {
            val colIdx = daysToShow.indexOf(course.dayOfWeek)
            if (colIdx < 0) continue
            if (!useProportional && course.startNode > totalNodes) continue

            val left = gridLeft + colIdx * colW + cardGap
            val right = gridLeft + (colIdx + 1) * colW - cardGap
            val top: Float
            val bottom: Float
            if (useProportional) {
                val cStart = course.resolveStartMinute(slotMap).coerceIn(minDayMin, maxDayMin)
                val cEnd = course.resolveEndMinute(slotMap).coerceIn(cStart + 15, maxDayMin)
                top = gridTop + (cStart - minDayMin) * pxPerMin + cardGap
                bottom = gridTop + (cEnd - minDayMin) * pxPerMin - cardGap
            } else {
                val sNode = course.startNode.coerceIn(1, totalNodes)
                val eNode = course.endNode.coerceIn(sNode, totalNodes)
                top = gridTop + (sNode - 1) * rowH + cardGap
                bottom = gridTop + eNode * rowH - cardGap
            }
            if (right <= left + 4f || bottom <= top + 4f) continue

            val rect = RectF(left, top, right, bottom)
            cardPaint.color = ColorUtils.hexToAndroidArgb(course.colorHex, wt.cardAlpha.coerceIn(0.12f, 1f))
            canvas.drawRoundRect(rect, cardRadius, cardRadius, cardPaint)

            val txtColor = course.customTextColorHex?.let { ColorUtils.hexToAndroidArgb(it) }
                ?: if (wt.cardAlpha >= 0.48f) {
                    ColorUtils.autoContrastAndroidColor(course.colorHex)
                } else {
                    primaryArgb
                }

            val innerPad = 2.5f * effDensity
            val availW = (rect.width() - innerPad * 2).toInt().coerceAtLeast(8)
            val availH = (rect.height() - innerPad * 2).coerceAtLeast(6f)
            val label = buildString {
                append(course.courseName)
                if (course.room.isNotBlank()) append("\n@").append(course.room)
            }
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = txtColor
                textSize = 8.4f * effDensity
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val maxLines = (availH / (textPaint.textSize * 1.18f)).toInt().coerceAtLeast(1)
            val staticLayout = StaticLayout.Builder
                .obtain(label, 0, label.length, textPaint, availW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.05f)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()

            canvas.save()
            canvas.clipRect(rect)
            canvas.translate(rect.left + innerPad, rect.top + innerPad)
            staticLayout.draw(canvas)
            canvas.restore()
        }

        return surface
    }
}
