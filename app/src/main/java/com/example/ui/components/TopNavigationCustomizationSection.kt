package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.model.LibraryCategory
import com.example.model.TopNavigationPreferences
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Modular section placed inside Settings -> Apariencia allowing users to customize
 * which categories appear in AUREON Hi-Fi's unified top navigation bar, with a real-time
 * Jetpack Compose horizontal preview adapting to both portrait and landscape orientations.
 */
@Composable
fun TopNavigationCustomizationSection(
    topNavigationPreferences: TopNavigationPreferences,
    onToggleCategoryVisibility: (LibraryCategory, Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_nav_customization_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(color = extended.borderSubtle)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.settings_top_nav_customize_title),
                color = AureonColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = stringResource(R.string.settings_top_nav_customize_desc),
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // Real Jetpack Compose live preview of the top navigation bar (adaptive for portrait & landscape)
        TopNavigationLivePreview(
            topNavigationPreferences = topNavigationPreferences,
        )

        // Category visibility toggle rows
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LibraryCategory.entries.forEachIndexed { index, category ->
                val isVisible = topNavigationPreferences.isVisible(category)
                TopNavigationCategoryToggleRow(
                    category = category,
                    isVisible = isVisible,
                    onToggle = { checked -> onToggleCategoryVisibility(category, checked) },
                )
                if (index < LibraryCategory.entries.lastIndex) {
                    HorizontalDivider(
                        color = extended.borderSubtle.copy(alpha = 0.55f),
                        modifier = Modifier.padding(start = 52.dp),
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.settings_top_nav_search_note),
            color = AureonColors.TextSecondary.copy(alpha = 0.82f),
            style = MaterialTheme.typography.bodySmall,
        )

        OutlinedButton(
            onClick = onResetDefaults,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("settings_reset_top_nav"),
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                tint = AureonColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_top_nav_reset_defaults),
                color = AureonColors.TextPrimary,
            )
        }
    }
}

@Composable
private fun TopNavigationLivePreview(
    topNavigationPreferences: TopNavigationPreferences,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val previewShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_nav_live_preview"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_top_nav_preview),
            color = AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(previewShape)
                .background(extended.canvasBackground)
                .border(1.dp, extended.borderSubtle, previewShape)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Fixed top-left Search icon in preview (always visible, never scrolls)
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = AureonColors.TextPrimary,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(18.dp),
            )

            // Horizontally scrollable real Compose category pills (text-only, zero icons/counters)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .animateContentSize(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LibraryCategory.entries.forEach { category ->
                    AnimatedVisibility(
                        visible = topNavigationPreferences.isVisible(category),
                        enter = fadeIn(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        ) + expandHorizontally(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        ),
                        exit = fadeOut(
                            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
                        ) + shrinkHorizontally(
                            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        val isHighlighted = category == LibraryCategory.ALBUMS
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isHighlighted) extended.dynamicAccent else Color.Transparent
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = category.label,
                                color = if (isHighlighted) {
                                    extended.onDynamicAccent
                                } else {
                                    AureonColors.TextSecondary.copy(alpha = 0.9f)
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopNavigationCategoryToggleRow(
    category: LibraryCategory,
    isVisible: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val extended = LocalAureonColors.current
    val isLocked = category.isAlwaysVisible
    val iconTint by animateColorAsState(
        targetValue = when {
            isLocked -> AureonColors.TextPrimary
            isVisible -> extended.dynamicAccentSoft
            else -> AureonColors.TextSecondary.copy(alpha = 0.55f)
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "top_nav_row_icon_tint",
    )
    val iconContainerColor by animateColorAsState(
        targetValue = when {
            isLocked -> extended.dynamicAccent.copy(alpha = 0.20f)
            isVisible -> extended.dynamicAccent.copy(alpha = 0.24f)
            else -> AureonColors.ContainerSurface.copy(alpha = 0.65f)
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "top_nav_row_icon_bg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isVisible) AureonColors.TextPrimary else AureonColors.TextSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "top_nav_row_title_color",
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
            .testTag("top_nav_row_${category.stableId}")
    } else {
        Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("top_nav_row_${category.stableId}")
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
                    imageVector = category.settingsIcon(selected = isVisible),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = category.label,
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
                            text = stringResource(R.string.settings_top_nav_always_visible),
                            color = AureonColors.TextSecondary.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                } else {
                    Text(
                        text = if (isVisible) {
                            stringResource(R.string.settings_top_nav_visible)
                        } else {
                            stringResource(R.string.settings_top_nav_hidden)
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
                    contentDescription = "${category.label}: " + when {
                        isLocked -> "Siempre visible"
                        isVisible -> "Visible"
                        else -> "Oculto"
                    }
                }
                .testTag("top_nav_toggle_${category.stableId}"),
        )
    }
}

private fun LibraryCategory.settingsIcon(selected: Boolean): ImageVector = when (this) {
    LibraryCategory.SONGS -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
    LibraryCategory.ALBUMS -> if (selected) Icons.Filled.Album else Icons.Outlined.Album
    LibraryCategory.ARTISTS -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    LibraryCategory.PLAYLISTS -> if (selected) Icons.AutoMirrored.Rounded.QueueMusic else Icons.AutoMirrored.Outlined.QueueMusic
    LibraryCategory.FAVORITES -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    LibraryCategory.FOLDERS -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
    LibraryCategory.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
