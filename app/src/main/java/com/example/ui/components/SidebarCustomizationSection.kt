package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SidebarPreferences
import com.example.model.SidebarSection
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Modular section placed inside Settings -> Apariencia allowing users to toggle
 * visibility of customizable left sidebar destinations with live animated preview.
 */
@Composable
fun SidebarCustomizationSection(
    sidebarPreferences: SidebarPreferences,
    onToggleSectionVisibility: (SidebarSection, Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sidebar_customization_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(color = extended.borderSubtle)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.settings_sidebar_customize_title),
                color = AureonColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = stringResource(R.string.settings_sidebar_customize_desc),
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val showLivePreview = maxWidth >= 560.dp

            if (showLivePreview) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    SidebarToggleList(
                        sidebarPreferences = sidebarPreferences,
                        onToggleSectionVisibility = onToggleSectionVisibility,
                        modifier = Modifier.weight(1f),
                    )
                    SidebarLivePreview(
                        sidebarPreferences = sidebarPreferences,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            } else {
                SidebarToggleList(
                    sidebarPreferences = sidebarPreferences,
                    onToggleSectionVisibility = onToggleSectionVisibility,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        OutlinedButton(
            onClick = onResetDefaults,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("settings_reset_sidebar"),
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                tint = AureonColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_sidebar_reset_defaults),
                color = AureonColors.TextPrimary,
            )
        }
    }
}

@Composable
private fun SidebarToggleList(
    sidebarPreferences: SidebarPreferences,
    onToggleSectionVisibility: (SidebarSection, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SidebarSection.entries.forEachIndexed { index, section ->
            val isVisible = sidebarPreferences.isVisible(section)
            SidebarSectionToggleRow(
                section = section,
                isVisible = isVisible,
                onToggle = { checked -> onToggleSectionVisibility(section, checked) },
            )
            if (index < SidebarSection.entries.lastIndex) {
                HorizontalDivider(
                    color = extended.borderSubtle.copy(alpha = 0.55f),
                    modifier = Modifier.padding(start = 52.dp),
                )
            }
        }
    }
}

@Composable
private fun SidebarSectionToggleRow(
    section: SidebarSection,
    isVisible: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val extended = LocalAureonColors.current
    val isLocked = section.isAlwaysVisible
    val iconTint by animateColorAsState(
        targetValue = when {
            isLocked -> AureonColors.TextPrimary
            isVisible -> extended.dynamicAccentSoft
            else -> AureonColors.TextSecondary.copy(alpha = 0.55f)
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "sidebar_row_icon_tint",
    )
    val iconContainerColor by animateColorAsState(
        targetValue = when {
            isLocked -> extended.dynamicAccent.copy(alpha = 0.20f)
            isVisible -> extended.dynamicAccent.copy(alpha = 0.24f)
            else -> AureonColors.ContainerSurface.copy(alpha = 0.65f)
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "sidebar_row_icon_bg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isVisible) AureonColors.TextPrimary else AureonColors.TextSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "sidebar_row_title_color",
    )

    val rowModifier = if (!isLocked) {
        Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                role = Role.Switch,
                onClick = { onToggle(!isVisible) },
            )
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("sidebar_row_${section.stableId}")
    } else {
        Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("sidebar_row_${section.stableId}")
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isVisible) section.selectedIcon() else section.unselectedIcon(),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = section.settingsTitle,
                    color = titleColor,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (isLocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = AureonColors.TextSecondary.copy(alpha = 0.78f),
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_sidebar_always_visible),
                            color = AureonColors.TextSecondary.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                } else {
                    Text(
                        text = if (isVisible) {
                            stringResource(R.string.settings_sidebar_visible)
                        } else {
                            stringResource(R.string.settings_sidebar_hidden)
                        },
                        color = if (isVisible) {
                            extended.dynamicAccentSoft
                        } else {
                            AureonColors.TextSecondary.copy(alpha = 0.72f)
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        Switch(
            checked = isVisible,
            onCheckedChange = if (isLocked) null else onToggle,
            enabled = !isLocked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = extended.onDynamicAccent,
                checkedTrackColor = extended.dynamicAccent,
                uncheckedThumbColor = AureonColors.TextSecondary,
                uncheckedTrackColor = AureonColors.ContainerSurface,
                uncheckedBorderColor = extended.borderSubtle,
                disabledCheckedThumbColor = extended.onDynamicAccent.copy(alpha = 0.72f),
                disabledCheckedTrackColor = extended.dynamicAccent.copy(alpha = 0.42f),
            ),
            modifier = Modifier
                .semantics {
                    contentDescription = "${section.settingsTitle}: " + when {
                        isLocked -> "Siempre visible"
                        isVisible -> "Visible"
                        else -> "Oculto"
                    }
                }
                .testTag("sidebar_toggle_${section.stableId}"),
        )
    }
}

@Composable
private fun SidebarLivePreview(
    sidebarPreferences: SidebarPreferences,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val previewShape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier.testTag("sidebar_live_preview"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_sidebar_preview),
            color = AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall,
        )

        Column(
            modifier = Modifier
                .width(74.dp)
                .height(312.dp)
                .clip(previewShape)
                .background(extended.canvasBackground)
                .border(1.dp, extended.borderSubtle, previewShape)
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                AureonLogo(size = 22.dp, color = AureonColors.TextPrimary, contentDesc = null)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SidebarSection.entries.forEach { section ->
                    AnimatedVisibility(
                        visible = sidebarPreferences.isVisible(section),
                        enter = fadeIn(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        ) + expandVertically(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.CenterVertically,
                        ),
                        exit = fadeOut(
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                        ) + shrinkVertically(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.CenterVertically,
                        ),
                    ) {
                        val isHighlighted = section == SidebarSection.LIBRARY
                        Box(modifier = Modifier.padding(vertical = 2.dp)) {
                            Column(
                                modifier = Modifier
                                    .width(56.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (isHighlighted) extended.dynamicAccent
                                        else Color.Transparent
                                    )
                                    .padding(vertical = 5.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = if (isHighlighted) {
                                        section.selectedIcon()
                                    } else {
                                        section.unselectedIcon()
                                    },
                                    contentDescription = null,
                                    tint = if (isHighlighted) {
                                        extended.onDynamicAccent
                                    } else {
                                        AureonColors.TextSecondary
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = section.label,
                                    color = if (isHighlighted) {
                                        extended.onDynamicAccent
                                    } else {
                                        AureonColors.TextSecondary
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
