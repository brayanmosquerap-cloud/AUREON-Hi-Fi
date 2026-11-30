package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppearancePreferences
import com.example.ui.theme.AccentColorUtils
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors

/**
 * Manual accent color customization panel displayed when Dynamic Colors is disabled.
 * Features 12 adaptive circular preset swatches + "Color personalizado" wheel/HSV/HEX picker.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentColorCustomizationSection(
    appearance: AppearancePreferences,
    onSelectPresetColor: (Int) -> Unit,
    onApplyCustomColor: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    var showCustomPicker by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = !appearance.dynamicColorsEnabled,
        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
            expandVertically(tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
            shrinkVertically(tween(200, easing = FastOutSlowInEasing)),
        modifier = modifier,
    ) {
        val selectedArgb = appearance.manualAccentArgb or 0xFF000000.toInt()
        val isCustomSelected = !AccentColorUtils.isPresetColor(selectedArgb)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("accent_color_section"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HorizontalDivider(color = extended.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_accent_color_title),
                        color = AureonColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = stringResource(R.string.settings_accent_color_desc),
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AureonColors.ContainerSurface)
                        .border(1.dp, extended.borderSubtle, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = AccentColorUtils.formatHexColor(selectedArgb),
                        color = extended.dynamicAccentSoft,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AureonMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AccentColorUtils.PresetAccentColors.forEach { preset ->
                    val isSelected = selectedArgb == preset.argb
                    AccentSwatchItem(
                        name = preset.name,
                        swatchColor = Color(preset.argb),
                        checkmarkTint = Color(AccentColorUtils.bestOnAccentContentArgb(preset.argb)),
                        selected = isSelected,
                        onClick = { onSelectPresetColor(preset.argb) },
                        testTag = "accent_preset_${preset.id}",
                    )
                }

                CustomColorSwatchItem(
                    customArgb = if (isCustomSelected) selectedArgb else appearance.lastCustomAccentArgb,
                    selected = isCustomSelected,
                    onClick = { showCustomPicker = true },
                )
            }
        }
    }

    if (showCustomPicker) {
        CustomColorPickerDialog(
            initialArgb = appearance.lastCustomAccentArgb,
            onDismiss = { showCustomPicker = false },
            onApply = { chosenArgb ->
                showCustomPicker = false
                onApplyCustomColor(chosenArgb)
            },
        )
    }
}

@Composable
private fun AccentSwatchItem(
    name: String,
    swatchColor: Color,
    checkmarkTint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        modifier = Modifier
            .width(78.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .semantics { contentDescription = "$name${if (selected) ", seleccionado" else ""}" }
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, Color.White.copy(alpha = 0.90f), CircleShape)
                    } else {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    }
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(swatchColor),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkmarkTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            text = name,
            color = if (selected) AureonColors.TextPrimary else AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CustomColorSwatchItem(
    customArgb: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val customColor = Color(customArgb)
    val customContentTint = Color(AccentColorUtils.bestOnAccentContentArgb(customArgb))

    Column(
        modifier = Modifier
            .width(78.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("accent_custom_button"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, Color.White.copy(alpha = 0.90f), CircleShape)
                    } else {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    }
                )
                .padding(3.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.background(customColor)
                    } else {
                        Modifier.background(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFF7955DC),
                                    Color(0xFF377CF5),
                                    Color(0xFF00B8B0),
                                    Color(0xFF29B878),
                                    Color(0xFFED873A),
                                    Color(0xFFD93150),
                                    Color(0xFF7955DC),
                                )
                            )
                        )
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Colorize,
                contentDescription = null,
                tint = if (selected) customContentTint else Color.White,
                modifier = Modifier.size(19.dp),
            )
        }
        Text(
            text = stringResource(R.string.settings_custom_color),
            color = if (selected) AureonColors.TextPrimary else AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Real-time interactive Compose preview card reflecting the active global accent color
 * across category pill, selected sidebar item, progress bar, playback controls, and active switch.
 */
@Composable
fun AppearanceLivePreview(
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    var previewSwitchChecked by remember { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("appearance_live_preview"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(color = extended.borderSubtle)

        Text(
            text = stringResource(R.string.settings_live_preview_title),
            color = AureonColors.TextPrimary,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(extended.canvasBackground)
                .border(1.dp, extended.borderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top preview row: active sidebar button + active category pill + active switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Selected sidebar button example
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(extended.dynamicAccent)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = extended.onDynamicAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Biblioteca",
                            color = extended.onDynamicAccent,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }

                    // Active category pill example
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(extended.dynamicAccent)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "Álbumes",
                            color = extended.onDynamicAccent,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }

                // Active switch example
                Switch(
                    checked = previewSwitchChecked,
                    onCheckedChange = { previewSwitchChecked = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = extended.onDynamicAccent,
                        checkedTrackColor = extended.dynamicAccent,
                        uncheckedThumbColor = AureonColors.TextSecondary,
                        uncheckedTrackColor = AureonColors.ContainerSurface,
                        uncheckedBorderColor = extended.borderSubtle,
                    ),
                )
            }

            // Miniature progress bar reflecting active accent
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "1:42",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                ) {
                    val trackH = 3.5.dp.toPx()
                    val cy = size.height / 2f
                    val corner = CornerRadius(trackH / 2f, trackH / 2f)
                    val progress = 0.56f
                    val fillW = size.width * progress

                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.16f),
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(size.width, trackH),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = extended.dynamicAccentSoft,
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(fillW, trackH),
                        cornerRadius = corner,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = Offset(fillW, cy),
                    )
                }
                Text(
                    text = "3:50",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
                )
            }

            // Miniature transport controls (white circular play/pause preserved, shuffle & repeat in accent)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = extended.dynamicAccentSoft,
                    modifier = Modifier.size(18.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = AureonColors.TextPrimary,
                    modifier = Modifier.size(24.dp),
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF5F5F7)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = Color(0xFF0A0A0D),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = AureonColors.TextPrimary,
                    modifier = Modifier.size(24.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = extended.dynamicAccentSoft,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
