package cn.edu.sjtu.wakeschedule.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ClassReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (action == ClassReminderScheduler.ACTION_CLASS_REMINDER) {
                    val title = intent.getStringExtra(ClassReminderScheduler.EXTRA_TITLE) ?: "上课提醒"
                    val content = intent.getStringExtra(ClassReminderScheduler.EXTRA_CONTENT) ?: "即将开始上课，请做好准备"
                    ClassReminderScheduler.showReminderNotification(context, title, content)
                }
                // 无论是触发了提醒，还是手机重启 / 时区时间变更 / 更新安装，均自动排程下一次上课提醒
                ClassReminderScheduler.rescheduleNextReminder(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
