package cn.edu.sjtu.wakeschedule.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import cn.edu.sjtu.wakeschedule.model.PatternStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 双引擎底纹渲染器：
 * 1. drawComposePattern: 用于主课表界面与美化工作台的 Jetpack Compose 实时矢量绘制
 * 2. drawAndroidPattern / createWidgetSurfaceBitmap: 用于桌面小组件离屏高清 Bitmap 绘制（支持圆角、渐变、底纹与透明度）
 */
object PatternRenderer {

    // ===================== 1. Jetpack Compose 渲染引擎 =====================

    fun DrawScope.drawComposePattern(
        style: PatternStyle,
        colorHex: Long,
        alpha: Float,
        scale: Float = 1.0f,
        strokeDp: Float = 1.1f
    ) {
        if (style == PatternStyle.NONE || alpha <= 0.005f) return
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        val safeScale = scale.coerceIn(0.5f, 2.5f)
        val strokePx = (strokeDp * density).coerceAtLeast(1f)
        val baseColor = ColorUtils.hexToComposeColor(colorHex, alpha.coerceIn(0f, 1f))
        val accentColor = ColorUtils.hexToComposeColor(colorHex, (alpha * 1.45f).coerceIn(0f, 1f))

        when (style) {
            PatternStyle.NONE -> Unit

            PatternStyle.DOT_MATRIX -> {
                val step = 18f * density * safeScale
                val radius = (strokePx * 1.15f).coerceAtLeast(1.4f)
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        drawCircle(color = baseColor, radius = radius, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }

            PatternStyle.GRID_PAPER -> {
                val step = 22f * density * safeScale
                var idx = 0
                var x = 0f
                while (x <= w) {
                    val c = if (idx % 5 == 0) accentColor else baseColor
                    drawLine(c, Offset(x, 0f), Offset(x, h), strokeWidth = strokePx * 0.85f)
                    x += step
                    idx++
                }
                idx = 0
                var y = 0f
                while (y <= h) {
                    val c = if (idx % 5 == 0) accentColor else baseColor
                    drawLine(c, Offset(0f, y), Offset(w, y), strokeWidth = strokePx * 0.85f)
                    y += step
                    idx++
                }
            }

            PatternStyle.DIAGONAL_STRIPES -> {
                val step = 15f * density * safeScale
                val maxSpan = w + h
                var d = -h
                while (d <= maxSpan) {
                    drawLine(
                        color = baseColor,
                        start = Offset(d, 0f),
                        end = Offset(d + h, h),
                        strokeWidth = strokePx
                    )
                    d += step
                }
            }

            PatternStyle.SINE_WAVE -> {
                val rowStep = 24f * density * safeScale
                val waveLen = 48f * density * safeScale
                val amp = 4.5f * density * safeScale
                val dx = (4f * density).coerceAtLeast(3f)
                var baseY = rowStep / 2f
                while (baseY < h + amp) {
                    var x = 0f
                    var prev = Offset(0f, baseY + (sin(0.0) * amp).toFloat())
                    x += dx
                    while (x <= w + dx) {
                        val phase = (x / waveLen) * 2.0 * PI
                        val next = Offset(x, baseY + (sin(phase) * amp).toFloat())
                        drawLine(baseColor, prev, next, strokeWidth = strokePx)
                        prev = next
                        x += dx
                    }
                    baseY += rowStep
                }
            }

            PatternStyle.DIAMOND_LATTICE -> {
                val step = 26f * density * safeScale
                var d = -h
                while (d <= w + h) {
                    drawLine(baseColor, Offset(d, 0f), Offset(d + h, h), strokeWidth = strokePx * 0.85f)
                    drawLine(baseColor, Offset(d + h, 0f), Offset(d, h), strokeWidth = strokePx * 0.85f)
                    d += step
                }
            }

            PatternStyle.CROSS_SPARKLE -> {
                val step = 26f * density * safeScale
                val arm = 3.6f * density * safeScale
                var row = 0
                var y = step / 2f
                while (y < h) {
                    val xOffset = if (row % 2 == 0) step / 2f else step
                    var x = xOffset
                    while (x < w) {
                        drawLine(baseColor, Offset(x - arm, y), Offset(x + arm, y), strokeWidth = strokePx)
                        drawLine(baseColor, Offset(x, y - arm), Offset(x, y + arm), strokeWidth = strokePx)
                        if (x + step / 2f < w && y + step / 2f < h) {
                            drawCircle(baseColor, radius = strokePx * 0.8f, center = Offset(x + step / 2f, y))
                        }
                        x += step
                    }
                    y += step
                    row++
                }
            }

            PatternStyle.HEX_HONEYCOMB -> {
                val r = 15f * density * safeScale
                val hexW = sqrt(3f) * r
                val rowH = 1.5f * r
                var row = 0
                var cy = r
                while (cy < h + r) {
                    val offsetX = if (row % 2 == 0) 0f else hexW / 2f
                    var cx = offsetX
                    while (cx < w + hexW) {
                        drawHexagonCompose(cx, cy, r, baseColor, strokePx * 0.85f)
                        cx += hexW
                    }
                    cy += rowH
                    row++
                }
            }

            PatternStyle.FROSTED_GRAIN -> {
                val cell = 11f * density * safeScale
                val cols = (w / cell).toInt().coerceAtMost(220)
                val rows = (h / cell).toInt().coerceAtMost(320)
                var seed = 0x517CC1B7L
                for (ry in 0..rows) {
                    for (cx in 0..cols) {
                        seed = (seed * 6364136223846793005L + 1442695040888963407L)
                        val jx = (((seed ushr 16) and 0xFFL) / 255f) * cell
                        val jy = (((seed ushr 24) and 0xFFL) / 255f) * cell
                        val px = cx * cell + jx
                        val py = ry * cell + jy
                        if (px < w && py < h) {
                            val rad = if ((seed and 3L) == 0L) strokePx * 1.1f else strokePx * 0.7f
                            drawCircle(baseColor, radius = rad, center = Offset(px, py))
                        }
                    }
                }
            }

            PatternStyle.ACADEMIC_CREST -> {
                val step = 34f * density * safeScale
                val outer = 12f * density * safeScale
                val inner = 6f * density * safeScale
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        drawRect(
                            color = baseColor,
                            topLeft = Offset(x - outer / 2f, y - outer / 2f),
                            size = Size(outer, outer),
                            style = Stroke(width = strokePx * 0.85f)
                        )
                        drawRect(
                            color = accentColor,
                            topLeft = Offset(x - inner / 2f, y - inner / 2f),
                            size = Size(inner, inner),
                            style = Stroke(width = strokePx * 0.75f)
                        )
                        x += step
                    }
                    y += step
                }
            }
        }
    }

    private fun DrawScope.drawHexagonCompose(cx: Float, cy: Float, r: Float, color: Color, strokeWidth: Float) {
        var prevX = cx + r * cos(PI / 6.0).toFloat()
        var prevY = cy + r * sin(PI / 6.0).toFloat()
        for (i in 1..6) {
            val angle = PI / 6.0 + i * (PI / 3.0)
            val nx = cx + r * cos(angle).toFloat()
            val ny = cy + r * sin(angle).toFloat()
            drawLine(color, Offset(prevX, prevY), Offset(nx, ny), strokeWidth = strokeWidth)
            prevX = nx
            prevY = ny
        }
    }

    // ===================== 2. Android Graphics Canvas 离屏渲染引擎（供桌面小组件使用） =====================

    /**
     * 生成带圆角、可选双色渐变、全维度透明度、10种底纹与毛玻璃高光描边的桌面小组件底板 Bitmap
     */
    fun createWidgetSurfaceBitmap(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        useGradient: Boolean,
        bgStartHex: Long,
        bgEndHex: Long,
        gradientAngleDeg: Int,
        bgAlpha: Float,
        patternStyle: PatternStyle,
        patternColorHex: Long,
        patternAlpha: Float,
        patternScale: Float,
        patternStrokeDp: Float,
        cornerRadiusDp: Float,
        borderEnabled: Boolean,
        borderColorHex: Long,
        borderAlpha: Float
    ): Bitmap {
        // 安全像素上限保护，避免超过系统 RemoteViews 内存配额
        val maxPixels = 580_000.0
        val rawW = widthPx.coerceAtLeast(64)
        val rawH = heightPx.coerceAtLeast(64)
        val ratio = if (rawW.toDouble() * rawH.toDouble() > maxPixels) {
            sqrt(maxPixels / (rawW.toDouble() * rawH.toDouble())).toFloat()
        } else 1f
        val safeW = (rawW * ratio).toInt().coerceAtLeast(64)
        val safeH = (rawH * ratio).toInt().coerceAtLeast(64)
        val effDensity = (density * ratio).coerceAtLeast(1f)

        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat())
        val radiusPx = (cornerRadiusDp * effDensity).coerceAtLeast(0f)

        val clipPath = Path().apply {
            addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // 1. 绘制背景色 / 渐变层（支持 0%~100% 透明度）
        if (bgAlpha > 0.004f) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                val c1 = ColorUtils.hexToAndroidArgb(bgStartHex, bgAlpha)
                if (useGradient) {
                    val c2 = ColorUtils.hexToAndroidArgb(bgEndHex, bgAlpha)
                    val rad = gradientAngleDeg * PI / 180.0
                    val cx = safeW / 2f
                    val cy = safeH / 2f
                    val halfDiag = hypot(cx.toDouble(), cy.toDouble()).toFloat()
                    val dx = (cos(rad) * halfDiag * 0.7f).toFloat()
                    val dy = (sin(rad) * halfDiag * 0.7f).toFloat()
                    shader = LinearGradient(
                        cx - dx, cy - dy, cx + dx, cy + dy,
                        c1, c2, Shader.TileMode.CLAMP
                    )
                } else {
                    color = c1
                }
            }
            canvas.drawRect(rect, bgPaint)
        }

        // 2. 绘制底纹图层
        drawAndroidPattern(
            canvas = canvas,
            width = safeW,
            height = safeH,
            density = effDensity,
            style = patternStyle,
            colorHex = patternColorHex,
            alpha = patternAlpha,
            scale = patternScale,
            strokeDp = patternStrokeDp
        )

        canvas.restore()

        // 3. 绘制毛玻璃高光圆角边框
        if (borderEnabled && borderAlpha > 0.01f) {
            val strokeW = (1.2f * effDensity).coerceAtLeast(1f)
            val inset = strokeW / 2f
            val borderRect = RectF(inset, inset, safeW - inset, safeH - inset)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = ColorUtils.hexToAndroidArgb(borderColorHex, borderAlpha)
            }
            canvas.drawRoundRect(borderRect, (radiusPx - inset).coerceAtLeast(0f), (radiusPx - inset).coerceAtLeast(0f), borderPaint)
        }

        return bitmap
    }

    fun drawAndroidPattern(
        canvas: Canvas,
        width: Int,
        height: Int,
        density: Float,
        style: PatternStyle,
        colorHex: Long,
        alpha: Float,
        scale: Float = 1.0f,
        strokeDp: Float = 1.1f
    ) {
        if (style == PatternStyle.NONE || alpha <= 0.005f) return
        val w = width.toFloat()
        val h = height.toFloat()
        val safeScale = scale.coerceIn(0.5f, 2.5f)
        val strokePx = (strokeDp * density).coerceAtLeast(1f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.hexToAndroidArgb(colorHex, alpha.coerceIn(0f, 1f))
            strokeWidth = strokePx
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.hexToAndroidArgb(colorHex, (alpha * 1.45f).coerceIn(0f, 1f))
            strokeWidth = strokePx
        }

        when (style) {
            PatternStyle.NONE -> Unit

            PatternStyle.DOT_MATRIX -> {
                paint.style = Paint.Style.FILL
                val step = 18f * density * safeScale
                val r = (strokePx * 1.15f).coerceAtLeast(1.3f)
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        canvas.drawCircle(x, y, r, paint)
                        x += step
                    }
                    y += step
                }
            }

            PatternStyle.GRID_PAPER -> {
                paint.style = Paint.Style.STROKE
                accentPaint.style = Paint.Style.STROKE
                val step = 22f * density * safeScale
                var idx = 0
                var x = 0f
                while (x <= w) {
                    canvas.drawLine(x, 0f, x, h, if (idx % 5 == 0) accentPaint else paint)
                    x += step
                    idx++
                }
                idx = 0
                var y = 0f
                while (y <= h) {
                    canvas.drawLine(0f, y, w, y, if (idx % 5 == 0) accentPaint else paint)
                    y += step
                    idx++
                }
            }

            PatternStyle.DIAGONAL_STRIPES -> {
                paint.style = Paint.Style.STROKE
                val step = 15f * density * safeScale
                var d = -h
                while (d <= w + h) {
                    canvas.drawLine(d, 0f, d + h, h, paint)
                    d += step
                }
            }

            PatternStyle.SINE_WAVE -> {
                paint.style = Paint.Style.STROKE
                val rowStep = 24f * density * safeScale
                val waveLen = 48f * density * safeScale
                val amp = 4.5f * density * safeScale
                val dx = (4f * density).coerceAtLeast(3f)
                var baseY = rowStep / 2f
                while (baseY < h + amp) {
                    val path = Path()
                    path.moveTo(0f, baseY)
                    var x = dx
                    while (x <= w + dx) {
                        val phase = (x / waveLen) * 2.0 * PI
                        path.lineTo(x, baseY + (sin(phase) * amp).toFloat())
                        x += dx
                    }
                    canvas.drawPath(path, paint)
                    baseY += rowStep
                }
            }

            PatternStyle.DIAMOND_LATTICE -> {
                paint.style = Paint.Style.STROKE
                val step = 26f * density * safeScale
                var d = -h
                while (d <= w + h) {
                    canvas.drawLine(d, 0f, d + h, h, paint)
                    canvas.drawLine(d + h, 0f, d, h, paint)
                    d += step
                }
            }

            PatternStyle.CROSS_SPARKLE -> {
                paint.style = Paint.Style.STROKE
                val step = 26f * density * safeScale
                val arm = 3.6f * density * safeScale
                var row = 0
                var y = step / 2f
                while (y < h) {
                    var x = if (row % 2 == 0) step / 2f else step
                    while (x < w) {
                        canvas.drawLine(x - arm, y, x + arm, y, paint)
                        canvas.drawLine(x, y - arm, x, y + arm, paint)
                        x += step
                    }
                    y += step
                    row++
                }
            }

            PatternStyle.HEX_HONEYCOMB -> {
                paint.style = Paint.Style.STROKE
                val r = 15f * density * safeScale
                val hexW = sqrt(3f) * r
                val rowH = 1.5f * r
                var row = 0
                var cy = r
                while (cy < h + r) {
                    var cx = if (row % 2 == 0) 0f else hexW / 2f
                    while (cx < w + hexW) {
                        val path = Path()
                        for (i in 0..6) {
                            val angle = PI / 6.0 + i * (PI / 3.0)
                            val px = cx + r * cos(angle).toFloat()
                            val py = cy + r * sin(angle).toFloat()
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        canvas.drawPath(path, paint)
                        cx += hexW
                    }
                    cy += rowH
                    row++
                }
            }

            PatternStyle.FROSTED_GRAIN -> {
                paint.style = Paint.Style.FILL
                val cell = 11f * density * safeScale
                val cols = (w / cell).toInt().coerceAtMost(200)
                val rows = (h / cell).toInt().coerceAtMost(280)
                var seed = 0x517CC1B7L
                for (ry in 0..rows) {
                    for (cx in 0..cols) {
                        seed = (seed * 6364136223846793005L + 1442695040888963407L)
                        val jx = (((seed ushr 16) and 0xFFL) / 255f) * cell
                        val jy = (((seed ushr 24) and 0xFFL) / 255f) * cell
                        val px = cx * cell + jx
                        val py = ry * cell + jy
                        if (px < w && py < h) {
                            val rad = if ((seed and 3L) == 0L) strokePx * 1.1f else strokePx * 0.7f
                            canvas.drawCircle(px, py, rad, paint)
                        }
                    }
                }
            }

            PatternStyle.ACADEMIC_CREST -> {
                paint.style = Paint.Style.STROKE
                accentPaint.style = Paint.Style.STROKE
                val step = 34f * density * safeScale
                val outer = 12f * density * safeScale
                val inner = 6f * density * safeScale
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        canvas.drawRect(x - outer / 2f, y - outer / 2f, x + outer / 2f, y + outer / 2f, paint)
                        canvas.drawRect(x - inner / 2f, y - inner / 2f, x + inner / 2f, y + inner / 2f, accentPaint)
                        x += step
                    }
                    y += step
                }
            }
        }
    }
}
