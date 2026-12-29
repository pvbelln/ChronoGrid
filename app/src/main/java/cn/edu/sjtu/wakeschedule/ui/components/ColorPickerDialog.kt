package cn.edu.sjtu.wakeschedule.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    title: String,
    initialColorHex: Long,
    onDismiss: () -> Unit,
    onColorSelected: (Long) -> Unit
) {
    val initArgb = ColorUtils.hexToAndroidArgb(initialColorHex, 1f)
    val initHsv = remember(initialColorHex) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initArgb, it) }
    }

    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }
    var hexInput by remember { mutableStateOf(ColorUtils.formatHexRgb(initialColorHex)) }

    val currentColorLong: Long = remember(hue, saturation, value) {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
        (argb.toLong() and 0xFFFFFFFFL) or 0xFF000000L
    }

    val quickSwatches = remember {
        (ThemePresets.palettes.first().colors + listOf(
            0xFFFCFBF9, 0xFFF1F5F9, 0xFFE2E8F0, 0xFF64748B,
            0xFF1E293B, 0xFF0F172A, 0xFFFFFFFF, 0xFF000000
        )).distinct()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ColorUtils.hexToComposeColor(currentColorLong))
                            .border(1.dp, Color.Gray.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { txt ->
                            hexInput = txt
                            ColorUtils.parseHexRgbOrNull(txt)?.let { parsed ->
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(ColorUtils.hexToAndroidArgb(parsed, 1f), hsv)
                                hue = hsv[0]
                                saturation = hsv[1]
                                value = hsv[2]
                            }
                        },
                        label = { Text("HEX 颜色码 (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("色相 (H): ${hue.toInt()}°", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = hue,
                    onValueChange = {
                        hue = it
                        val c = (android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)).toLong() and 0xFFFFFFFFL)
                        hexInput = ColorUtils.formatHexRgb(c)
                    },
                    valueRange = 0f..360f
                )

                Text("饱和度 (S): ${(saturation * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = saturation,
                    onValueChange = {
                        saturation = it
                        val c = (android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)).toLong() and 0xFFFFFFFFL)
                        hexInput = ColorUtils.formatHexRgb(c)
                    },
                    valueRange = 0f..1f
                )

                Text("明度 (V): ${(value * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = value,
                    onValueChange = {
                        value = it
                        val c = (android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)).toLong() and 0xFFFFFFFFL)
                        hexInput = ColorUtils.formatHexRgb(c)
                    },
                    valueRange = 0f..1f
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text("快捷色卡", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickSwatches.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ColorUtils.hexToComposeColor(swatch))
                                .border(
                                    width = if ((swatch and 0xFFFFFFL) == (currentColorLong and 0xFFFFFFL)) 2.5.dp else 1.dp,
                                    color = if ((swatch and 0xFFFFFFL) == (currentColorLong and 0xFFFFFFL)) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Gray.copy(alpha = 0.35f)
                                    },
                                    shape = CircleShape
                                )
                                .clickable {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(ColorUtils.hexToAndroidArgb(swatch, 1f), hsv)
                                    hue = hsv[0]
                                    saturation = hsv[1]
                                    value = hsv[2]
                                    hexInput = ColorUtils.formatHexRgb(swatch)
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val finalColor = Color(ColorUtils.hexToAndroidArgb(currentColorLong, 1f)).toArgb().toLong() and 0xFFFFFFFFL
                onColorSelected(finalColor)
            }) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
