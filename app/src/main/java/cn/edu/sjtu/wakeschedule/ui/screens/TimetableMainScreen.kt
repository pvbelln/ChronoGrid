package cn.edu.sjtu.wakeschedule.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.BackgroundMode
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.model.TimeAxisMode
import cn.edu.sjtu.wakeschedule.ui.components.CourseDeleteScope
import cn.edu.sjtu.wakeschedule.ui.components.CourseDetailDialog
import cn.edu.sjtu.wakeschedule.ui.components.CourseEditorDialog
import cn.edu.sjtu.wakeschedule.ui.components.ReminderSettingsDialog
import cn.edu.sjtu.wakeschedule.ui.components.RescheduleDayDialog
import cn.edu.sjtu.wakeschedule.ui.components.ScheduleManageDialog
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import cn.edu.sjtu.wakeschedule.ui.theme.PatternRenderer.drawComposePattern
import cn.edu.sjtu.wakeschedule.viewmodel.MainUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val SHORT_WEEKDAYS = mapOf(
    1 to "一", 2 to "二", 3 to "三", 4 to "四", 5 to "五", 6 to "六", 7 to "日"
)

@Composable
fun TimetableMainScreen(
    uiState: MainUiState,
    onNavigateImport: () -> Unit,
    onNavigateTimeScheme: () -> Unit,
    onNavigateCustomize: () -> Unit,
    onNavigateAbout: () -> Unit,
    onLoadSjtuSample: () -> Unit,
    onSaveCourse: (CourseEntity, Boolean) -> Unit,
    onDeleteCourseWithScope: (CourseEntity, CourseDeleteScope, Int) -> Unit,
    onRescheduleDay: (fromWeek: Int, fromDay: Int, toWeek: Int, toDay: Int, clearTargetDay: Boolean) -> Unit,
    onSwitchSchedule: (Long) -> Unit,
    onUpdateSchedule: (ScheduleEntity) -> Unit,
    onCreateSchedule: (String, LocalDate, Int, Long) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onUpdateReminder: (enabled: Boolean, minutesBefore: Int) -> Unit,
    onSendTestReminder: () -> Unit
) {
    val schedule = uiState.activeSchedule
    val theme = uiState.theme
    val totalWeeks = (schedule?.totalWeeks ?: 18).coerceAtLeast(1)
    val currentWeek = uiState.currentActualWeek.coerceIn(1, totalWeeks)

    val pagerState = rememberPagerState(
        initialPage = (currentWeek - 1).coerceIn(0, totalWeeks - 1),
        pageCount = { totalWeeks }
    )
    val scope = rememberCoroutineScope()

    // 当切换课表或修改开学日期导致当前周改变时自动对齐页码
    LaunchedEffect(schedule?.id, schedule?.startDateEpochDay, totalWeeks) {
        val target = (currentWeek - 1).coerceIn(0, totalWeeks - 1)
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    val displayedWeek = (pagerState.currentPage + 1).coerceIn(1, totalWeeks)
    var showWeekStrip by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var rescheduleInit by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var isCreatingCourse by remember { mutableStateOf(false) }
    var viewingOverlapCourses by remember { mutableStateOf<List<CourseEntity>?>(null) }

    val slotMap = remember(uiState.activeTimeSlots) {
        uiState.activeTimeSlots.associateBy { it.nodeIndex }
    }
    val maxNodes = remember(uiState.activeTimeSlots, uiState.courses) {
        maxOf(
            uiState.activeTimeSlots.maxOfOrNull { it.nodeIndex } ?: 14,
            uiState.courses.maxOfOrNull { it.endNode } ?: 12
        ).coerceAtLeast(10)
    }

    // 异步解码自定义壁纸
    val wallpaperBitmap by produceState<ImageBitmap?>(initialValue = null, theme.backgroundImagePath) {
        val path = theme.backgroundImagePath
        value = if (!path.isNullOrBlank() && File(path).exists()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            }
        } else null
    }

    val headerTextColor = ColorUtils.hexToComposeColor(theme.headerTextColorHex)
    val subTextColor = ColorUtils.hexToComposeColor(theme.subTextColorHex)
    val accentColor = ColorUtils.hexToComposeColor(theme.accentColorHex)

    // 弹窗处理
    viewingOverlapCourses?.let { group ->
        CourseDetailDialog(
            courses = group,
            currentWeek = displayedWeek,
            slotMap = slotMap,
            onDismiss = { viewingOverlapCourses = null },
            onEdit = { c ->
                viewingOverlapCourses = null
                editingCourse = c
            },
            onDeleteWithScope = { c, scope ->
                viewingOverlapCourses = null
                onDeleteCourseWithScope(c, scope, displayedWeek)
            }
        )
    }

    rescheduleInit?.let { (initWeek, initDay) ->
        if (schedule != null) {
            RescheduleDayDialog(
                schedule = schedule,
                allCourses = uiState.courses,
                initialFromWeek = initWeek,
                initialFromDayOfWeek = initDay,
                onDismiss = { rescheduleInit = null },
                onConfirm = { fw, fd, tw, td, clearTarget ->
                    onRescheduleDay(fw, fd, tw, td, clearTarget)
                    rescheduleInit = null
                }
            )
        }
    }

    if (isCreatingCourse || editingCourse != null) {
        if (schedule != null) {
            CourseEditorDialog(
                initialCourse = editingCourse,
                scheduleId = schedule.id,
                maxNodes = maxNodes,
                totalWeeks = totalWeeks,
                palette = ThemePresets.getPalette(theme.paletteId),
                onDismiss = {
                    isCreatingCourse = false
                    editingCourse = null
                },
                onSave = { entity, syncColor ->
                    onSaveCourse(entity, syncColor)
                    isCreatingCourse = false
                    editingCourse = null
                }
            )
        }
    }

    if (showScheduleDialog && schedule != null) {
        ScheduleManageDialog(
            schedules = uiState.schedules,
            activeSchedule = schedule,
            timeSchemes = uiState.timeSchemes,
            onDismiss = { showScheduleDialog = false },
            onSwitchSchedule = onSwitchSchedule,
            onUpdateSchedule = onUpdateSchedule,
            onCreateSchedule = onCreateSchedule,
            onDeleteSchedule = onDeleteSchedule,
            onOpenReschedule = {
                rescheduleInit = displayedWeek to LocalDate.now().dayOfWeek.value
            },
            onOpenReminderSettings = { showReminderDialog = true }
        )
    }

    if (showReminderDialog) {
        ReminderSettingsDialog(
            reminderConfig = theme.reminderConfig,
            schedule = schedule,
            slots = uiState.activeTimeSlots,
            courses = uiState.courses,
            onDismiss = { showReminderDialog = false },
            onSave = { enabled, mins ->
                onUpdateReminder(enabled, mins)
                showReminderDialog = false
            },
            onSendTest = onSendTestReminder
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 底层背景色 / 渐变 / 壁纸图层
        when {
            theme.backgroundMode == BackgroundMode.IMAGE && wallpaperBitmap != null -> {
                Image(
                    bitmap = wallpaperBitmap!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            ColorUtils.hexToComposeColor(
                                theme.wallpaperScrimColorHex,
                                theme.wallpaperScrimAlpha
                            )
                        )
                )
            }
            theme.backgroundMode == BackgroundMode.GRADIENT -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            ColorUtils.buildGradientBrush(
                                startHex = theme.backgroundColorHex,
                                endHex = theme.backgroundEndColorHex,
                                angleDeg = theme.gradientAngleDeg
                            )
                        )
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ColorUtils.hexToComposeColor(theme.backgroundColorHex))
                )
            }
        }

        // 2. 矢量底纹渲染层（圆点、方格、斜纹、波纹、蜂巢、宣纸噪点等 10 种底纹）
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawComposePattern(
                style = theme.patternStyle,
                colorHex = theme.patternColorHex,
                alpha = theme.patternAlpha,
                scale = theme.patternScale,
                strokeDp = theme.patternStrokeDp
            )
        }

        // 3. WakeUp 风格主视图结构
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 顶部状态头栏
            WakeUpTopHeader(
                today = LocalDate.now(),
                displayedWeek = displayedWeek,
                actualCurrentWeek = currentWeek,
                scheduleName = schedule?.name ?: "上海交大课表",
                reminderSummary = if (theme.reminderConfig.enabled) {
                    if (theme.reminderConfig.minutesBefore == 0) "准点" else "前${theme.reminderConfig.minutesBefore}分"
                } else "未开启",
                headerTextColor = headerTextColor,
                subTextColor = subTextColor,
                accentColor = accentColor,
                onToggleWeekStrip = { showWeekStrip = !showWeekStrip },
                onBackToCurrentWeek = {
                    scope.launch { pagerState.animateScrollToPage((currentWeek - 1).coerceAtLeast(0)) }
                },
                onOpenScheduleManager = { showScheduleDialog = true },
                onAddCourse = { isCreatingCourse = true },
                onNavigateImport = onNavigateImport,
                onNavigateTimeScheme = onNavigateTimeScheme,
                onNavigateCustomize = onNavigateCustomize,
                onOpenReminderSettings = { showReminderDialog = true },
                onOpenReschedule = {
                    rescheduleInit = displayedWeek to LocalDate.now().dayOfWeek.value
                },
                onNavigateAbout = onNavigateAbout
            )

            // 可折叠周次快选条
            AnimatedVisibility(visible = showWeekStrip) {
                WeekQuickSelectorStrip(
                    totalWeeks = totalWeeks,
                    displayedWeek = displayedWeek,
                    actualCurrentWeek = currentWeek,
                    courses = uiState.courses,
                    accentColor = accentColor,
                    textColor = headerTextColor,
                    onSelectWeek = { w ->
                        scope.launch { pagerState.animateScrollToPage(w - 1) }
                    },
                    onOpenReschedule = {
                        rescheduleInit = displayedWeek to LocalDate.now().dayOfWeek.value
                    }
                )
            }

            // 左右滑动切换周次容器
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageWeek = pageIndex + 1
                WeekTimetablePage(
                    week = pageWeek,
                    schedule = schedule,
                    slots = uiState.activeTimeSlots,
                    slotMap = slotMap,
                    maxNodes = maxNodes,
                    allCourses = uiState.courses,
                    theme = theme,
                    headerTextColor = headerTextColor,
                    subTextColor = subTextColor,
                    accentColor = accentColor,
                    onCourseGroupClick = { group -> viewingOverlapCourses = group },
                    onDayHeaderClick = { dow -> rescheduleInit = pageWeek to dow },
                    onNavigateImport = onNavigateImport,
                    onLoadSjtuSample = onLoadSjtuSample
                )
            }
        }
    }
}

@Composable
private fun WakeUpTopHeader(
    today: LocalDate,
    displayedWeek: Int,
    actualCurrentWeek: Int,
    scheduleName: String,
    reminderSummary: String,
    headerTextColor: Color,
    subTextColor: Color,
    accentColor: Color,
    onToggleWeekStrip: () -> Unit,
    onBackToCurrentWeek: () -> Unit,
    onOpenScheduleManager: () -> Unit,
    onAddCourse: () -> Unit,
    onNavigateImport: () -> Unit,
    onNavigateTimeScheme: () -> Unit,
    onNavigateCustomize: () -> Unit,
    onOpenReminderSettings: () -> Unit,
    onOpenReschedule: () -> Unit,
    onNavigateAbout: () -> Unit
) {
    val dateStr = remember(today) { today.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")) }
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleWeekStrip() }
                        .padding(end = 4.dp, top = 1.dp, bottom = 1.dp)
                ) {
                    Text(
                        text = "第 $displayedWeek 周",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = headerTextColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = "切换周次",
                        tint = headerTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (displayedWeek != actualCurrentWeek) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = 0.14f))
                            .clickable { onBackToCurrentWeek() }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "回第${actualCurrentWeek}周",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenScheduleManager() }
                    .padding(vertical = 1.dp)
            ) {
                Text(
                    text = "$dateStr · $scheduleName ▾",
                    fontSize = 12.sp,
                    color = subTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (displayedWeek != actualCurrentWeek) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "非本周",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onAddCourse, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Add, contentDescription = "添加课程", tint = headerTextColor, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = onNavigateImport, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.CloudDownload, contentDescription = "交大教务导入与导出", tint = headerTextColor, modifier = Modifier.size(21.dp))
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "更多功能与设置", tint = headerTextColor, modifier = Modifier.size(21.dp))
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("界面与小组件美化") },
                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, tint = accentColor) },
                        onClick = {
                            menuExpanded = false
                            onNavigateCustomize()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("时间方案与每节时长") },
                        leadingIcon = { Icon(Icons.Default.AccessTime, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onNavigateTimeScheme()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("上课提醒 ($reminderSummary)") },
                        leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenReminderSettings()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("整天调课") },
                        leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenReschedule()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("课表与学期设置") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenScheduleManager()
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = { Text("关于应用") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onNavigateAbout()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekQuickSelectorStrip(
    totalWeeks: Int,
    displayedWeek: Int,
    actualCurrentWeek: Int,
    courses: List<CourseEntity>,
    accentColor: Color,
    textColor: Color,
    onSelectWeek: (Int) -> Unit,
    onOpenReschedule: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .clickable { onOpenReschedule() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "整天调课",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = "移动某天",
                    fontSize = 10.sp,
                    color = accentColor.copy(alpha = 0.85f)
                )
            }
        }
        items((1..totalWeeks).toList()) { w ->
            val selected = w == displayedWeek
            val isCurrent = w == actualCurrentWeek
            val activeCount = courses.count { it.isActiveInWeek(w) }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            selected -> accentColor
                            isCurrent -> accentColor.copy(alpha = 0.14f)
                            else -> textColor.copy(alpha = 0.06f)
                        }
                    )
                    .clickable { onSelectWeek(w) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "第${w}周",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else textColor
                )
                Text(
                    text = if (isCurrent) "本周·${activeCount}节" else "${activeCount}节",
                    fontSize = 10.sp,
                    color = if (selected) Color.White.copy(alpha = 0.9f) else textColor.copy(alpha = 0.65f)
                )
            }
        }
    }
}

private data class PlacedCourseStack(
    val primary: CourseEntity,
    val primaryIsActive: Boolean,
    val allCourses: List<CourseEntity>,
    val startOffsetDp: Dp,
    val heightDp: Dp
)

@Composable
private fun WeekTimetablePage(
    week: Int,
    schedule: ScheduleEntity?,
    slots: List<TimeSlotEntity>,
    slotMap: Map<Int, TimeSlotEntity>,
    maxNodes: Int,
    allCourses: List<CourseEntity>,
    theme: ThemeConfig,
    headerTextColor: Color,
    subTextColor: Color,
    accentColor: Color,
    onCourseGroupClick: (List<CourseEntity>) -> Unit,
    onDayHeaderClick: (Int) -> Unit,
    onNavigateImport: () -> Unit,
    onLoadSjtuSample: () -> Unit
) {
    val today = LocalDate.now()
    val visibleDays = remember(theme.showWeekend, theme.mondayFirst) {
        val base = if (theme.mondayFirst) listOf(1, 2, 3, 4, 5, 6, 7) else listOf(7, 1, 2, 3, 4, 5, 6)
        if (theme.showWeekend) base else base.filter { it in 1..5 }
    }

    val timeAxisWidth = 46.dp
    val firstDayDate = schedule?.dateForWeekAndDay(week, visibleDays.first()) ?: today

    Column(modifier = Modifier.fillMaxSize()) {
        // 横轴：月份 + 星期日期头栏
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(timeAxisWidth)
            ) {
                Text(
                    text = "${firstDayDate.monthValue}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = headerTextColor
                )
                Text(
                    text = "月",
                    fontSize = 10.sp,
                    color = subTextColor
                )
            }

            visibleDays.forEach { dow ->
                val date = schedule?.dateForWeekAndDay(week, dow)
                val isToday = date == today
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isToday) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onDayHeaderClick(dow) }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "周${SHORT_WEEKDAYS[dow]}",
                        fontSize = 12.sp,
                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isToday) accentColor else headerTextColor
                    )
                    if (date != null) {
                        Text(
                            text = "${date.monthValue}/${date.dayOfMonth}",
                            fontSize = 10.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) accentColor else subTextColor
                        )
                    }
                }
            }
        }

        // 纵轴时间网格 + 课程卡片区
        val scrollState = rememberScrollState()
        val proportional = theme.timeAxisMode == TimeAxisMode.PROPORTIONAL_TIME

        val minDayMin = remember(slots, allCourses) {
            val minSlot = slots.minOfOrNull { it.startMinute } ?: (8 * 60)
            val minCourse = allCourses.minOfOrNull { it.resolveStartMinute(slotMap) } ?: minSlot
            (minOf(minSlot, minCourse) - 10).coerceAtLeast(6 * 60)
        }
        val maxDayMin = remember(slots, allCourses) {
            val maxSlot = slots.maxOfOrNull { it.endMinute } ?: (21 * 60 + 15)
            val maxCourse = allCourses.maxOfOrNull { it.resolveEndMinute(slotMap) } ?: maxSlot
            (maxOf(maxSlot, maxCourse) + 15).coerceAtMost(23 * 60 + 45)
        }

        val dpPerMinute = (theme.slotHeightDp / 52f).coerceIn(0.8f, 2.4f)
        val totalGridHeightDp: Dp = if (proportional) {
            ((maxDayMin - minDayMin).coerceAtLeast(360) * dpPerMinute).dp
        } else {
            (maxNodes * theme.slotHeightDp).dp
        }

        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                val totalWidth = maxWidth
                val dayColWidth = ((totalWidth - timeAxisWidth) / visibleDays.size).coerceAtLeast(32.dp)
                val gridLineColor = ColorUtils.hexToComposeColor(theme.gridLineColorHex, theme.gridLineAlpha)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalGridHeightDp + 36.dp)
                ) {
                    // 1. 背景时间网格辅助线
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalGridHeightDp)
                    ) {
                        val leftPx = timeAxisWidth.toPx()
                        val colPx = dayColWidth.toPx()
                        // 纵向星期列分隔线
                        for (i in 0..visibleDays.size) {
                            val x = leftPx + i * colPx
                            drawLine(
                                color = gridLineColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        // 横向时间刻度线：比例轴按均匀整点(每60分钟)绘制，经典轴按等高节次绘制
                        if (proportional) {
                            val firstHour = ((minDayMin + 59) / 60) * 60
                            var m = firstHour
                            while (m <= maxDayMin) {
                                val y = ((m - minDayMin) * dpPerMinute).dp.toPx()
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(leftPx, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                                m += 60
                            }
                        } else {
                            for (node in 0..maxNodes) {
                                val y = (node * theme.slotHeightDp).dp.toPx()
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(leftPx, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }
                    }

                    // 2. 左侧纵轴时间栏（显示节次与自定义每节起止时间）
                    Box(
                        modifier = Modifier
                            .width(timeAxisWidth)
                            .height(totalGridHeightDp)
                    ) {
                        if (proportional) {
                            val displaySlots = if (slots.isNotEmpty()) slots else (1..maxNodes).map {
                                TimeSlotEntity(schemeId = 0, nodeIndex = it, startMinute = 480 + (it - 1) * 55, durationMinutes = 45)
                            }
                            displaySlots.forEach { slot ->
                                val topDp = ((slot.startMinute - minDayMin) * dpPerMinute).dp
                                val hDp = (slot.durationMinutes * dpPerMinute).dp.coerceAtLeast(28.dp)
                                TimeAxisLabelCell(
                                    nodeIndex = slot.nodeIndex,
                                    startText = slot.startTimeText,
                                    endText = slot.endTimeText,
                                    headerTextColor = headerTextColor,
                                    subTextColor = subTextColor,
                                    fontScale = theme.fontScale,
                                    modifier = Modifier
                                        .offset(y = topDp)
                                        .width(timeAxisWidth)
                                        .height(hDp)
                                )
                            }
                        } else {
                            for (node in 1..maxNodes) {
                                val slot = slotMap[node]
                                TimeAxisLabelCell(
                                    nodeIndex = node,
                                    startText = slot?.startTimeText ?: "",
                                    endText = slot?.endTimeText ?: "",
                                    headerTextColor = headerTextColor,
                                    subTextColor = subTextColor,
                                    fontScale = theme.fontScale,
                                    modifier = Modifier
                                        .offset(y = ((node - 1) * theme.slotHeightDp).dp)
                                        .width(timeAxisWidth)
                                        .height(theme.slotHeightDp.dp)
                                )
                            }
                        }
                    }

                    // 3. 实时当前时间指针线（仅在比例时间轴且当天在当前页时显示）
                    if (proportional) {
                        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
                        val todayIndex = visibleDays.indexOfFirst { dow ->
                            schedule?.dateForWeekAndDay(week, dow) == today
                        }
                        if (todayIndex >= 0 && nowMin in minDayMin..maxDayMin) {
                            val lineY = ((nowMin - minDayMin) * dpPerMinute).dp
                            val lineX = timeAxisWidth + dayColWidth * todayIndex
                            Box(
                                modifier = Modifier
                                    .offset(x = lineX, y = lineY)
                                    .width(dayColWidth)
                                    .height(2.dp)
                                    .background(accentColor)
                            )
                        }
                    }

                    // 4. 各星期列课程卡片放置
                    visibleDays.forEachIndexed { colIndex, dow ->
                        val dayCourses = allCourses.filter { c ->
                            c.dayOfWeek == dow && (c.isActiveInWeek(week) || theme.showNonCurrentWeek)
                        }
                        val stacks = remember(dayCourses, week, proportional, minDayMin, dpPerMinute, theme.slotHeightDp, slotMap) {
                            buildDayCourseStacks(
                                dayCourses = dayCourses,
                                week = week,
                                proportional = proportional,
                                minDayMin = minDayMin,
                                dpPerMinute = dpPerMinute,
                                slotHeightDp = theme.slotHeightDp,
                                slotMap = slotMap
                            )
                        }

                        val colX = timeAxisWidth + dayColWidth * colIndex
                        stacks.forEach { stack ->
                            CourseGridCard(
                                stack = stack,
                                theme = theme,
                                modifier = Modifier
                                    .offset(x = colX, y = stack.startOffsetDp)
                                    .width(dayColWidth)
                                    .height(stack.heightDp),
                                onClick = { onCourseGroupClick(stack.allCourses) }
                            )
                        }
                    }
                }
            }

            // 空课表引导浮层
            if (allCourses.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(22.dp)
                    ) {
                        Text(
                            text = "欢迎使用 唤醒课表·交大版",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "支持从上海交大教学信息服务网 (i.sjtu.edu.cn) 一键导入课表，或自由定制颜色、底纹、透明度与桌面小组件。",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onNavigateImport,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("从上海交大教务网 (i.sjtu.edu.cn) 导入")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onLoadSjtuSample,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("一键载入交大示例课表体验")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeAxisLabelCell(
    nodeIndex: Int,
    startText: String,
    endText: String,
    headerTextColor: Color,
    subTextColor: Color,
    fontScale: Float,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 2.dp)
    ) {
        Text(
            text = "$nodeIndex",
            fontSize = (12f * fontScale).sp,
            fontWeight = FontWeight.Bold,
            color = headerTextColor
        )
        if (startText.isNotEmpty()) {
            Text(
                text = startText,
                fontSize = (8.8f * fontScale).sp,
                lineHeight = (10f * fontScale).sp,
                color = subTextColor
            )
        }
        if (endText.isNotEmpty()) {
            Text(
                text = endText,
                fontSize = (8.8f * fontScale).sp,
                lineHeight = (10f * fontScale).sp,
                color = subTextColor.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun CourseGridCard(
    stack: PlacedCourseStack,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val course = stack.primary
    val effectiveAlpha = if (stack.primaryIsActive) theme.cardAlpha else theme.nonCurrentWeekAlpha
    val bgColor = ColorUtils.hexToComposeColor(course.colorHex, effectiveAlpha)

    val textColor = when {
        course.customTextColorHex != null -> ColorUtils.hexToComposeColor(course.customTextColorHex)
        !theme.courseTextColorAuto -> ColorUtils.hexToComposeColor(theme.customCourseTextColorHex)
        effectiveAlpha < 0.42f -> ColorUtils.hexToComposeColor(theme.headerTextColorHex)
        else -> ColorUtils.autoContrastTextColor(course.colorHex)
    }

    val shape = RoundedCornerShape(theme.cardCornerRadiusDp.dp)
    val gap = theme.cardGapDp.dp

    Box(
        modifier = modifier
            .padding(gap)
            .clip(shape)
            .background(bgColor)
            .then(
                if (theme.cardBorderEnabled && theme.cardBorderAlpha > 0.01f) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = theme.cardBorderAlpha),
                        shape = shape
                    )
                } else Modifier
            )
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            val prefix = if (!stack.primaryIsActive) "[非本周]\n" else ""
            Text(
                text = "$prefix${course.courseName}",
                color = textColor,
                fontSize = (11f * theme.fontScale).sp,
                lineHeight = (13.2f * theme.fontScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            if (course.room.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "@${course.room}",
                    color = textColor.copy(alpha = 0.92f),
                    fontSize = (9.5f * theme.fontScale).sp,
                    lineHeight = (11.2f * theme.fontScale).sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (course.teacher.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = course.teacher,
                    color = textColor.copy(alpha = 0.80f),
                    fontSize = (8.8f * theme.fontScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 重叠课程角标提示（置于右下角，避免遮挡顶部课程名或[非本周]标签）
        if (stack.allCourses.size > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "+${stack.allCourses.size - 1}",
                    color = Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun buildDayCourseStacks(
    dayCourses: List<CourseEntity>,
    week: Int,
    proportional: Boolean,
    minDayMin: Int,
    dpPerMinute: Float,
    slotHeightDp: Float,
    slotMap: Map<Int, TimeSlotEntity>
): List<PlacedCourseStack> {
    if (dayCourses.isEmpty()) return emptyList()

    data class IntervalItem(
        val course: CourseEntity,
        val isActive: Boolean,
        val startVal: Int,
        val endVal: Int
    )

    val intervals = dayCourses.map { c ->
        val s = if (proportional) c.resolveStartMinute(slotMap) else c.startNode
        val e = if (proportional) c.resolveEndMinute(slotMap) else c.endNode
        IntervalItem(c, c.isActiveInWeek(week), s, e)
    }.sortedWith(compareBy<IntervalItem> { it.startVal }.thenByDescending { it.isActive })

    // 聚合时间段相交的课程卡片，优先展示本周生效课程
    val groups = mutableListOf<MutableList<IntervalItem>>()
    for (item in intervals) {
        val targetGroup = groups.lastOrNull { grp ->
            val grpEnd = grp.maxOf { it.endVal }
            if (proportional) item.startVal < grpEnd else item.startVal <= grpEnd
        }
        if (targetGroup != null) {
            targetGroup += item
        } else {
            groups += mutableListOf(item)
        }
    }

    return groups.map { grp ->
        val sortedGrp = grp.sortedByDescending { it.isActive }
        val primary = sortedGrp.first()
        val topDp: Dp
        val heightDp: Dp
        if (proportional) {
            topDp = ((primary.startVal - minDayMin) * dpPerMinute).dp
            heightDp = ((primary.endVal - primary.startVal).coerceAtLeast(25) * dpPerMinute).dp
        } else {
            topDp = ((primary.course.startNode - 1) * slotHeightDp).dp
            heightDp = (primary.course.stepNodes.coerceAtLeast(1) * slotHeightDp).dp
        }
        PlacedCourseStack(
            primary = primary.course,
            primaryIsActive = primary.isActive,
            allCourses = sortedGrp.map { it.course },
            startOffsetDp = topDp,
            heightDp = heightDp
        )
    }
}
