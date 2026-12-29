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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSchemeEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.CoursePalette
import cn.edu.sjtu.wakeschedule.model.ReminderConfig
import cn.edu.sjtu.wakeschedule.model.WeekType
import cn.edu.sjtu.wakeschedule.reminder.ClassReminderScheduler
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val WEEKDAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

enum class CourseDeleteScope {
    THIS_OCCURRENCE,
    THIS_TIME_SLOT,
    ALL_SLOTS_OF_COURSE
}

@Composable
fun CourseDetailDialog(
    courses: List<CourseEntity>,
    currentWeek: Int,
    slotMap: Map<Int, TimeSlotEntity>,
    onDismiss: () -> Unit,
    onEdit: (CourseEntity) -> Unit,
    onDeleteWithScope: (CourseEntity, CourseDeleteScope) -> Unit
) {
    if (courses.isEmpty()) return
    var selectedTab by remember { mutableIntStateOf(0) }
    val safeIdx = selectedTab.coerceIn(0, courses.lastIndex)
    val course = courses[safeIdx]

    val startMin = course.resolveStartMinute(slotMap)
    val endMin = course.resolveEndMinute(slotMap)
    val activeNow = course.isActiveInWeek(currentWeek)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        CourseDeleteConfirmDialog(
            course = course,
            currentWeek = currentWeek,
            isActiveInCurrentWeek = activeNow,
            onDismiss = { showDeleteConfirm = false },
            onConfirmDelete = { scope ->
                showDeleteConfirm = false
                onDeleteWithScope(course, scope)
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                if (courses.size > 1) {
                    ScrollableTabRow(selectedTabIndex = safeIdx, edgePadding = 0.dp) {
                        courses.forEachIndexed { idx, item ->
                            Tab(
                                selected = idx == safeIdx,
                                onClick = { selectedTab = idx },
                                text = { Text(item.courseName, maxLines = 1) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(ColorUtils.hexToComposeColor(course.colorHex))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = course.courseName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val statusLabel = if (activeNow) "本周正常上课" else "非本周排课"
                Text(
                    text = statusLabel,
                    color = if (activeNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                DetailRow("上课时间", "${WEEKDAY_LABELS[(course.dayOfWeek - 1).coerceIn(0, 6)]} 第${course.startNode}-${course.endNode}节 (${TimeSlotEntity.formatMinute(startMin)} - ${TimeSlotEntity.formatMinute(endMin)})")
                DetailRow("上课周次", course.weekRangeSummary())
                if (course.room.isNotBlank()) DetailRow("上课教室", course.room)
                if (course.teacher.isNotBlank()) DetailRow("任课教师", course.teacher)
                if (course.courseCode.isNotBlank()) DetailRow("课程代码", course.courseCode)
                if (course.credit.isNotBlank()) DetailRow("学分", course.credit)
                if (course.note.isNotBlank()) DetailRow("教学班/备注", course.note)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("删除")
                }
                Button(onClick = { onEdit(course) }) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("编辑")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@Composable
private fun CourseDeleteConfirmDialog(
    course: CourseEntity,
    currentWeek: Int,
    isActiveInCurrentWeek: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: (CourseDeleteScope) -> Unit
) {
    var selectedScope by remember(course.id, isActiveInCurrentWeek) {
        mutableStateOf(
            if (isActiveInCurrentWeek) CourseDeleteScope.THIS_OCCURRENCE
            else CourseDeleteScope.THIS_TIME_SLOT
        )
    }
    val dayLabel = WEEKDAY_LABELS[(course.dayOfWeek - 1).coerceIn(0, 6)]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认删除「${course.courseName}」", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "请选择要删除的范围（删除后不可恢复）：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DeleteScopeOptionRow(
                    selected = selectedScope == CourseDeleteScope.THIS_OCCURRENCE,
                    enabled = isActiveInCurrentWeek,
                    title = "仅删除这一次课程",
                    subtitle = if (isActiveInCurrentWeek) {
                        "仅移除第 $currentWeek 周 $dayLabel 第${course.startNode}-${course.endNode}节，其它周次保持不变"
                    } else {
                        "该课程在第 $currentWeek 周无排课（非本周），无法仅删本周"
                    },
                    onClick = { selectedScope = CourseDeleteScope.THIS_OCCURRENCE }
                )

                DeleteScopeOptionRow(
                    selected = selectedScope == CourseDeleteScope.THIS_TIME_SLOT,
                    enabled = true,
                    title = "删除该时间段的全部节次",
                    subtitle = "移除所有周次中 $dayLabel 第${course.startNode}-${course.endNode}节 的「${course.courseName}」",
                    onClick = { selectedScope = CourseDeleteScope.THIS_TIME_SLOT }
                )

                DeleteScopeOptionRow(
                    selected = selectedScope == CourseDeleteScope.ALL_SLOTS_OF_COURSE,
                    enabled = true,
                    title = "删除该课程在所有时间段的节次",
                    subtitle = "彻底移除整张课表中所有名为「${course.courseName}」的排课",
                    onClick = { selectedScope = CourseDeleteScope.ALL_SLOTS_OF_COURSE }
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = { onConfirmDelete(selectedScope) }
            ) {
                Text("确认删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun DeleteScopeOptionRow(
    selected: Boolean,
    enabled: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        RadioButton(selected = selected, onClick = if (enabled) onClick else null, enabled = enabled)
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label：",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseEditorDialog(
    initialCourse: CourseEntity?,
    scheduleId: Long,
    maxNodes: Int,
    totalWeeks: Int,
    palette: CoursePalette,
    onDismiss: () -> Unit,
    onSave: (CourseEntity, Boolean) -> Unit
) {
    var courseName by remember { mutableStateOf(initialCourse?.courseName.orEmpty()) }
    var room by remember { mutableStateOf(initialCourse?.room.orEmpty()) }
    var teacher by remember { mutableStateOf(initialCourse?.teacher.orEmpty()) }
    var dayOfWeek by remember { mutableIntStateOf(initialCourse?.dayOfWeek ?: 1) }
    var startNode by remember { mutableIntStateOf(initialCourse?.startNode ?: 1) }
    var endNode by remember { mutableIntStateOf(initialCourse?.endNode ?: 2) }
    var startWeek by remember { mutableIntStateOf(initialCourse?.startWeek ?: 1) }
    var endWeek by remember { mutableIntStateOf(initialCourse?.endWeek ?: minOf(16, totalWeeks)) }
    var weekType by remember { mutableStateOf(initialCourse?.weekTypeEnum ?: WeekType.ALL) }
    var colorHex by remember { mutableLongStateOf(initialCourse?.colorHex ?: palette.colors.first()) }
    var courseCode by remember { mutableStateOf(initialCourse?.courseCode.orEmpty()) }
    var credit by remember { mutableStateOf(initialCourse?.credit.orEmpty()) }
    var note by remember { mutableStateOf(initialCourse?.note.orEmpty()) }

    var useCustomTime by remember { mutableStateOf(initialCourse?.customStartMinute != null) }
    var customStartStr by remember {
        mutableStateOf(initialCourse?.customStartMinute?.let { TimeSlotEntity.formatMinute(it) } ?: "08:00")
    }
    var customDurationStr by remember {
        mutableStateOf((initialCourse?.customDurationMinutes ?: 90).toString())
    }
    var syncSameNameColor by remember { mutableStateOf(true) }
    var showColorPicker by remember { mutableStateOf(false) }

    if (showColorPicker) {
        ColorPickerDialog(
            title = "选择课程卡片颜色",
            initialColorHex = colorHex,
            onDismiss = { showColorPicker = false },
            onColorSelected = {
                colorHex = it
                showColorPicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialCourse == null) "添加课程" else "编辑课程",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = courseName,
                    onValueChange = { courseName = it },
                    label = { Text("课程名称 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("教室 (如 东上院102)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = teacher,
                        onValueChange = { teacher = it },
                        label = { Text("任课教师") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("上课星期", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAY_LABELS.forEachIndexed { idx, label ->
                        val dow = idx + 1
                        FilterChip(
                            selected = dayOfWeek == dow,
                            onClick = { dayOfWeek = dow },
                            label = { Text(label) }
                        )
                    }
                }

                // 节次步进器
                val safeMaxNode = maxNodes.coerceAtLeast(12)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StepperField(
                        label = "起始节",
                        value = startNode,
                        range = 1..safeMaxNode,
                        onChange = {
                            startNode = it
                            if (endNode < startNode) endNode = startNode
                        }
                    )
                    StepperField(
                        label = "结束节",
                        value = endNode,
                        range = startNode..safeMaxNode,
                        onChange = { endNode = it }
                    )
                }

                // 周次步进器
                val safeMaxWeek = totalWeeks.coerceAtLeast(18)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StepperField(
                        label = "起始周",
                        value = startWeek,
                        range = 1..safeMaxWeek,
                        onChange = {
                            startWeek = it
                            if (endWeek < startWeek) endWeek = startWeek
                        }
                    )
                    StepperField(
                        label = "结束周",
                        value = endWeek,
                        range = startWeek..safeMaxWeek,
                        onChange = { endWeek = it }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeekType.entries.forEach { wt ->
                        FilterChip(
                            selected = weekType == wt,
                            onClick = { weekType = wt },
                            label = { Text(wt.label) }
                        )
                    }
                }

                // 可选：独立自定义该课程精确起止时间
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("自定义精确开始时间与时长", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = useCustomTime, onCheckedChange = { useCustomTime = it })
                }
                if (useCustomTime) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customStartStr,
                            onValueChange = { customStartStr = it },
                            label = { Text("开始 (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customDurationStr,
                            onValueChange = { customDurationStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("持续分钟") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 卡片颜色选择
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("课程卡片颜色", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { showColorPicker = true }) {
                        Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("高级调色")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    palette.colors.forEach { c ->
                        val selected = (c and 0xFFFFFFL) == (colorHex and 0xFFFFFFL)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(ColorUtils.hexToComposeColor(c))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = c }
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = ColorUtils.autoContrastTextColor(c),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("同步同名课程卡片颜色", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = syncSameNameColor, onCheckedChange = { syncSameNameColor = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courseCode,
                        onValueChange = { courseCode = it },
                        label = { Text("课程号") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = credit,
                        onValueChange = { credit = it },
                        label = { Text("学分") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = courseName.isNotBlank(),
                onClick = {
                    val customStart = if (useCustomTime) TimeSlotEntity.parseTime(customStartStr) else null
                    val customDur = if (useCustomTime) customDurationStr.toIntOrNull()?.coerceIn(10, 600) else null
                    val entity = CourseEntity(
                        id = initialCourse?.id ?: 0L,
                        scheduleId = scheduleId,
                        courseName = courseName.trim(),
                        teacher = teacher.trim(),
                        room = room.trim(),
                        dayOfWeek = dayOfWeek,
                        startNode = startNode,
                        stepNodes = (endNode - startNode + 1).coerceAtLeast(1),
                        startWeek = startWeek,
                        endWeek = endWeek.coerceAtLeast(startWeek),
                        weekType = weekType.code,
                        colorHex = colorHex,
                        customTextColorHex = initialCourse?.customTextColorHex,
                        courseCode = courseCode.trim(),
                        credit = credit.trim(),
                        note = note.trim(),
                        customStartMinute = customStart,
                        customDurationMinutes = if (customStart != null) (customDur ?: 45) else null
                    )
                    onSave(entity, syncSameNameColor)
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun StepperField(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label:", style = MaterialTheme.typography.bodySmall)
        TextButton(
            enabled = value > range.first,
            onClick = { onChange((value - 1).coerceIn(range)) }
        ) { Text("-") }
        Text("$value", fontWeight = FontWeight.Bold)
        TextButton(
            enabled = value < range.last,
            onClick = { onChange((value + 1).coerceIn(range)) }
        ) { Text("+") }
    }
}

@Composable
fun ScheduleManageDialog(
    schedules: List<ScheduleEntity>,
    activeSchedule: ScheduleEntity,
    timeSchemes: List<TimeSchemeEntity>,
    onDismiss: () -> Unit,
    onSwitchSchedule: (Long) -> Unit,
    onUpdateSchedule: (ScheduleEntity) -> Unit,
    onCreateSchedule: (String, LocalDate, Int, Long) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onOpenReschedule: () -> Unit,
    onOpenReminderSettings: () -> Unit
) {
    var editName by remember(activeSchedule.id) { mutableStateOf(activeSchedule.name) }
    var totalWeeks by remember(activeSchedule.id) { mutableIntStateOf(activeSchedule.totalWeeks) }
    var currentWeekSetting by remember(activeSchedule.id) {
        mutableIntStateOf(activeSchedule.calculateCurrentWeek(LocalDate.now()))
    }
    var selectedSchemeId by remember(activeSchedule.id) { mutableLongStateOf(activeSchedule.timeSchemeId) }
    var creatingNew by remember { mutableStateOf(false) }
    var newScheduleName by remember { mutableStateOf("") }
    var pendingDeleteSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }

    pendingDeleteSchedule?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSchedule = null },
            title = { Text("确认删除课表", fontWeight = FontWeight.Bold) },
            text = { Text("确定要删除课表「${target.name}」吗？该课表下的全部课程记录将一并清空，且无法恢复。") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteSchedule(target.id)
                        pendingDeleteSchedule = null
                    }
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSchedule = null }) { Text("取消") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("课表切换与学期周数设置", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("我的课表列表", style = MaterialTheme.typography.labelLarge)
                schedules.forEach { item ->
                    val isCurrent = item.id == activeSchedule.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                            .clickable { onSwitchSchedule(item.id) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = item.name,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCurrent) {
                            Text(
                                "当前使用",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (schedules.size > 1) {
                            IconButton(
                                onClick = { pendingDeleteSchedule = item },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "删除课表",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (!creatingNew) {
                    OutlinedButton(
                        onClick = { creatingNew = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("新建一份课表")
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newScheduleName,
                            onValueChange = { newScheduleName = it },
                            label = { Text("新课表名称") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = newScheduleName.isNotBlank(),
                            onClick = {
                                val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                onCreateSchedule(newScheduleName.trim(), monday, 18, selectedSchemeId)
                                newScheduleName = ""
                                creatingNew = false
                            }
                        ) { Text("创建") }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenReschedule()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("整天调课（将某天全部课程移至另一天）")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenReminderSettings()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("上课提醒设置（课前 0–30 分钟通知）")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("当前激活课表参数", style = MaterialTheme.typography.labelLarge)

                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("课表名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StepperField(
                        label = "设置本周为第几周",
                        value = currentWeekSetting,
                        range = 1..totalWeeks,
                        onChange = { currentWeekSetting = it }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StepperField(
                        label = "学期总周数",
                        value = totalWeeks,
                        range = 4..30,
                        onChange = {
                            totalWeeks = it
                            if (currentWeekSetting > totalWeeks) currentWeekSetting = totalWeeks
                        }
                    )
                }

                Text("绑定作息时间方案", style = MaterialTheme.typography.labelMedium)
                timeSchemes.forEach { scheme ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedSchemeId = scheme.id }
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                    ) {
                        FilterChip(
                            selected = selectedSchemeId == scheme.id,
                            onClick = { selectedSchemeId = scheme.id },
                            label = { Text(scheme.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val thisMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val computedStartMonday = thisMonday.minusWeeks((currentWeekSetting - 1).toLong())
                onUpdateSchedule(
                    activeSchedule.copy(
                        name = editName.trim().ifEmpty { activeSchedule.name },
                        startDateEpochDay = computedStartMonday.toEpochDay(),
                        totalWeeks = totalWeeks,
                        timeSchemeId = selectedSchemeId
                    )
                )
                onDismiss()
            }) {
                Text("保存设置")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RescheduleDayDialog(
    schedule: ScheduleEntity,
    allCourses: List<CourseEntity>,
    initialFromWeek: Int,
    initialFromDayOfWeek: Int,
    onDismiss: () -> Unit,
    onConfirm: (fromWeek: Int, fromDay: Int, toWeek: Int, toDay: Int, clearTargetDay: Boolean) -> Unit
) {
    val maxWeeks = schedule.totalWeeks.coerceAtLeast(1)
    var fromWeek by remember { mutableIntStateOf(initialFromWeek.coerceIn(1, maxWeeks)) }
    var fromDay by remember { mutableIntStateOf(initialFromDayOfWeek.coerceIn(1, 7)) }
    var toWeek by remember { mutableIntStateOf(initialFromWeek.coerceIn(1, maxWeeks)) }
    var toDay by remember {
        mutableIntStateOf(if (initialFromDayOfWeek < 7) initialFromDayOfWeek + 1 else 6)
    }
    var clearTargetFirst by remember { mutableStateOf(false) }

    val fromDate = schedule.dateForWeekAndDay(fromWeek, fromDay)
    val toDate = schedule.dateForWeekAndDay(toWeek, toDay)

    val sourceCourses = remember(allCourses, fromWeek, fromDay) {
        allCourses.filter { it.dayOfWeek == fromDay && it.isActiveInWeek(fromWeek) }
            .sortedBy { it.startNode }
    }
    val targetCourses = remember(allCourses, toWeek, toDay) {
        allCourses.filter { it.dayOfWeek == toDay && it.isActiveInWeek(toWeek) }
            .sortedBy { it.startNode }
    }
    val isSameDay = fromWeek == toWeek && fromDay == toDay

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("整天调课", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "将某一天的全部课程迁移到另一天（适用于节假日调休补课，不影响其它周次原排课）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 源日期（调出日）
                Text(
                    text = "1. 调出日期：第 $fromWeek 周 ${WEEKDAY_LABELS[fromDay - 1]} (${fromDate.monthValue}/${fromDate.dayOfMonth})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                StepperField(
                    label = "调出周次",
                    value = fromWeek,
                    range = 1..maxWeeks,
                    onChange = { fromWeek = it }
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAY_LABELS.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = fromDay == idx + 1,
                            onClick = { fromDay = idx + 1 },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = if (sourceCourses.isEmpty()) {
                        "该日无排课"
                    } else {
                        "共 ${sourceCourses.size} 节课：${sourceCourses.joinToString("、") { it.courseName }}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sourceCourses.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )

                HorizontalDivider()

                // 目标日期（调入日）
                Text(
                    text = "2. 调入日期：第 $toWeek 周 ${WEEKDAY_LABELS[toDay - 1]} (${toDate.monthValue}/${toDate.dayOfMonth})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                StepperField(
                    label = "调入周次",
                    value = toWeek,
                    range = 1..maxWeeks,
                    onChange = { toWeek = it }
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAY_LABELS.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = toDay == idx + 1,
                            onClick = { toDay = idx + 1 },
                            label = { Text(label) }
                        )
                    }
                }
                if (targetCourses.isNotEmpty() && !isSameDay) {
                    Text(
                        text = "提示：目标日当天已有 ${targetCourses.size} 节课（${targetCourses.joinToString("、") { it.courseName }}）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("先清空目标日当天原有课程", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = clearTargetFirst, onCheckedChange = { clearTargetFirst = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = sourceCourses.isNotEmpty() && !isSameDay,
                onClick = {
                    onConfirm(fromWeek, fromDay, toWeek, toDay, clearTargetFirst)
                }
            ) {
                Text("确认调课 (${sourceCourses.size}节)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
