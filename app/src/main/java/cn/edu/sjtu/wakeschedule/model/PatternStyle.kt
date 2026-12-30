package cn.edu.sjtu.wakeschedule.model

import kotlinx.serialization.Serializable

@Serializable
enum class PatternStyle(val label: String, val subtitle: String) {
    NONE("无底纹", "纯净无纹理"),
    DOT_MATRIX("圆点手账", "经典极简点阵底纹"),
    GRID_PAPER("方格稿纸", "清爽学术方格纹理"),
    DIAGONAL_STRIPES("斜纹织物", "45° 细腻斜线织纹"),
    SINE_WAVE("柔和波纹", "律动水波曲线纹理"),
    DIAMOND_LATTICE("几何菱格", "对称菱形网格暗纹"),
    CROSS_SPARKLE("十字星芒", "手账风星点十字"),
    HEX_HONEYCOMB("蜂巢晶格", "科技感六边形纹理"),
    FROSTED_GRAIN("宣纸噪点", "温润磨砂纸质颗粒"),
    ACADEMIC_CREST("书院回纹", "古典学术几何暗纹")
}
