package cn.edu.sjtu.wakeschedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSchemeEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.ReminderConfig
import cn.edu.sjtu.wakeschedule.ui.components.ReminderSettingsDialog
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeSchemeScreen(
    schemes: List<TimeSchemeEntity>,
    activeSchedule: ScheduleEntity?,
    activeSlots: List<TimeSlotEntity>,
    courses: List<CourseEntity>,
    reminderConfig: ReminderConfig,
    observeSlots: (Long) -> Flow<List<TimeSlotEntity>>,
    onBack: () -> Unit,
    onApplySchemeToSchedule: (Long) -> Unit,
    onUpdateScheme: (schemeId: Long, newName: String?, slots: List<TimeSlotEntity>) -> Unit,
    onSaveAsNewScheme: (schemeName: String, slots: List<TimeSlotEntity>, applyNow: Boolean) -> Unit,
    onDeleteCustomScheme: (Long) -> Unit,
    onUpdateReminder: (enabled: Boolean, minutesBefore: Int) -> Unit,
    onSendTestReminder: () -> Unit
) {
    val activeScheduleSchemeId = activeSchedule?.timeSchemeId
    val initialSchemeId = activeScheduleSchemeId
        ?: schemes.firstOrNull()?.id
        ?: 1L
    var selectedSchemeId by remember(schemes.size) { mutableLongStateOf(initialSchemeId) }
    val selectedScheme = schemes.firstOrNull { it.id == selectedSchemeId } ?: schemes.firstOrNull()

    val dbSlots by remember(selectedScheme?.id) {
        observeSlots(selectedScheme?.id ?: initialSchemeId)
    }.collectAsState(initial = emptyList())

    var draftSlots by remember { mutableStateOf<List<TimeSlotEntity>>(emptyList()) }
    var cascadeShift by remember { mutableStateOf(true) }
    var editingSlotIndex by remember { mutableIntStateOf(-1) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var pendingDeleteScheme by remember { mutableStateOf<TimeSchemeEntity?>(null) }

    if (showReminderDialog) {
        ReminderSettingsDialog(
            reminderConfig = reminderConfig,
            schedule = activeSchedule,
            slots = activeSlots,
            courses = courses,
            onDismiss = { showReminderDialog = false },
            onSave = { enabled, mins ->
                onUpdateReminder(enabled, mins)
                showReminderDialog = false
            },
            onSendTest = onSendTestReminder
        )
    }

    pendingDeleteScheme?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteScheme = null },
            title = { Text("确认删除时间方案", fontWeight = FontWeight.Bold) },
            text = { Text("确定要删除自定义时间方案「${target.name}」吗？使用该方案的课表将自动回退至默认作息。") },
            confirmButton = {
                Button(onClick = {
                    onDeleteCustomScheme(target.id)
                    pendingDeleteScheme = null
                }) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteScheme = null }) { Text("取消") }
            }
        )
    }

    LaunchedEffect(selectedScheme?.id, dbSlots) {
        if (dbSlots.isNotEmpty()) {
            draftSlots = dbSlots.sortedBy { it.nodeIndex }
        }
    }

    // 单节精确时间编辑弹窗
    if (editingSlotIndex in draftSlots.indices) {
        val target = draftSlots[editingSlotIndex]
        SlotExactEditDialog(
            slot = target,
            onDismiss = { editingSlotIndex = -1 },
            onConfirm = { newStartMin, newDurMin ->
                draftSlots = updateSlotInList(
                    list = draftSlots,
                    index = editingSlotIndex,
                    newStartMin = newStartMin,
                    newDuration = newDurMin,
                    cascade = cascadeShift
                )
                editingSlotIndex = -1
            }
        )
    }

    // 另存为新时间方案弹窗
    if (showSaveAsDialog) {
        SaveAsTimeSchemeDialog(
            defaultName = "${selectedScheme?.name ?: "作息"} (自定义)",
            onDismiss = { showSaveAsDialog = false },
            onConfirm = { newName, applyNow ->
                onSaveAsNewScheme(newName, draftSlots, applyNow)
                showSaveAsDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("每节时间与时间方案管理", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp, shadowElevation = 8.dp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSaveAsDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CopyAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("另存为新方案")
                    }
                    Button(
                        onClick = {
                            selectedScheme?.let { scheme ->
                                onUpdateScheme(scheme.id, scheme.name, draftSlots)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("保存当前方案")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = innerPadding.calculateBottomPadding() + 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 0. 上课提醒快捷卡片
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showReminderDialog = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("上课提醒通知", fontWeight = FontWeight.Bold)
                            Text(
                                text = if (reminderConfig.enabled) {
                                    if (reminderConfig.minutesBefore == 0) "已开启 · 上课准点通知"
                                    else "已开启 · 课前 ${reminderConfig.minutesBefore} 分钟系统通知"
                                } else {
                                    "未开启 · 点击设置课前 0–30 分钟提醒"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showReminderDialog = true }) {
                            Text("设置")
                        }
                    }
                }
            }

            // 1. 已保存的时间方案列表切换栏
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("选择或切换时间方案", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(schemes) { scheme ->
                                val isCurrent = scheme.id == selectedScheme?.id
                                val isBound = scheme.id == activeScheduleSchemeId
                                FilterChip(
                                    selected = isCurrent,
                                    onClick = { selectedSchemeId = scheme.id },
                                    label = {
                                        Text(
                                            if (isBound) "${scheme.name} [使用中]" else scheme.name
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val isUsingThis = selectedScheme?.id == activeScheduleSchemeId
                            if (isUsingThis) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "当前课表正在使用此时间方案",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else if (selectedScheme != null) {
                                Button(onClick = { onApplySchemeToSchedule(selectedScheme.id) }) {
                                    Text("将此方案应用到当前课表")
                                }
                            }

                            if (selectedScheme != null && !selectedScheme.isBuiltIn) {
                                IconButton(onClick = { pendingDeleteScheme = selectedScheme }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "删除此自定义方案",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. 批量工具与顺延开关
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("修改节次后自动顺延后续节次", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("保持课间休息时长不变，省去逐节调整", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = cascadeShift, onCheckedChange = { cascadeShift = it })
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    val last = draftSlots.lastOrNull()
                                    val nextIndex = (last?.nodeIndex ?: 0) + 1
                                    val nextStart = ((last?.endMinute ?: (8 * 60 - 10)) + 10).coerceAtMost(23 * 60)
                                    draftSlots = draftSlots + TimeSlotEntity(
                                        schemeId = selectedScheme?.id ?: 0L,
                                        nodeIndex = nextIndex,
                                        startMinute = nextStart,
                                        durationMinutes = last?.durationMinutes ?: 45
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) },
                                label = { Text("增加一节 (${draftSlots.size + 1}节)") }
                            )
                            if (draftSlots.size > 4) {
                                AssistChip(
                                    onClick = { draftSlots = draftSlots.dropLast(1) },
                                    leadingIcon = { Icon(Icons.Default.Remove, null, Modifier.size(16.dp)) },
                                    label = { Text("减少末节") }
                                )
                            }
                            listOf(40, 45, 50).forEach { mins ->
                                AssistChip(
                                    onClick = {
                                        draftSlots = applyUniformDuration(draftSlots, mins, keepBreaks = cascadeShift)
                                    },
                                    label = { Text("全设 ${mins} 分钟") }
                                )
                            }
                        }
                    }
                }
            }

            // 3. 每一节课开始时间与持续时间明细卡片
            itemsIndexed(draftSlots, key = { _, item -> item.nodeIndex }) { index, slot ->
                val prevSlot = draftSlots.getOrNull(index - 1)
                val breakGap = if (prevSlot != null) slot.startMinute - prevSlot.endMinute else null

                Column {
                    if (breakGap != null && breakGap > 0) {
                        Text(
                            text = if (breakGap >= 25) "── 大课间 / 午晚休 $breakGap 分钟 ──" else "课间休息 $breakGap 分钟",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 4.dp)
                        )
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "第 ${slot.nodeIndex} 节",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${slot.startTimeText} — ${slot.endTimeText}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                        .clickable { editingSlotIndex = index }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // 开始时间快捷微调
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("开始:", style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = {
                                        draftSlots = updateSlotInList(
                                            draftSlots, index,
                                            (slot.startMinute - 5).coerceAtLeast(5 * 60),
                                            slot.durationMinutes,
                                            cascadeShift
                                        )
                                    }) { Text("-5分") }
                                    Text(
                                        text = slot.startTimeText,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { editingSlotIndex = index }
                                    )
                                    TextButton(onClick = {
                                        draftSlots = updateSlotInList(
                                            draftSlots, index,
                                            (slot.startMinute + 5).coerceAtMost(23 * 60),
                                            slot.durationMinutes,
                                            cascadeShift
                                        )
                                    }) { Text("+5分") }
                                }

                                // 持续时间快捷微调
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("时长:", style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = {
                                        draftSlots = updateSlotInList(
                                            draftSlots, index,
                                            slot.startMinute,
                                            (slot.durationMinutes - 5).coerceAtLeast(15),
                                            cascadeShift
                                        )
                                    }) { Text("-5") }
                                    Text(
                                        text = "${slot.durationMinutes}分",
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { editingSlotIndex = index }
                                    )
                                    TextButton(onClick = {
                                        draftSlots = updateSlotInList(
                                            draftSlots, index,
                                            slot.startMinute,
                                            (slot.durationMinutes + 5).coerceAtMost(240),
                                            cascadeShift
                                        )
                                    }) { Text("+5") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun updateSlotInList(
    list: List<TimeSlotEntity>,
    index: Int,
    newStartMin: Int,
    newDuration: Int,
    cascade: Boolean
): List<TimeSlotEntity> {
    if (index !in list.indices) return list
    val mutable = list.toMutableList()
    val oldEnd = mutable[index].endMinute
    val updated = mutable[index].copy(
        startMinute = newStartMin.coerceIn(0, 23 * 60 + 50),
        durationMinutes = newDuration.coerceIn(10, 300)
    )
    mutable[index] = updated

    if (cascade) {
        val delta = updated.endMinute - oldEnd
        if (delta != 0) {
            for (j in (index + 1) until mutable.size) {
                val shiftedStart = (mutable[j].startMinute + delta).coerceIn(0, 23 * 60 + 50)
                mutable[j] = mutable[j].copy(startMinute = shiftedStart)
            }
        }
    }
    return mutable
}

private fun applyUniformDuration(
    list: List<TimeSlotEntity>,
    newDuration: Int,
    keepBreaks: Boolean
): List<TimeSlotEntity> {
    if (list.isEmpty()) return list
    if (!keepBreaks) {
        return list.map { it.copy(durationMinutes = newDuration) }
    }
    val breaks = (0 until list.lastIndex).map { i ->
        (list[i + 1].startMinute - list[i].endMinute).coerceAtLeast(5)
    }
    val result = mutableListOf<TimeSlotEntity>()
    var curStart = list.first().startMinute
    list.forEachIndexed { idx, slot ->
        val updated = slot.copy(startMinute = curStart, durationMinutes = newDuration)
        result += updated
        if (idx < breaks.size) {
            curStart = (updated.endMinute + breaks[idx]).coerceAtMost(23 * 60 + 30)
        }
    }
    return result
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotExactEditDialog(
    slot: TimeSlotEntity,
    onDismiss: () -> Unit,
    onConfirm: (startMin: Int, durationMin: Int) -> Unit
) {
    var startStr by remember(slot) { mutableStateOf(slot.startTimeText) }
    var durationStr by remember(slot) { mutableStateOf(slot.durationMinutes.toString()) }

    val parsedStart = TimeSlotEntity.parseTime(startStr)
    val parsedDur = durationStr.toIntOrNull()?.takeIf { it in 10..300 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("精确编辑 第 ${slot.nodeIndex} 节", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startStr,
                    onValueChange = { startStr = it },
                    label = { Text("开始时间 (24小时制 HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("持续时间 (分钟，10~300)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(35, 40, 45, 50, 60, 90, 120).forEach { d ->
                        FilterChip(
                            selected = durationStr == d.toString(),
                            onClick = { durationStr = d.toString() },
                            label = { Text("${d}分") }
                        )
                    }
                }
                if (parsedStart != null && parsedDur != null) {
                    Text(
                        text = "计算结束时间：${TimeSlotEntity.formatMinute(parsedStart + parsedDur)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedStart != null && parsedDur != null,
                onClick = {
                    if (parsedStart != null && parsedDur != null) {
                        onConfirm(parsedStart, parsedDur)
                    }
                }
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun SaveAsTimeSchemeDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (schemeName: String, applyToSchedule: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var applyNow by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("另存为新时间方案", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("新时间方案名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("立即绑定到当前课表", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = applyNow, onCheckedChange = { applyNow = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), applyNow) }
            ) { Text("保存新方案") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
