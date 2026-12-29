package cn.edu.sjtu.wakeschedule.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import cn.edu.sjtu.wakeschedule.R
import cn.edu.sjtu.wakeschedule.data.AppDatabase
import cn.edu.sjtu.wakeschedule.data.ThemePreferencesRepository
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.WidgetThemeConfig
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalTime

class TodayWidgetRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TodayRemoteViewsFactory(applicationContext)
    }
}

private data class WidgetCourseRow(
    val courseId: Long,
    val title: String,
    val roomAndTeacher: String,
    val timeRange: String,
    val nodeLabel: String,
    val statusBadge: String,
    val colorHex: Long,
    val customTextColorHex: Long?,
    val isTomorrowPreview: Boolean
)

private class TodayRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<WidgetCourseRow> = emptyList()
    private var widgetTheme: WidgetThemeConfig = WidgetThemeConfig()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        widgetTheme = ThemePreferencesRepository(context).readThemeSnapshotSync().widgetTheme
        items = runBlocking {
            val dao = AppDatabase.getInstance(context).scheduleDao()
            AppDatabase.ensureSeeded(dao)
            val schedule = dao.getActiveScheduleSync() ?: return@runBlocking emptyList()
            val slots = dao.getTimeSlotsSync(schedule.timeSchemeId)
            val slotMap = slots.associateBy { it.nodeIndex }
            val allCourses = dao.getCoursesSync(schedule.id)

            val today = LocalDate.now()
            val currentWeek = schedule.calculateCurrentWeek(today)
            val todayDow = today.dayOfWeek.value
            val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }

            val todayActive = allCourses
                .filter { it.dayOfWeek == todayDow && it.isActiveInWeek(currentWeek) }
                .sortedBy { it.resolveStartMinute(slotMap) }

            if (todayActive.isNotEmpty()) {
                todayActive.map { c ->
                    val sMin = c.resolveStartMinute(slotMap)
                    val eMin = c.resolveEndMinute(slotMap)
                    val badge = when {
                        nowMin in sMin..eMin -> "上课中"
                        sMin > nowMin && (sMin - nowMin) <= 45 -> "即将上课"
                        nowMin > eMin -> "已结束"
                        else -> ""
                    }
                    val meta = listOfNotNull(
                        c.room.takeIf { it.isNotBlank() }?.let { "@$it" },
                        c.teacher.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { "未填写教室" }

                    WidgetCourseRow(
                        courseId = c.id,
                        title = c.courseName,
                        roomAndTeacher = meta,
                        timeRange = "${TimeSlotEntity.formatMinute(sMin)}-${TimeSlotEntity.formatMinute(eMin)}",
                        nodeLabel = "${c.startNode}-${c.endNode}节",
                        statusBadge = badge,
                        colorHex = c.colorHex,
                        customTextColorHex = c.customTextColorHex,
                        isTomorrowPreview = false
                    )
                }
            } else {
                // 今日无课时智能展示明日课程预览
                val tomorrow = today.plusDays(1)
                val tmrWeek = schedule.calculateCurrentWeek(tomorrow)
                allCourses
                    .filter { it.dayOfWeek == tomorrow.dayOfWeek.value && it.isActiveInWeek(tmrWeek) }
                    .sortedBy { it.resolveStartMinute(slotMap) }
                    .map { c ->
                        val sMin = c.resolveStartMinute(slotMap)
                        val eMin = c.resolveEndMinute(slotMap)
                        val meta = listOfNotNull(
                            c.room.takeIf { it.isNotBlank() }?.let { "@$it" },
                            c.teacher.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { "明日课程" }
                        WidgetCourseRow(
                            courseId = c.id,
                            title = c.courseName,
                            roomAndTeacher = meta,
                            timeRange = "${TimeSlotEntity.formatMinute(sMin)}-${TimeSlotEntity.formatMinute(eMin)}",
                            nodeLabel = "${c.startNode}-${c.endNode}节",
                            statusBadge = "明日",
                            colorHex = c.colorHex,
                            customTextColorHex = c.customTextColorHex,
                            isTomorrowPreview = true
                        )
                    }
            }
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews? {
        val row = items.getOrNull(position) ?: return null
        val views = RemoteViews(context.packageName, R.layout.widget_today_item)

        val density = context.resources.displayMetrics.density.coerceAtLeast(1.5f)
        val cardBitmap = createCourseRowBackgroundBitmap(
            widthPx = (280 * density).toInt(),
            heightPx = (56 * density).toInt(),
            density = density,
            courseColorHex = row.colorHex,
            cardAlpha = if (row.isTomorrowPreview) (widgetTheme.cardAlpha * 0.72f) else widgetTheme.cardAlpha
        )
        views.setImageViewBitmap(R.id.item_card_bg, cardBitmap)

        val textColor = row.customTextColorHex?.let { ColorUtils.hexToAndroidArgb(it) }
            ?: if (widgetTheme.cardAlpha >= 0.48f) {
                ColorUtils.autoContrastAndroidColor(row.colorHex)
            } else {
                ColorUtils.hexToAndroidArgb(widgetTheme.primaryTextColorHex)
            }

        views.setTextViewText(R.id.item_time_range, row.timeRange)
        views.setTextViewText(R.id.item_node_label, row.nodeLabel)
        views.setTextViewText(R.id.item_course_title, row.title)
        views.setTextViewText(R.id.item_course_meta, row.roomAndTeacher)
        views.setTextViewText(
            R.id.item_status_badge,
            if (row.statusBadge.isNotBlank()) " ${row.statusBadge} " else ""
        )

        views.setTextColor(R.id.item_time_range, textColor)
        views.setTextColor(R.id.item_node_label, textColor)
        views.setTextColor(R.id.item_course_title, textColor)
        views.setTextColor(R.id.item_course_meta, textColor)
        views.setTextColor(R.id.item_status_badge, textColor)

        val fillInIntent = Intent()
        views.setOnClickFillInIntent(R.id.item_root, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.courseId ?: position.toLong()
    override fun hasStableIds(): Boolean = true

    private fun createCourseRowBackgroundBitmap(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        courseColorHex: Long,
        cardAlpha: Float
    ): Bitmap {
        val w = widthPx.coerceAtLeast(80)
        val h = heightPx.coerceAtLeast(36)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = 12f * density

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ColorUtils.hexToAndroidArgb(courseColorHex, cardAlpha.coerceIn(0.08f, 1f))
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, bgPaint)

        // 左侧强调竖条
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ColorUtils.hexToAndroidArgb(courseColorHex, (cardAlpha + 0.25f).coerceIn(0.35f, 1f))
        }
        val barWidth = 4.5f * density
        canvas.drawRoundRect(RectF(0f, 0f, barWidth * 2f, h.toFloat()), radius, radius, barPaint)
        return bmp
    }
}
