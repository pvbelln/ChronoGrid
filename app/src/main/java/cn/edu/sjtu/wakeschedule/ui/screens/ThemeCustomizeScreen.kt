package cn.edu.sjtu.wakeschedule.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.sjtu.wakeschedule.data.DefaultTimeSchemes
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.BackgroundMode
import cn.edu.sjtu.wakeschedule.model.PatternStyle
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.ThemePreset
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.model.TimeAxisMode
import cn.edu.sjtu.wakeschedule.model.WidgetThemeConfig
import cn.edu.sjtu.wakeschedule.ui.components.ColorPickerDialog
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import cn.edu.sjtu.wakeschedule.ui.theme.PatternRenderer.drawComposePattern
import cn.edu.sjtu.wakeschedule.widget.WeekWidgetRenderer

private data class ActiveColorRequest(
    val title: String,
    val initialHex: Long,
    val onApply: (Long) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeCustomizeScreen(
    theme: ThemeConfig,
    schedule: ScheduleEntity?,
    slots: List<TimeSlotEntity>,
    courses: List<CourseEntity>,
    onBack: () -> Unit,
    onUpdateTheme: ((ThemeConfig) -> ThemeConfig) -> Unit,
    onApplyPreset: (preset: ThemePreset, recolorCourses: Boolean, syncWidget: Boolean) -> Unit,
    onApplyPalette: (String) -> Unit,
    onPickWallpaper: (android.net.Uri) -> Unit,
    onClearWallpaper: () -> Unit,
    onSyncWidgetFromMain: () -> Unit,
    onPinWidget: (isWeekWidget: Boolean) -> Unit,
    onRefreshWidgets: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var recolorOnPreset by remember { mutableStateOf(true) }
    var syncWidgetOnPreset by remember { mutableStateOf(true) }
    var colorRequest by remember { mutableStateOf<ActiveColorRequest?>(null) }
    var showClearWallpaperConfirm by remember { mutableStateOf(false) }

    if (showClearWallpaperConfirm) {
        AlertDialog(
            onDismissRequest = { showClearWallpaperConfirm = false },
            title = { Text("确认清除壁纸", fontWeight = FontWeight.Bold) },
            text = { Text("确定要移除当前自定义背景壁纸并恢复为渐变背景吗？") },
            confirmButton = {
                Button(onClick = {
                    onClearWallpaper()
                    showClearWallpaperConfirm = false
                }) { Text("确认清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearWallpaperConfirm = false }) { Text("取消") }
            }
        )
    }

    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(onPickWallpaper) }

    colorRequest?.let { req ->
        ColorPickerDialog(
            title = req.title,
            initialColorHex = req.initialHex,
            onDismiss = { colorRequest = null },
            onColorSelected = { hex ->
                req.onApply(hex)
                colorRequest = null
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("课表与小组件深度美化", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("课表主界面美化") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("桌面小组件美化") }
                )
            }

            // 顶部实时交互预览窗（所见即所得查看颜色、底纹与全维度透明度）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (selectedTab == 0) {
                    MainScreenLiveMiniPreview(theme = theme)
                } else {
                    WidgetLiveBitmapPreview(
                        theme = theme,
                        schedule = schedule,
                        slots = slots,
                        courses = courses
                    )
                }
            }

            if (selectedTab == 0) {
                MainThemeControlsList(
                    theme = theme,
                    recolorOnPreset = recolorOnPreset,
                    onRecolorToggle = { recolorOnPreset = it },
                    syncWidgetOnPreset = syncWidgetOnPreset,
                    onSyncWidgetToggle = { syncWidgetOnPreset = it },
                    onApplyPreset = { p -> onApplyPreset(p, recolorOnPreset, syncWidgetOnPreset) },
                    onApplyPalette = onApplyPalette,
                    onUpdateTheme = onUpdateTheme,
                    onOpenColorPicker = { title, init, cb ->
                        colorRequest = ActiveColorRequest(title, init, cb)
                    },
                    onPickWallpaper = { wallpaperPicker.launch("image/*") },
                    onClearWallpaper = { showClearWallpaperConfirm = true }
                )
            } else {
                WidgetThemeControlsList(
                    widgetTheme = theme.widgetTheme,
                    onUpdateWidgetTheme = { transform ->
                        onUpdateTheme { cur -> cur.copy(widgetTheme = transform(cur.widgetTheme)) }
                    },
                    onSyncFromMain = onSyncWidgetFromMain,
                    onPinTodayWidget = { onPinWidget(false) },
                    onPinWeekWidget = { onPinWidget(true) },
                    onRefreshWidgets = onRefreshWidgets,
                    onOpenColorPicker = { title, init, cb ->
                        colorRequest = ActiveColorRequest(title, init, cb)
                    }
                )
            }
        }
    }
}

@Composable
private fun MainScreenLiveMiniPreview(theme: ThemeConfig) {
    val palette = ThemePresets.getPalette(theme.paletteId)
    val c1 = palette.colors.getOrElse(0) { 0xFFC8161D }
    val c2 = palette.colors.getOrElse(1) { 0xFF2B5B84 }
    val c3 = palette.colors.getOrElse(2) { 0xFF2E7D6B }

    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 背景层
            if (theme.backgroundMode == BackgroundMode.GRADIENT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            ColorUtils.buildGradientBrush(
                                theme.backgroundColorHex,
                                theme.backgroundEndColorHex,
                                theme.gradientAngleDeg
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ColorUtils.hexToComposeColor(theme.backgroundColorHex))
                )
            }

            // 底纹层
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawComposePattern(
                    style = theme.patternStyle,
                    colorHex = theme.patternColorHex,
                    alpha = theme.patternAlpha,
                    scale = theme.patternScale,
                    strokeDp = theme.patternStrokeDp
                )
            }

            // 迷你预览课程块
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "主界面实时预览 · ${theme.patternStyle.label}",
                        color = ColorUtils.hexToComposeColor(theme.headerTextColorHex),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "卡片透明度 ${(theme.cardAlpha * 100).toInt()}%",
                        color = ColorUtils.hexToComposeColor(theme.accentColorHex),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy((theme.cardGapDp * 2).dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    MiniCourseChip("数学分析\n@东上院102", c1, theme.cardAlpha, theme, Modifier.weight(1f))
                    MiniCourseChip("程序设计\n@下院215", c2, theme.cardAlpha, theme, Modifier.weight(1f))
                    MiniCourseChip("[非本周]\n大学物理", c3, theme.nonCurrentWeekAlpha, theme, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MiniCourseChip(
    title: String,
    colorHex: Long,
    alpha: Float,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(theme.cardCornerRadiusDp.dp)
    val txtColor = if (!theme.courseTextColorAuto) {
        ColorUtils.hexToComposeColor(theme.customCourseTextColorHex)
    } else if (alpha < 0.42f) {
        ColorUtils.hexToComposeColor(theme.headerTextColorHex)
    } else {
        ColorUtils.autoContrastTextColor(colorHex)
    }
    Box(
        modifier = modifier
            .height(86.dp)
            .clip(shape)
            .background(ColorUtils.hexToComposeColor(colorHex, alpha))
            .then(
                if (theme.cardBorderEnabled) {
                    Modifier.border(1.dp, Color.White.copy(alpha = theme.cardBorderAlpha), shape)
                } else Modifier
            )
            .padding(6.dp)
    ) {
        Text(
            text = title,
            color = txtColor,
            fontSize = (10.5f * theme.fontScale).sp,
            lineHeight = (13f * theme.fontScale).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WidgetLiveBitmapPreview(
    theme: ThemeConfig,
    schedule: ScheduleEntity?,
    slots: List<TimeSlotEntity>,
    courses: List<CourseEntity>
) {
    val density = LocalDensity.current.density
    val sampleSlots = remember(slots) {
        slots.ifEmpty { DefaultTimeSchemes.buildSjtu14Slots(0) }
    }
    val sampleCourses = remember(courses, theme.paletteId) {
        if (courses.isNotEmpty()) courses else {
            val p = ThemePresets.getPalette(theme.paletteId).colors
            listOf(
                CourseEntity(scheduleId = 0, courseName = "数学分析", room = "东上院102", dayOfWeek = 1, startNode = 1, stepNodes = 2, colorHex = p[0]),
                CourseEntity(scheduleId = 0, courseName = "程序设计", room = "下院215", dayOfWeek = 2, startNode = 3, stepNodes = 2, colorHex = p[1]),
                CourseEntity(scheduleId = 0, courseName = "线性代数", room = "上院105", dayOfWeek = 4, startNode = 1, stepNodes = 2, colorHex = p[2]),
                CourseEntity(scheduleId = 0, courseName = "深度学习", room = "陈瑞球112", dayOfWeek = 5, startNode = 5, stepNodes = 2, colorHex = p[3])
            )
        }
    }

    val renderedBitmap = remember(theme.widgetTheme, theme.cardCornerRadiusDp, sampleCourses, sampleSlots) {
        WeekWidgetRenderer.renderWeekScheduleBitmap(
            widthPx = (330 * density).toInt(),
            heightPx = (175 * density).toInt(),
            density = density,
            schedule = schedule,
            slots = sampleSlots,
            courses = sampleCourses,
            theme = theme
        ).asImageBitmap()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(175.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 棋盘格模拟手机桌面壁纸，直观呈现小组件底板 0%~100% 透明度效果
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = 14.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val even = (r + c) % 2 == 0
                        drawRect(
                            color = if (even) Color(0xFFCBD5E1) else Color(0xFFE2E8F0),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }

            Image(
                bitmap = renderedBitmap,
                contentDescription = "桌面小组件实时渲染预览",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainThemeControlsList(
    theme: ThemeConfig,
    recolorOnPreset: Boolean,
    onRecolorToggle: (Boolean) -> Unit,
    syncWidgetOnPreset: Boolean,
    onSyncWidgetToggle: (Boolean) -> Unit,
    onApplyPreset: (ThemePreset) -> Unit,
    onApplyPalette: (String) -> Unit,
    onUpdateTheme: ((ThemeConfig) -> ThemeConfig) -> Unit,
    onOpenColorPicker: (String, Long, (Long) -> Unit) -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. 预设美学主题
        item {
            SectionCard(title = "1. 精选美学主题一键套用") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("同时更新现有课程配色", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = recolorOnPreset, onCheckedChange = onRecolorToggle)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("同时套用到桌面小组件", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = syncWidgetOnPreset, onCheckedChange = onSyncWidgetToggle)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ThemePresets.presets) { preset ->
                        val selected = theme.presetId == preset.id
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .width(158.dp)
                                .clickable { onApplyPreset(preset) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            ColorUtils.buildGradientBrush(
                                                preset.config.backgroundColorHex,
                                                preset.config.backgroundEndColorHex,
                                                135
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            ColorUtils.hexToComposeColor(preset.config.accentColorHex, 0.5f),
                                            RoundedCornerShape(8.dp)
                                        )
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(preset.name, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                Text(
                                    preset.description,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. 课程调色板与单色控制
        item {
            SectionCard(title = "2. 课程卡片色板与字体颜色") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemePresets.palettes.forEach { pal ->
                        FilterChip(
                            selected = theme.paletteId == pal.id,
                            onClick = { onApplyPalette(pal.id) },
                            label = { Text(pal.name) }
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                ColorSwatchRow(
                    label = "顶栏与时间轴主文字色",
                    colorHex = theme.headerTextColorHex,
                    onClick = {
                        onOpenColorPicker("顶栏与时间轴主文字色", theme.headerTextColorHex) { c ->
                            onUpdateTheme { it.copy(headerTextColorHex = c) }
                        }
                    }
                )
                ColorSwatchRow(
                    label = "今日高亮强调色",
                    colorHex = theme.accentColorHex,
                    onClick = {
                        onOpenColorPicker("今日高亮强调色", theme.accentColorHex) { c ->
                            onUpdateTheme { it.copy(accentColorHex = c) }
                        }
                    }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("课程卡片文字根据背景明度自动反色", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = theme.courseTextColorAuto,
                        onCheckedChange = { auto -> onUpdateTheme { it.copy(courseTextColorAuto = auto) } }
                    )
                }
                if (!theme.courseTextColorAuto) {
                    ColorSwatchRow(
                        label = "自定义统一课程文字色",
                        colorHex = theme.customCourseTextColorHex,
                        onClick = {
                            onOpenColorPicker("自定义课程文字色", theme.customCourseTextColorHex) { c ->
                                onUpdateTheme { it.copy(customCourseTextColorHex = c) }
                            }
                        }
                    )
                }
            }
        }

        // 3. 背景颜色、渐变与自定义壁纸
        item {
            SectionCard(title = "3. 背景颜色、双色渐变与自定义壁纸") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackgroundMode.entries.forEach { mode ->
                        FilterChip(
                            selected = theme.backgroundMode == mode,
                            onClick = { onUpdateTheme { it.copy(backgroundMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
                if (theme.backgroundMode == BackgroundMode.IMAGE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onPickWallpaper, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Image, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("选择相册壁纸")
                        }
                        if (theme.backgroundImagePath != null) {
                            OutlinedButton(onClick = onClearWallpaper) {
                                Text("清除壁纸")
                            }
                        }
                    }
                    LabeledSlider(
                        label = "壁纸柔和遮罩透明度: ${(theme.wallpaperScrimAlpha * 100).toInt()}%",
                        value = theme.wallpaperScrimAlpha,
                        range = 0f..0.85f,
                        onChange = { v -> onUpdateTheme { it.copy(wallpaperScrimAlpha = v) } }
                    )
                } else {
                    ColorSwatchRow(
                        label = if (theme.backgroundMode == BackgroundMode.GRADIENT) "背景起始色" else "背景纯色",
                        colorHex = theme.backgroundColorHex,
                        onClick = {
                            onOpenColorPicker("选择背景主色", theme.backgroundColorHex) { c ->
                                onUpdateTheme { it.copy(backgroundColorHex = c) }
                            }
                        }
                    )
                    if (theme.backgroundMode == BackgroundMode.GRADIENT) {
                        ColorSwatchRow(
                            label = "背景渐变结束色",
                            colorHex = theme.backgroundEndColorHex,
                            onClick = {
                                onOpenColorPicker("选择渐变结束色", theme.backgroundEndColorHex) { c ->
                                    onUpdateTheme { it.copy(backgroundEndColorHex = c) }
                                }
                            }
                        )
                        LabeledSlider(
                            label = "渐变角度: ${theme.gradientAngleDeg}°",
                            value = theme.gradientAngleDeg.toFloat(),
                            range = 0f..180f,
                            onChange = { v -> onUpdateTheme { it.copy(gradientAngleDeg = v.toInt()) } }
                        )
                    }
                }
            }
        }

        // 4. 底纹纹理深度定制（10种矢量底纹 + 颜色 + 透明度 + 密度 + 粗细）
        item {
            SectionCard(title = "4. 课表底纹纹理定制 (10种样式)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PatternStyle.entries.forEach { style ->
                        FilterChip(
                            selected = theme.patternStyle == style,
                            onClick = { onUpdateTheme { it.copy(patternStyle = style) } },
                            label = { Text(style.label) }
                        )
                    }
                }
                if (theme.patternStyle != PatternStyle.NONE) {
                    ColorSwatchRow(
                        label = "底纹线条/图案颜色",
                        colorHex = theme.patternColorHex,
                        onClick = {
                            onOpenColorPicker("选择底纹颜色", theme.patternColorHex) { c ->
                                onUpdateTheme { it.copy(patternColorHex = c) }
                            }
                        }
                    )
                    LabeledSlider(
                        label = "底纹透明度: ${(theme.patternAlpha * 100).toInt()}%",
                        value = theme.patternAlpha,
                        range = 0.01f..0.55f,
                        onChange = { v -> onUpdateTheme { it.copy(patternAlpha = v) } }
                    )
                    LabeledSlider(
                        label = "底纹间距缩放: ${"%.2f".format(theme.patternScale)}x",
                        value = theme.patternScale,
                        range = 0.6f..2.0f,
                        onChange = { v -> onUpdateTheme { it.copy(patternScale = v) } }
                    )
                    LabeledSlider(
                        label = "底纹精细粗细: ${"%.1f".format(theme.patternStrokeDp)} dp",
                        value = theme.patternStrokeDp,
                        range = 0.6f..2.8f,
                        onChange = { v -> onUpdateTheme { it.copy(patternStrokeDp = v) } }
                    )
                }
            }
        }

        // 5. 透明度与卡片几何圆角/毛玻璃边框
        item {
            SectionCard(title = "5. 全维度透明度、圆角与玻璃描边") {
                LabeledSlider(
                    label = "本周课程卡片不透明度: ${(theme.cardAlpha * 100).toInt()}%",
                    value = theme.cardAlpha,
                    range = 0.12f..1.0f,
                    onChange = { v -> onUpdateTheme { it.copy(cardAlpha = v) } }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("显示非本周排课卡片", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = theme.showNonCurrentWeek,
                        onCheckedChange = { s -> onUpdateTheme { it.copy(showNonCurrentWeek = s) } }
                    )
                }
                if (theme.showNonCurrentWeek) {
                    LabeledSlider(
                        label = "非本周课程不透明度: ${(theme.nonCurrentWeekAlpha * 100).toInt()}%",
                        value = theme.nonCurrentWeekAlpha,
                        range = 0.06f..0.85f,
                        onChange = { v -> onUpdateTheme { it.copy(nonCurrentWeekAlpha = v) } }
                    )
                }
                LabeledSlider(
                    label = "网格辅助线透明度: ${(theme.gridLineAlpha * 100).toInt()}%",
                    value = theme.gridLineAlpha,
                    range = 0f..0.5f,
                    onChange = { v -> onUpdateTheme { it.copy(gridLineAlpha = v) } }
                )
                LabeledSlider(
                    label = "课程卡片圆角: ${theme.cardCornerRadiusDp.toInt()} dp",
                    value = theme.cardCornerRadiusDp,
                    range = 0f..20f,
                    onChange = { v -> onUpdateTheme { it.copy(cardCornerRadiusDp = v) } }
                )
                LabeledSlider(
                    label = "卡片间距: ${"%.1f".format(theme.cardGapDp)} dp",
                    value = theme.cardGapDp,
                    range = 0.5f..5.0f,
                    onChange = { v -> onUpdateTheme { it.copy(cardGapDp = v) } }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("毛玻璃高光描边边框", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = theme.cardBorderEnabled,
                        onCheckedChange = { b -> onUpdateTheme { it.copy(cardBorderEnabled = b) } }
                    )
                }
                if (theme.cardBorderEnabled) {
                    LabeledSlider(
                        label = "高光描边透明度: ${(theme.cardBorderAlpha * 100).toInt()}%",
                        value = theme.cardBorderAlpha,
                        range = 0.05f..0.85f,
                        onChange = { v -> onUpdateTheme { it.copy(cardBorderAlpha = v) } }
                    )
                }
            }
        }

        // 6. 纵轴时间模式与课表排版
        item {
            SectionCard(title = "6. 纵轴时间模式与排版比例") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeAxisMode.entries.forEach { mode ->
                        FilterChip(
                            selected = theme.timeAxisMode == mode,
                            onClick = { onUpdateTheme { it.copy(timeAxisMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
                LabeledSlider(
                    label = "纵向行高密度: ${theme.slotHeightDp.toInt()} dp",
                    value = theme.slotHeightDp,
                    range = 46f..90f,
                    onChange = { v -> onUpdateTheme { it.copy(slotHeightDp = v) } }
                )
                LabeledSlider(
                    label = "文字大小缩放: ${(theme.fontScale * 100).toInt()}%",
                    value = theme.fontScale,
                    range = 0.80f..1.25f,
                    onChange = { v -> onUpdateTheme { it.copy(fontScale = v) } }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("显示周六、周日列", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = theme.showWeekend,
                        onCheckedChange = { s -> onUpdateTheme { it.copy(showWeekend = s) } }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("以周一作为每周第一列", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = theme.mondayFirst,
                        onCheckedChange = { m -> onUpdateTheme { it.copy(mondayFirst = m) } }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetThemeControlsList(
    widgetTheme: WidgetThemeConfig,
    onUpdateWidgetTheme: ((WidgetThemeConfig) -> WidgetThemeConfig) -> Unit,
    onSyncFromMain: () -> Unit,
    onPinTodayWidget: () -> Unit,
    onPinWeekWidget: () -> Unit,
    onRefreshWidgets: () -> Unit,
    onOpenColorPicker: (String, Long, (Long) -> Unit) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. 一键添加桌面小组件与同步主界面风格
        item {
            SectionCard(title = "1. 添加到手机桌面 & 快捷同步") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPinTodayWidget, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("添加今日小组件", fontSize = 12.sp)
                    }
                    Button(onClick = onPinWeekWidget, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("添加周课表组件", fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSyncFromMain, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Sync, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("同步主界面配色底纹", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onRefreshWidgets) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("立即刷新", fontSize = 12.sp)
                    }
                }
            }
        }

        // 2. 小组件背景颜色、渐变与底板全维度透明度
        item {
            SectionCard(title = "2. 小组件底板颜色与透明度 (0%全透~100%)") {
                LabeledSlider(
                    label = "小组件底板不透明度: ${(widgetTheme.backgroundAlpha * 100).toInt()}% (0%即纯透明悬浮壁纸)",
                    value = widgetTheme.backgroundAlpha,
                    range = 0f..1.0f,
                    onChange = { v -> onUpdateWidgetTheme { it.copy(backgroundAlpha = v) } }
                )
                LabeledSlider(
                    label = "小组件课程色块不透明度: ${(widgetTheme.cardAlpha * 100).toInt()}%",
                    value = widgetTheme.cardAlpha,
                    range = 0.12f..1.0f,
                    onChange = { v -> onUpdateWidgetTheme { it.copy(cardAlpha = v) } }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("启用小组件双色渐变底板", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = widgetTheme.useGradient,
                        onCheckedChange = { g -> onUpdateWidgetTheme { it.copy(useGradient = g) } }
                    )
                }
                ColorSwatchRow(
                    label = if (widgetTheme.useGradient) "小组件底板起始色" else "小组件底板颜色",
                    colorHex = widgetTheme.backgroundColorHex,
                    onClick = {
                        onOpenColorPicker("小组件底板主色", widgetTheme.backgroundColorHex) { c ->
                            onUpdateWidgetTheme { it.copy(backgroundColorHex = c) }
                        }
                    }
                )
                if (widgetTheme.useGradient) {
                    ColorSwatchRow(
                        label = "小组件底板渐变结束色",
                        colorHex = widgetTheme.backgroundEndColorHex,
                        onClick = {
                            onOpenColorPicker("小组件渐变结束色", widgetTheme.backgroundEndColorHex) { c ->
                                onUpdateWidgetTheme { it.copy(backgroundEndColorHex = c) }
                            }
                        }
                    )
                }
            }
        }

        // 3. 小组件独立底纹纹理定制
        item {
            SectionCard(title = "3. 小组件专属底纹纹理 (10种样式)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PatternStyle.entries.forEach { style ->
                        FilterChip(
                            selected = widgetTheme.patternStyle == style,
                            onClick = { onUpdateWidgetTheme { it.copy(patternStyle = style) } },
                            label = { Text(style.label) }
                        )
                    }
                }
                if (widgetTheme.patternStyle != PatternStyle.NONE) {
                    ColorSwatchRow(
                        label = "小组件底纹颜色",
                        colorHex = widgetTheme.patternColorHex,
                        onClick = {
                            onOpenColorPicker("小组件底纹颜色", widgetTheme.patternColorHex) { c ->
                                onUpdateWidgetTheme { it.copy(patternColorHex = c) }
                            }
                        }
                    )
                    LabeledSlider(
                        label = "小组件底纹透明度: ${(widgetTheme.patternAlpha * 100).toInt()}%",
                        value = widgetTheme.patternAlpha,
                        range = 0.01f..0.55f,
                        onChange = { v -> onUpdateWidgetTheme { it.copy(patternAlpha = v) } }
                    )
                    LabeledSlider(
                        label = "小组件底纹缩放: ${"%.2f".format(widgetTheme.patternScale)}x",
                        value = widgetTheme.patternScale,
                        range = 0.6f..2.0f,
                        onChange = { v -> onUpdateWidgetTheme { it.copy(patternScale = v) } }
                    )
                }
            }
        }

        // 4. 小组件外框圆角、玻璃高光边框与文字颜色
        item {
            SectionCard(title = "4. 小组件圆角、玻璃边框与文字配色") {
                LabeledSlider(
                    label = "小组件外框圆角: ${widgetTheme.cornerRadiusDp.toInt()} dp",
                    value = widgetTheme.cornerRadiusDp,
                    range = 0f..32f,
                    onChange = { v -> onUpdateWidgetTheme { it.copy(cornerRadiusDp = v) } }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("启用小组件毛玻璃外框高光描边", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = widgetTheme.borderEnabled,
                        onCheckedChange = { b -> onUpdateWidgetTheme { it.copy(borderEnabled = b) } }
                    )
                }
                if (widgetTheme.borderEnabled) {
                    ColorSwatchRow(
                        label = "外框描边颜色",
                        colorHex = widgetTheme.borderColorHex,
                        onClick = {
                            onOpenColorPicker("小组件外框描边色", widgetTheme.borderColorHex) { c ->
                                onUpdateWidgetTheme { it.copy(borderColorHex = c) }
                            }
                        }
                    )
                    LabeledSlider(
                        label = "外框描边透明度: ${(widgetTheme.borderAlpha * 100).toInt()}%",
                        value = widgetTheme.borderAlpha,
                        range = 0.05f..0.90f,
                        onChange = { v -> onUpdateWidgetTheme { it.copy(borderAlpha = v) } }
                    )
                }

                ColorSwatchRow(
                    label = "小组件主标题文字色",
                    colorHex = widgetTheme.primaryTextColorHex,
                    onClick = {
                        onOpenColorPicker("小组件主标题文字色", widgetTheme.primaryTextColorHex) { c ->
                            onUpdateWidgetTheme { it.copy(primaryTextColorHex = c) }
                        }
                    }
                )
                ColorSwatchRow(
                    label = "小组件副文字与刻度色",
                    colorHex = widgetTheme.secondaryTextColorHex,
                    onClick = {
                        onOpenColorPicker("小组件副文字颜色", widgetTheme.secondaryTextColorHex) { c ->
                            onUpdateWidgetTheme { it.copy(secondaryTextColorHex = c) }
                        }
                    }
                )
                ColorSwatchRow(
                    label = "小组件强调高亮色",
                    colorHex = widgetTheme.accentColorHex,
                    onClick = {
                        onOpenColorPicker("小组件强调高亮色", widgetTheme.accentColorHex) { c ->
                            onUpdateWidgetTheme { it.copy(accentColorHex = c) }
                        }
                    }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("本周全局小组件显示周六、周日", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = widgetTheme.showWeekendInWeekWidget,
                        onCheckedChange = { s -> onUpdateWidgetTheme { it.copy(showWeekendInWeekWidget = s) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(text = title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    colorHex: Long,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = ColorUtils.formatHexRgb(colorHex),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(ColorUtils.hexToComposeColor(colorHex))
                    .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
            )
            TextButton(onClick = onClick) { Text("选色") }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range
        )
    }
}
