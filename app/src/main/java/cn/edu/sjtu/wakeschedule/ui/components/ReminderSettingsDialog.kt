package cn.edu.sjtu.wakeschedule.ui.components

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.ReminderConfig
import cn.edu.sjtu.wakeschedule.reminder.ClassReminderScheduler

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderSettingsDialog(
    reminderConfig: ReminderConfig,
    schedule: ScheduleEntity?,
    slots: List<TimeSlotEntity>,
    courses: List<CourseEntity>,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, minutesBefore: Int) -> Unit,
    onSendTest: () -> Unit
) {
    val context = LocalContext.current
    var enabled by remember(reminderConfig) { mutableStateOf(reminderConfig.enabled) }
    var minutes by remember(reminderConfig) {
        mutableFloatStateOf(reminderConfig.minutesBefore.coerceIn(0, 30).toFloat())
    }
    val intMinutes = minutes.toInt().coerceIn(0, 30)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            enabled = true
        }
    }

    val needsExactAlarmSetting = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val canExact = am.canScheduleExactAlarms()
            !canExact
        } else {
            false
        }
    }

    val nextPreview = remember(schedule, slots, courses, intMinutes) {
        if (schedule != null) {
            ClassReminderScheduler.findNextReminderOccurrence(
                schedule = schedule,
                slots = slots,
                courses = courses,
                minutesBefore = intMinutes
            )
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("上课提醒设置", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("开启课前系统通知提醒", fontWeight = FontWeight.SemiBold)
                        Text(
                            "支持课前 0–30 分钟通过系统通知栏推送课程与教室",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { checked ->
                            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            enabled = checked
                        }
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (intMinutes == 0) "提醒时机：上课准点提醒 (课前 0 分钟)"
                    else "提醒时机：课前 $intMinutes 分钟",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = minutes,
                    onValueChange = { minutes = it },
                    valueRange = 0f..30f,
                    steps = 29
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 15, 20, 30).forEach { m ->
                        FilterChip(
                            selected = intMinutes == m,
                            onClick = { minutes = m.toFloat() },
                            label = { Text(if (m == 0) "0分(准点)" else "${m}分钟") }
                        )
                    }
                }

                if (nextPreview != null) {
                    val t = nextPreview.triggerDateTime
                    val c = nextPreview.courses.first()
                    Text(
                        text = "下次预计提醒：${t.monthValue}月${t.dayOfMonth}日 %02d:%02d · ${c.courseName}${if (c.room.isNotBlank()) " @${c.room}" else ""}"
                            .format(t.hour, t.minute),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "未来 14 天内暂无待提醒课程",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (enabled && needsExactAlarmSetting && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("授予精确闹钟权限（确保准点触发）")
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return@OutlinedButton
                            }
                        }
                        onSendTest()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("发送一条测试通知")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(enabled, intMinutes) }) {
                Text("保存设置")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
