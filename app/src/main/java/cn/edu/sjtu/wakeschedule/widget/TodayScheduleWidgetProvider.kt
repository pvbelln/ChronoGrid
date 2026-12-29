package cn.edu.sjtu.wakeschedule.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import cn.edu.sjtu.wakeschedule.MainActivity
import cn.edu.sjtu.wakeschedule.R
import cn.edu.sjtu.wakeschedule.data.AppDatabase
import cn.edu.sjtu.wakeschedule.data.ThemePreferencesRepository
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import cn.edu.sjtu.wakeschedule.ui.theme.PatternRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class TodayScheduleWidgetProvider : AppWidgetProvider() {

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
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                for (widgetId in appWidgetIds) {
                    updateSingleWidget(context, appWidgetManager, widgetId)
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
                updateSingleWidget(context, appWidgetManager, appWidgetId, newOptions)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val WEEKDAY_CN = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")

        suspend fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            optionsOverride: Bundle? = null
        ) {
            val db = AppDatabase.getInstance(context)
            val dao = db.scheduleDao()
            AppDatabase.ensureSeeded(dao)

            val theme = ThemePreferencesRepository(context).readThemeSnapshotSync()
            val wt = theme.widgetTheme

            val options = optionsOverride ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val density = context.resources.displayMetrics.density.coerceAtLeast(1.5f)
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280).coerceAtLeast(160)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160).coerceAtLeast(110)
            val widthPx = (minW * density).toInt()
            val heightPx = (minH * density).toInt()

            // 生成自定义颜色/渐变 + 10种底纹 + 透明度 + 圆角边框底板 Bitmap
            val surfaceBitmap = PatternRenderer.createWidgetSurfaceBitmap(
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

            val schedule = dao.getActiveScheduleSync()
            val today = LocalDate.now()
            val currentWeek = schedule?.calculateCurrentWeek(today) ?: 1
            val todayDow = today.dayOfWeek.value
            val slots = if (schedule != null) dao.getTimeSlotsSync(schedule.timeSchemeId) else emptyList()
            val slotMap = slots.associateBy { it.nodeIndex }
            val allCourses = if (schedule != null) dao.getCoursesSync(schedule.id) else emptyList()

            val todayCourses = allCourses
                .filter { it.dayOfWeek == todayDow && it.isActiveInWeek(currentWeek) }
                .sortedBy { it.resolveStartMinute(slotMap) }

            val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
            val remainingToday = todayCourses.count { it.resolveEndMinute(slotMap) >= nowMin }

            val subtitleText = when {
                todayCourses.isEmpty() -> {
                    // 检查明日课程数
                    val tomorrow = today.plusDays(1)
                    val tmrWeek = schedule?.calculateCurrentWeek(tomorrow) ?: currentWeek
                    val tmrCount = allCourses.count {
                        it.dayOfWeek == tomorrow.dayOfWeek.value && it.isActiveInWeek(tmrWeek)
                    }
                    if (tmrCount > 0) "今日无课 · 明日 $tmrCount 节" else "今日无课"
                }
                remainingToday == 0 -> "今日 ${todayCourses.size} 节已上完"
                else -> "今日 ${todayCourses.size} 节 · 待上 $remainingToday 节"
            }

            val headerTitle = "${today.monthValue}月${today.dayOfMonth}日 ${WEEKDAY_CN[todayDow]} · 第${currentWeek}周"

            val views = RemoteViews(context.packageName, R.layout.widget_today_schedule)
            views.setImageViewBitmap(R.id.widget_bg_image, surfaceBitmap)
            views.setTextViewText(R.id.widget_today_title, headerTitle)
            views.setTextColor(R.id.widget_today_title, ColorUtils.hexToAndroidArgb(wt.primaryTextColorHex))
            views.setTextViewText(R.id.widget_today_subtitle, subtitleText)
            views.setTextColor(R.id.widget_today_subtitle, ColorUtils.hexToAndroidArgb(wt.accentColorHex))
            views.setTextColor(R.id.widget_empty_view, ColorUtils.hexToAndroidArgb(wt.secondaryTextColorHex))

            // 绑定滚动列表服务
            val serviceIntent = Intent(context, TodayWidgetRemoteViewsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // 加入主题签名参数确保主题透明度变化时列表重新绑定
                data = Uri.parse("wakeschedule://todaywidget/$appWidgetId?ca=${wt.cardAlpha}")
            }
            views.setRemoteAdapter(R.id.widget_today_list, serviceIntent)
            views.setEmptyView(R.id.widget_today_list, R.id.widget_empty_view)

            // 点击标题或列表项打开主程序
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                appWidgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header_container, openPending)
            views.setPendingIntentTemplate(R.id.widget_today_list, openPending)

            // 点击刷新按钮立即更新所有小组件
            val refreshIntent = Intent(context, TodayScheduleWidgetProvider::class.java).apply {
                action = WidgetUpdater.ACTION_REFRESH_WIDGETS
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 10_000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPending)
            views.setInt(R.id.widget_btn_refresh, "setColorFilter", ColorUtils.hexToAndroidArgb(wt.secondaryTextColorHex))

            appWidgetManager.updateAppWidget(appWidgetId, views)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_today_list)
        }
    }
}
