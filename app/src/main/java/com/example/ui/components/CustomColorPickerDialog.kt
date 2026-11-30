package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AccentColorUtils
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Full-featured sRGB custom color picker dialog with interactive color wheel,
 * Hue / Saturation / Luminosity sliders, validated HEX input, and live contrast preview.
 */
@Composable
fun CustomColorPickerDialog(
    initialArgb: Int,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val initialHsv = remember(initialArgb) { AccentColorUtils.argbToHsv(initialArgb) }
    var hue by remember(initialArgb) { mutableFloatStateOf(initialHsv.first) }
    var saturation by remember(initialArgb) { mutableFloatStateOf(initialHsv.second) }
    var value by remember(initialArgb) { mutableFloatStateOf(initialHsv.third) }
    var hexText by remember(initialArgb) { mutableStateOf(AccentColorUtils.formatHexColor(initialArgb)) }
    var isHexInvalid by remember(initialArgb) { mutableStateOf(false) }

    val selectedArgb = AccentColorUtils.hsvToArgb(hue, saturation, value)
    val selectedColor = Color(selectedArgb)
    val onSelectedColor = Color(AccentColorUtils.bestOnAccentContentArgb(selectedArgb))

    fun syncHexFromHsv(h: Float, s: Float, v: Float) {
        hexText = AccentColorUtils.formatHexColor(AccentColorUtils.hsvToArgb(h, s, v))
        isHexInvalid = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val isWide = maxWidth >= 600.dp
            val dialogShape = RoundedCornerShape(24.dp)

            Column(
                modifier = Modifier
                    .widthIn(max = if (isWide) 640.dp else 440.dp)
                    .fillMaxWidth()
                    .clip(dialogShape)
                    .background(AureonColors.SecondarySurface)
                    .border(1.dp, AureonColors.SubtleBorder, dialogShape)
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("custom_color_picker_dialog"),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_custom_color),
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ColorWheelPicker(
                            hue = hue,
                            saturation = saturation,
                            value = value,
                            onHueSaturationChange = { newH, newS ->
                                hue = newH
                                saturation = newS
                                syncHexFromHsv(newH, newS, value)
                            },
                            modifier = Modifier.size(196.dp),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ColorHsvSliders(
                                hue = hue,
                                saturation = saturation,
                                value = value,
                                onHueChange = { newH ->
                                    hue = newH
                                    syncHexFromHsv(newH, saturation, value)
                                },
                                onSaturationChange = { newS ->
                                    saturation = newS
                                    syncHexFromHsv(hue, newS, value)
                                },
                                onValueChange = { newV ->
                                    value = newV
                                    syncHexFromHsv(hue, saturation, newV)
                                },
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        ColorWheelPicker(
                            hue = hue,
                            saturation = saturation,
                            value = value,
                            onHueSaturationChange = { newH, newS ->
                                hue = newH
                                saturation = newS
                                syncHexFromHsv(newH, newS, value)
                            },
                            modifier = Modifier.size(184.dp),
                        )
                    }
                    ColorHsvSliders(
                        hue = hue,
                        saturation = saturation,
                        value = value,
                        onHueChange = { newH ->
                            hue = newH
                            syncHexFromHsv(newH, saturation, value)
                        },
                        onSaturationChange = { newS ->
                            saturation = newS
                            syncHexFromHsv(hue, newS, value)
                        },
                        onValueChange = { newV ->
                            value = newV
                            syncHexFromHsv(hue, saturation, newV)
                        },
                    )
                }

                // HEX input + live contrast preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val filtered = raw.uppercase().take(7)
                            hexText = filtered
                            val parsed = AccentColorUtils.parseHexColorArgb(filtered)
                            if (parsed != null) {
                                val (newH, newS, newV) = AccentColorUtils.argbToHsv(parsed)
                                hue = newH
                                saturation = newS
                                value = newV
                                isHexInvalid = false
                            } else {
                                isHexInvalid = true
                            }
                        },
                        label = { Text(stringResource(R.string.settings_hex_code)) },
                        singleLine = true,
                        isError = isHexInvalid,
                        supportingText = if (isHexInvalid) {
                            { Text(stringResource(R.string.settings_hex_invalid), color = AureonColors.ErrorRed) }
                        } else null,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = AureonMonoFontFamily,
                            color = AureonColors.TextPrimary,
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = selectedColor,
                            unfocusedBorderColor = AureonColors.SubtleBorder,
                            focusedLabelColor = AureonColors.TextSecondary,
                            unfocusedLabelColor = AureonColors.TextSecondary,
                            cursorColor = selectedColor,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_color_hex_input"),
                    )

                    // Real-time preview pill showing contrast-safe foreground on selected accent
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 124.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(selectedColor)
                                .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp)
                                .testTag("custom_color_preview"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = AccentColorUtils.formatHexColor(selectedArgb),
                                color = onSelectedColor,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = AureonMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_color_preview_label),
                            color = AureonColors.TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                // Dialog actions: Cancel / Apply
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("custom_color_cancel"),
                    ) {
                        Text(stringResource(R.string.cancel), color = AureonColors.TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = { onApply(selectedArgb) },
                        enabled = !isHexInvalid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = selectedColor,
                            contentColor = onSelectedColor,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("custom_color_apply"),
                    ) {
                        Text(stringResource(R.string.apply), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorWheelPicker(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueSaturationChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var wheelSizePx by remember { mutableFloatStateOf(1f) }

    fun updateFromOffset(offset: Offset) {
        val radius = (wheelSizePx / 2f).coerceAtLeast(1f)
        val dx = offset.x - radius
        val dy = offset.y - radius
        val dist = hypot(dx, dy)
        val sat = (dist / radius).coerceIn(0f, 1f)
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val normalizedHue = ((angleDeg % 360f) + 360f) % 360f
        onHueSaturationChange(normalizedHue, sat)
    }

    val sweepColors = remember(value) {
        listOf(
            Color(AccentColorUtils.hsvToArgb(0f, 1f, value)),
            Color(AccentColorUtils.hsvToArgb(60f, 1f, value)),
            Color(AccentColorUtils.hsvToArgb(120f, 1f, value)),
            Color(AccentColorUtils.hsvToArgb(180f, 1f, value)),
            Color(AccentColorUtils.hsvToArgb(240f, 1f, value)),
            Color(AccentColorUtils.hsvToArgb(300f, 1f, value)),
            Color(AccentColorUtils.hsvToArgb(360f, 1f, value)),
        )
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .onSizeChanged { wheelSizePx = min(it.width, it.height).toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromOffset(offset) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    updateFromOffset(change.position)
                }
            }
            .testTag("custom_color_wheel"),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Sweep hue ring
            drawCircle(
                brush = Brush.sweepGradient(colors = sweepColors, center = center),
                radius = radius,
                center = center,
            )

            // Radial white-to-transparent saturation blend scaled by current brightness
            val centerTone = Color(AccentColorUtils.hsvToArgb(0f, 0f, value))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(centerTone, centerTone.copy(alpha = 0f)),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )

            // Crisp border
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = radius - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Selector reticle
            val rad = Math.toRadians(hue.toDouble())
            val selectorX = center.x + (cos(rad) * saturation * radius).toFloat()
            val selectorY = center.y + (sin(rad) * saturation * radius).toFloat()
            val currentArgb = AccentColorUtils.hsvToArgb(hue, saturation, value)

            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 10.dp.toPx(),
                center = Offset(selectorX, selectorY),
            )
            drawCircle(
                color = Color(currentArgb),
                radius = 7.5.dp.toPx(),
                center = Offset(selectorX, selectorY),
            )
            drawCircle(
                color = Color.White,
                radius = 8.5.dp.toPx(),
                center = Offset(selectorX, selectorY),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun ColorHsvSliders(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onValueChange: (Float) -> Unit,
) {
    val hueColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }

    GradientColorSlider(
        label = stringResource(R.string.settings_color_hue),
        valueLabel = "${hue.toInt()}°",
        fraction = (hue / 360f).coerceIn(0f, 1f),
        gradientColors = hueColors,
        onFractionChange = { onHueChange(it * 360f) },
        testTag = "custom_color_hue_slider",
    )

    GradientColorSlider(
        label = stringResource(R.string.settings_color_saturation),
        valueLabel = "${(saturation * 100).toInt()}%",
        fraction = saturation.coerceIn(0f, 1f),
        gradientColors = listOf(
            Color(AccentColorUtils.hsvToArgb(hue, 0f, value)),
            Color(AccentColorUtils.hsvToArgb(hue, 1f, value)),
        ),
        onFractionChange = onSaturationChange,
        testTag = "custom_color_saturation_slider",
    )

    GradientColorSlider(
        label = stringResource(R.string.settings_color_luminosity),
        valueLabel = "${(value * 100).toInt()}%",
        fraction = value.coerceIn(0f, 1f),
        gradientColors = listOf(
            Color(0xFF000000),
            Color(AccentColorUtils.hsvToArgb(hue, saturation, 1f)),
        ),
        onFractionChange = onValueChange,
        testTag = "custom_color_value_slider",
    )
}

@Composable
private fun GradientColorSlider(
    label: String,
    valueLabel: String,
    fraction: Float,
    gradientColors: List<Color>,
    onFractionChange: (Float) -> Unit,
    testTag: String,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = AureonColors.TextPrimary,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = valueLabel,
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        onFractionChange((offset.x / widthPx).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        onFractionChange((change.position.x / widthPx).coerceIn(0f, 1f))
                    }
                }
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val trackH = 10.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackH / 2f, trackH / 2f)

                drawRoundRect(
                    brush = Brush.horizontalGradient(gradientColors),
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                    style = Stroke(width = 1.dp.toPx()),
                )

                val thumbR = 8.dp.toPx()
                val thumbX = (fraction * size.width).coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR))
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = thumbR + 1.5.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbR,
                    center = Offset(thumbX, cy),
                )
            }
        }
    }
}
