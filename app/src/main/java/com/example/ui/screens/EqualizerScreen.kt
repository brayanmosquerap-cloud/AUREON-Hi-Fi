package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EqualizerBand
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import com.example.model.OutputDeviceInfo
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors
import java.util.Locale

/**
 * Real Android AudioEffect Equalizer screen.
 * Dynamically displays the exact bands and center frequencies provided by the device's real DSP.
 * Never fabricates 10 bands if hardware provides 5, and contains ZERO volume controls.
 */
@Composable
fun EqualizerScreen(
    equalizerState: EqualizerState,
    outputDevices: List<OutputDeviceInfo>,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onBandLevelChanged: (Short, Short) -> Unit,
    onResetFlat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val extended = LocalAureonColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("equalizer_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = AureonColors.TextPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Ecualizador de audio",
                        color = AureonColors.TextPrimary,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    val bandDesc = if (equalizerState.isSupported && equalizerState.bands.isNotEmpty()) {
                        "${equalizerState.bands.size} bandas reales del procesador de audio · Sesión #${equalizerState.audioSessionId}"
                    } else {
                        "Procesamiento de audio Android AudioEffect"
                    }
                    Text(
                        text = bandDesc,
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (equalizerState.isSupported) {
                    OutlinedButton(
                        onClick = onResetFlat,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("equalizer_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = AureonColors.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Plano", color = AureonColors.TextPrimary)
                    }

                    Switch(
                        checked = equalizerState.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.onDynamicAccent,
                            checkedTrackColor = extended.dynamicAccent,
                        ),
                        modifier = Modifier.testTag("equalizer_enable_switch"),
                    )
                }
            }
        }

        // Preset pills
        if (equalizerState.isSupported) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqualizerPreset.entries.forEach { preset ->
                    val active = preset == equalizerState.activePreset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (active) extended.dynamicAccent else AureonColors.ContainerSurface
                            )
                            .border(
                                1.dp,
                                if (active) extended.dynamicAccentSoft else AureonColors.SubtleBorder,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("eq_preset_${preset.name.lowercase()}"),
                    ) {
                        Text(
                            text = preset.label,
                            color = if (active) extended.onDynamicAccent else AureonColors.TextSecondary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Main EQ vertical sliders panel
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(AureonColors.SecondarySurface)
                .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(22.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!equalizerState.isSupported || equalizerState.bands.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = AureonColors.InactiveElement,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = equalizerState.statusMessage
                            ?: "Inicia la reproducción de un archivo local para activar el ecualizador real del dispositivo.",
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    equalizerState.bands.forEach { band ->
                        EqualizerBandColumn(
                            band = band,
                            enabled = equalizerState.isEnabled,
                            accentColor = extended.dynamicAccentSoft,
                            onValueChange = { levelMb ->
                                onBandLevelChanged(band.index, levelMb)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }

        // Honest hardware output summary
        if (outputDevices.isNotEmpty()) {
            val active = outputDevices.firstOrNull { it.isUsbDac }
                ?: outputDevices.firstOrNull { it.isWiredHeadset }
                ?: outputDevices.firstOrNull { it.isBluetooth }
                ?: outputDevices.first()
            Text(
                text = "Salida de audio detectada: ${active.typeLabel} · ${active.name} (volumen controlado por el sistema Android)",
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun EqualizerBandColumn(
    band: EqualizerBand,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Short) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dbValue = band.currentLevelMb / 100f
    val dbText = String.format(Locale.US, "%+.1f dB", dbValue)

    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = dbText,
            color = if (enabled) AureonColors.TextPrimary else AureonColors.InactiveElement,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AureonMonoFontFamily,
                fontSize = 11.sp,
            ),
            maxLines = 1,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Slider(
                value = band.currentLevelMb.toFloat(),
                onValueChange = { onValueChange(it.toInt().toShort()) },
                valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = if (enabled) Color.White else AureonColors.InactiveElement,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = AureonColors.ContainerSurface,
                ),
                modifier = Modifier
                    .graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints(
                                minWidth = constraints.minHeight,
                                maxWidth = constraints.maxHeight,
                                minHeight = constraints.minWidth,
                                maxHeight = constraints.maxWidth,
                            )
                        )
                        layout(placeable.height, placeable.width) {
                            placeable.place(
                                x = (placeable.height - placeable.width) / 2,
                                y = (placeable.width - placeable.height) / 2,
                            )
                        }
                    },
            )
        }

        Text(
            text = band.freqLabel,
            color = AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AureonMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}
