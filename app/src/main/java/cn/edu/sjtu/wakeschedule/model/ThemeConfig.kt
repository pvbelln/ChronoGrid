package cn.edu.sjtu.wakeschedule.model

import kotlinx.serialization.Serializable

@Serializable
data class WidgetThemeConfig(
    val useGradient: Boolean = true,
    val backgroundColorHex: Long = 0xFFFFFFFF,
    val backgroundEndColorHex: Long = 0xFFF5F7FA,
    val gradientAngleDeg: Int = 135,
    val backgroundAlpha: Float = 0.88f,
    val patternStyle: PatternStyle = PatternStyle.DOT_MATRIX,
    val patternColorHex: Long = 0xFF981E32,
    val patternAlpha: Float = 0.10f,
    val patternScale: Float = 1.0f,
    val patternStrokeDp: Float = 1.1f,
    val cardAlpha: Float = 0.90f,
    val cornerRadiusDp: Float = 20f,
    val borderEnabled: Boolean = true,
    val borderColorHex: Long = 0xFFFFFFFF,
    val borderAlpha: Float = 0.45f,
    val primaryTextColorHex: Long = 0xFF1E293B,
    val secondaryTextColorHex: Long = 0xFF64748B,
    val accentColorHex: Long = 0xFFC8161D,
    val showWeekendInWeekWidget: Boolean = true
)

@Serializable
data class ReminderConfig(
    val enabled: Boolean = false,
    val minutesBefore: Int = 15
)

@Serializable
data class ThemeConfig(
    val configVersion: Int = 2,
    val presetId: String = "sjtu_crimson",
    val backgroundMode: BackgroundMode = BackgroundMode.GRADIENT,
    val backgroundColorHex: Long = 0xFFFCFBF9,
    val backgroundEndColorHex: Long = 0xFFF3EFF2,
    val gradientAngleDeg: Int = 135,
    val backgroundImagePath: String? = null,
    val wallpaperScrimColorHex: Long = 0xFF000000,
    val wallpaperScrimAlpha: Float = 0.20f,
    val patternStyle: PatternStyle = PatternStyle.DOT_MATRIX,
    val patternColorHex: Long = 0xFFC8161D,
    val patternAlpha: Float = 0.10f,
    val patternScale: Float = 1.0f,
    val patternStrokeDp: Float = 1.2f,
    val headerTextColorHex: Long = 0xFF1E293B,
    val subTextColorHex: Long = 0xFF64748B,
    val accentColorHex: Long = 0xFFC8161D,
    val gridLineColorHex: Long = 0xFF94A3B8,
    val gridLineAlpha: Float = 0.16f,
    val cardAlpha: Float = 0.90f,
    val nonCurrentWeekAlpha: Float = 0.35f,
    val showNonCurrentWeek: Boolean = true,
    val cardCornerRadiusDp: Float = 10f,
    val cardGapDp: Float = 2.0f,
    val cardBorderEnabled: Boolean = true,
    val cardBorderAlpha: Float = 0.35f,
    val courseTextColorAuto: Boolean = true,
    val customCourseTextColorHex: Long = 0xFFFFFFFF,
    val fontScale: Float = 1.0f,
    val slotHeightDp: Float = 62f,
    val timeAxisMode: TimeAxisMode = TimeAxisMode.WAKEUP_CLASSIC,
    val showWeekend: Boolean = true,
    val mondayFirst: Boolean = true,
    val paletteId: String = "sjtu_academic",
    val widgetTheme: WidgetThemeConfig = WidgetThemeConfig(),
    val reminderConfig: ReminderConfig = ReminderConfig()
)
