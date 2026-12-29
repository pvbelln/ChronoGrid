package cn.edu.sjtu.wakeschedule.model

data class CoursePalette(
    val id: String,
    val name: String,
    val colors: List<Long>
)

data class ThemePreset(
    val id: String,
    val name: String,
    val description: String,
    val config: ThemeConfig
)

object ThemePresets {

    val palettes: List<CoursePalette> = listOf(
        CoursePalette(
            id = "sjtu_academic",
            name = "交大紫气色板",
            colors = listOf(
                0xFFC8161D, // 交大红
                0xFF2B5B84, // 思源蓝
                0xFF2E7D6B, // 东川青
                0xFF7B4B94, // 紫气紫
                0xFFD97724, // 银杏琥珀
                0xFF3B82A6, // 晴空蓝
                0xFFB84A62, // 海棠粉
                0xFF4C7A34, // 梧桐绿
                0xFF5C6BC0, // 靛青蓝
                0xFFC2593F, // 红砖褐
                0xFF00838F, // 湖水青
                0xFF8D6E63  // 书院棕
            )
        ),
        CoursePalette(
            id = "morandi",
            name = "莫兰迪雾感",
            colors = listOf(
                0xFF7A9D96, 0xFF9E7B82, 0xFF8493A8, 0xFFB59878,
                0xFF8E9B6E, 0xFF9C89A6, 0xFF7796A8, 0xFFC28E7E,
                0xFF7D8A99, 0xFFA39382, 0xFF6F8F88, 0xFFA88292
            )
        ),
        CoursePalette(
            id = "macaron",
            name = "马卡龙甜心",
            colors = listOf(
                0xFFFF8FA3, 0xFF72C3DC, 0xFF88D49E, 0xFFB39CD0,
                0xFFFFB86F, 0xFF64C4AA, 0xFFF497DA, 0xFF7BA7FF,
                0xFFFF9E7D, 0xFF95D5B2, 0xFFA594F9, 0xFFF6BD60
            )
        ),
        CoursePalette(
            id = "cyber_neon",
            name = "赛博霓虹夜",
            colors = listOf(
                0xFF00C2FF, 0xFFFF3D81, 0xFF7C4DFF, 0xFF00E676,
                0xFFFF9100, 0xFF18FFFF, 0xFFF50057, 0xFF651FFF,
                0xFF00BFA5, 0xFFFFC400, 0xFF2979FF, 0xFFD500F9
            )
        ),
        CoursePalette(
            id = "ink_jade",
            name = "水墨江南青",
            colors = listOf(
                0xFF3E6B6C, 0xFF5B7065, 0xFF7A5C58, 0xFF4A647D,
                0xFF8C7355, 0xFF5C6E82, 0xFF6B7F6E, 0xFF8A5A64,
                0xFF475F5E, 0xFF7D6E5D, 0xFF526D82, 0xFF6C5B7B
            )
        ),
        CoursePalette(
            id = "sunset_amber",
            name = "暖阳手账风",
            colors = listOf(
                0xFFE07A5F, 0xFF3D405B, 0xFF81B29A, 0xFFD49A55,
                0xFFC95B63, 0xFF5B8E7D, 0xFF9C6644, 0xFF6D597A,
                0xFFE56B6F, 0xFF457B9D, 0xFFB5838D, 0xFF7F9172
            )
        )
    )

    fun getPalette(id: String): CoursePalette =
        palettes.firstOrNull { it.id == id } ?: palettes.first()

    val presets: List<ThemePreset> = listOf(
        ThemePreset(
            id = "sjtu_crimson",
            name = "交大紫气·清雅白",
            description = "思源红点缀清雅暖白渐变，搭配手账圆点暗纹",
            config = ThemeConfig(
                presetId = "sjtu_crimson",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFFCFBF9,
                backgroundEndColorHex = 0xFFF4ECEF,
                gradientAngleDeg = 135,
                patternStyle = PatternStyle.DOT_MATRIX,
                patternColorHex = 0xFFC8161D,
                patternAlpha = 0.11f,
                headerTextColorHex = 0xFF1E293B,
                subTextColorHex = 0xFF64748B,
                accentColorHex = 0xFFC8161D,
                cardAlpha = 0.90f,
                cardCornerRadiusDp = 10f,
                paletteId = "sjtu_academic",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFFFFFFFF,
                    backgroundEndColorHex = 0xFFF6EEF0,
                    backgroundAlpha = 0.88f,
                    patternStyle = PatternStyle.DOT_MATRIX,
                    patternColorHex = 0xFFC8161D,
                    patternAlpha = 0.11f,
                    cardAlpha = 0.90f,
                    primaryTextColorHex = 0xFF1E293B,
                    secondaryTextColorHex = 0xFF64748B,
                    accentColorHex = 0xFFC8161D
                )
            )
        ),
        ThemePreset(
            id = "morandi_forest",
            name = "莫兰迪·迷雾森林",
            description = "低饱和鼠尾草绿配学术方格稿纸底纹",
            config = ThemeConfig(
                presetId = "morandi_forest",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFF3F6F4,
                backgroundEndColorHex = 0xFFE6ECE8,
                gradientAngleDeg = 90,
                patternStyle = PatternStyle.GRID_PAPER,
                patternColorHex = 0xFF4A6B5D,
                patternAlpha = 0.10f,
                headerTextColorHex = 0xFF26352E,
                subTextColorHex = 0xFF5D7067,
                accentColorHex = 0xFF4A7C6F,
                cardAlpha = 0.88f,
                cardCornerRadiusDp = 11f,
                paletteId = "morandi",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFFF4F7F5,
                    backgroundEndColorHex = 0xFFE4ECE7,
                    backgroundAlpha = 0.86f,
                    patternStyle = PatternStyle.GRID_PAPER,
                    patternColorHex = 0xFF4A6B5D,
                    patternAlpha = 0.12f,
                    cardAlpha = 0.88f,
                    primaryTextColorHex = 0xFF26352E,
                    secondaryTextColorHex = 0xFF5D7067,
                    accentColorHex = 0xFF4A7C6F
                )
            )
        ),
        ThemePreset(
            id = "macaron_sakura",
            name = "马卡龙·樱花奶昔",
            description = "柔和粉蓝梦幻渐变，十字星芒浪漫手账底纹",
            config = ThemeConfig(
                presetId = "macaron_sakura",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFFFF5F8,
                backgroundEndColorHex = 0xFFF0F6FF,
                gradientAngleDeg = 135,
                patternStyle = PatternStyle.CROSS_SPARKLE,
                patternColorHex = 0xFFFF7AA2,
                patternAlpha = 0.16f,
                headerTextColorHex = 0xFF3A2E39,
                subTextColorHex = 0xFF7A6B78,
                accentColorHex = 0xFFFF6B9A,
                cardAlpha = 0.86f,
                cardCornerRadiusDp = 14f,
                paletteId = "macaron",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFFFFF6F9,
                    backgroundEndColorHex = 0xFFEEF5FF,
                    backgroundAlpha = 0.85f,
                    patternStyle = PatternStyle.CROSS_SPARKLE,
                    patternColorHex = 0xFFFF7AA2,
                    patternAlpha = 0.16f,
                    cardAlpha = 0.88f,
                    cornerRadiusDp = 24f,
                    primaryTextColorHex = 0xFF3A2E39,
                    secondaryTextColorHex = 0xFF7A6B78,
                    accentColorHex = 0xFFFF6B9A
                )
            )
        ),
        ThemePreset(
            id = "cyber_dark",
            name = "赛博暗夜·霓虹玻璃",
            description = "深邃暗夜蓝底板，半透明磨砂玻璃卡片与蜂巢晶格纹理",
            config = ThemeConfig(
                presetId = "cyber_dark",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFF0B1120,
                backgroundEndColorHex = 0xFF172038,
                gradientAngleDeg = 135,
                patternStyle = PatternStyle.HEX_HONEYCOMB,
                patternColorHex = 0xFF38BDF8,
                patternAlpha = 0.12f,
                headerTextColorHex = 0xFFF1F5F9,
                subTextColorHex = 0xFF94A3B8,
                accentColorHex = 0xFF38BDF8,
                gridLineColorHex = 0xFF334155,
                gridLineAlpha = 0.30f,
                cardAlpha = 0.72f,
                nonCurrentWeekAlpha = 0.25f,
                cardCornerRadiusDp = 12f,
                cardBorderEnabled = true,
                cardBorderAlpha = 0.55f,
                paletteId = "cyber_neon",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFF0F172A,
                    backgroundEndColorHex = 0xFF1E293B,
                    backgroundAlpha = 0.82f,
                    patternStyle = PatternStyle.HEX_HONEYCOMB,
                    patternColorHex = 0xFF38BDF8,
                    patternAlpha = 0.14f,
                    cardAlpha = 0.75f,
                    borderEnabled = true,
                    borderColorHex = 0xFF38BDF8,
                    borderAlpha = 0.35f,
                    primaryTextColorHex = 0xFFF8FAFC,
                    secondaryTextColorHex = 0xFF94A3B8,
                    accentColorHex = 0xFF38BDF8
                )
            )
        ),
        ThemePreset(
            id = "ink_rice_paper",
            name = "水墨宣纸·江南青",
            description = "古风温润宣纸底色，磨砂纸纹与书院青黛色卡",
            config = ThemeConfig(
                presetId = "ink_rice_paper",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFF8F5EC,
                backgroundEndColorHex = 0xFFEDE8DA,
                gradientAngleDeg = 90,
                patternStyle = PatternStyle.ACADEMIC_CREST,
                patternColorHex = 0xFF5C5346,
                patternAlpha = 0.09f,
                headerTextColorHex = 0xFF2C2A25,
                subTextColorHex = 0xFF6E685C,
                accentColorHex = 0xFF3E6B6C,
                cardAlpha = 0.90f,
                cardCornerRadiusDp = 6f,
                paletteId = "ink_jade",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFFF8F5EC,
                    backgroundEndColorHex = 0xFFEDE8DA,
                    backgroundAlpha = 0.92f,
                    patternStyle = PatternStyle.ACADEMIC_CREST,
                    patternColorHex = 0xFF5C5346,
                    patternAlpha = 0.10f,
                    cardAlpha = 0.90f,
                    cornerRadiusDp = 16f,
                    primaryTextColorHex = 0xFF2C2A25,
                    secondaryTextColorHex = 0xFF6E685C,
                    accentColorHex = 0xFF3E6B6C
                )
            )
        ),
        ThemePreset(
            id = "ocean_breeze",
            name = "海盐薄荷·晴空波纹",
            description = "清新海盐蓝绿渐变，搭配柔和正弦水波底纹",
            config = ThemeConfig(
                presetId = "ocean_breeze",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFF0FAFC,
                backgroundEndColorHex = 0xFFE3F4F1,
                gradientAngleDeg = 135,
                patternStyle = PatternStyle.SINE_WAVE,
                patternColorHex = 0xFF0284C7,
                patternAlpha = 0.11f,
                headerTextColorHex = 0xFF0F293A,
                subTextColorHex = 0xFF527385,
                accentColorHex = 0xFF0284C7,
                cardAlpha = 0.86f,
                cardCornerRadiusDp = 12f,
                paletteId = "sjtu_academic",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFFF0FAFC,
                    backgroundEndColorHex = 0xFFE2F3F0,
                    backgroundAlpha = 0.84f,
                    patternStyle = PatternStyle.SINE_WAVE,
                    patternColorHex = 0xFF0284C7,
                    patternAlpha = 0.13f,
                    cardAlpha = 0.86f,
                    primaryTextColorHex = 0xFF0F293A,
                    secondaryTextColorHex = 0xFF527385,
                    accentColorHex = 0xFF0284C7
                )
            )
        ),
        ThemePreset(
            id = "sunset_journal",
            name = "日落琥珀·暖阳手账",
            description = "暖杏日落色调配 45° 斜纹织物肌理",
            config = ThemeConfig(
                presetId = "sunset_journal",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFFFFAF5,
                backgroundEndColorHex = 0xFFFAECE1,
                gradientAngleDeg = 135,
                patternStyle = PatternStyle.DIAGONAL_STRIPES,
                patternColorHex = 0xFFD97724,
                patternAlpha = 0.10f,
                headerTextColorHex = 0xFF3B2618,
                subTextColorHex = 0xFF7C614E,
                accentColorHex = 0xFFD96B27,
                cardAlpha = 0.89f,
                cardCornerRadiusDp = 11f,
                paletteId = "sunset_amber",
                widgetTheme = WidgetThemeConfig(
                    useGradient = true,
                    backgroundColorHex = 0xFFFFFAF5,
                    backgroundEndColorHex = 0xFFFAECE1,
                    backgroundAlpha = 0.88f,
                    patternStyle = PatternStyle.DIAGONAL_STRIPES,
                    patternColorHex = 0xFFD97724,
                    patternAlpha = 0.11f,
                    cardAlpha = 0.89f,
                    primaryTextColorHex = 0xFF3B2618,
                    secondaryTextColorHex = 0xFF7C614E,
                    accentColorHex = 0xFFD96B27
                )
            )
        ),
        ThemePreset(
            id = "pure_glass",
            name = "极简纯透·壁纸融合",
            description = "高通透半透明卡片，小组件支持近乎全透明悬浮桌面",
            config = ThemeConfig(
                presetId = "pure_glass",
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundColorHex = 0xFFF8FAFC,
                backgroundEndColorHex = 0xFFEFF6FF,
                gradientAngleDeg = 180,
                patternStyle = PatternStyle.FROSTED_GRAIN,
                patternColorHex = 0xFF64748B,
                patternAlpha = 0.08f,
                headerTextColorHex = 0xFF1E293B,
                subTextColorHex = 0xFF64748B,
                accentColorHex = 0xFF2563EB,
                cardAlpha = 0.68f,
                cardCornerRadiusDp = 14f,
                cardBorderEnabled = true,
                cardBorderAlpha = 0.55f,
                paletteId = "morandi",
                widgetTheme = WidgetThemeConfig(
                    useGradient = false,
                    backgroundColorHex = 0xFFFFFFFF,
                    backgroundEndColorHex = 0xFFFFFFFF,
                    backgroundAlpha = 0.28f,
                    patternStyle = PatternStyle.NONE,
                    patternAlpha = 0.0f,
                    cardAlpha = 0.72f,
                    cornerRadiusDp = 24f,
                    borderEnabled = true,
                    borderColorHex = 0xFFFFFFFF,
                    borderAlpha = 0.55f,
                    primaryTextColorHex = 0xFF0F172A,
                    secondaryTextColorHex = 0xFF334155,
                    accentColorHex = 0xFF2563EB
                )
            )
        )
    )
}
