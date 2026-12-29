package cn.edu.sjtu.wakeschedule.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import cn.edu.sjtu.wakeschedule.R

object WidgetUpdater {

    const val ACTION_REFRESH_WIDGETS = "cn.edu.sjtu.wakeschedule.ACTION_REFRESH_WIDGETS"

    fun notifyAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        // 1. 刷新今日课表小组件及滚动列表数据
        val todayComponent = ComponentName(appContext, TodayScheduleWidgetProvider::class.java)
        val todayIds = manager.getAppWidgetIds(todayComponent)
        if (todayIds.isNotEmpty()) {
            manager.notifyAppWidgetViewDataChanged(todayIds, R.id.widget_today_list)
            val intent = Intent(appContext, TodayScheduleWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, todayIds)
            }
            appContext.sendBroadcast(intent)
        }

        // 2. 刷新本周全局课表小组件
        val weekComponent = ComponentName(appContext, WeekScheduleWidgetProvider::class.java)
        val weekIds = manager.getAppWidgetIds(weekComponent)
        if (weekIds.isNotEmpty()) {
            val intent = Intent(appContext, WeekScheduleWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, weekIds)
            }
            appContext.sendBroadcast(intent)
        }
    }
}
