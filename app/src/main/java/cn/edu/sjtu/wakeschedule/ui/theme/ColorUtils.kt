package cn.edu.sjtu.wakeschedule.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ColorUtils {

    fun hexToComposeColor(hex: Long, alphaMultiplier: Float = 1f): Color {
        val rawA = ((hex ushr 24) and 0xFFL).let { if (it == 0L) 0xFFL else it } / 255f
        val r = ((hex ushr 16) and 0xFFL) / 255f
        val g = ((hex ushr 8) and 0xFFL) / 255f
        val b = (hex and 0xFFL) / 255f
        return Color(
            red = r.coerceIn(0f, 1f),
            green = g.coerceIn(0f, 1f),
            blue = b.coerceIn(0f, 1f),
            alpha = (rawA * alphaMultiplier).coerceIn(0f, 1f)
        )
    }

    fun hexToAndroidArgb(hex: Long, alphaOverride: Float? = null): Int {
        val baseA = ((hex ushr 24) and 0xFFL).let { if (it == 0L) 0xFFL else it }.toInt()
        val finalA = if (alphaOverride != null) {
            (alphaOverride.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        } else {
            baseA
        }
        val rgb = (hex and 0x00FFFFFFL).toInt()
        return (finalA shl 24) or rgb
    }

    fun autoContrastTextColor(bgColorHex: Long): Color {
        val c = hexToComposeColor(bgColorHex, 1f)
        return if (c.luminance() > 0.56f) Color(0xFF1E293B) else Color(0xFFFFFFFF)
    }

    fun autoContrastAndroidColor(bgColorHex: Long): Int {
        val r = ((bgColorHex ushr 16) and 0xFFL) / 255.0
        val g = ((bgColorHex ushr 8) and 0xFFL) / 255.0
        val b = (bgColorHex and 0xFFL) / 255.0
        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return if (lum > 0.58) 0xFF1E293B.toInt() else 0xFFFFFFFF.toInt()
    }

    fun buildGradientBrush(
        startHex: Long,
        endHex: Long,
        angleDeg: Int,
        widthPx: Float = 1000f,
        heightPx: Float = 1000f,
        alpha: Float = 1f
    ): Brush {
        val c1 = hexToComposeColor(startHex, alpha)
        val c2 = hexToComposeColor(endHex, alpha)
        val rad = angleDeg * PI / 180.0
        val cx = widthPx / 2f
        val cy = heightPx / 2f
        val dx = (cos(rad) * cx).toFloat()
        val dy = (sin(rad) * cy).toFloat()
        return Brush.linearGradient(
            colors = listOf(c1, c2),
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy)
        )
    }

    fun formatHexRgb(hex: Long): String = "#%06X".format(hex and 0xFFFFFFL)

    fun parseHexRgbOrNull(text: String): Long? {
        val cleaned = text.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return when (cleaned.length) {
            6 -> ("FF$cleaned").toLongOrNull(16)
            8 -> cleaned.toLongOrNull(16)
            else -> null
        }
    }
}
