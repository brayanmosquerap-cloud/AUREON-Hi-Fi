package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.model.SidebarPreferences
import com.example.model.SidebarSection
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

fun SidebarSection.selectedIcon(): ImageVector = when (this) {
    SidebarSection.LIBRARY -> Icons.Filled.LibraryMusic
    SidebarSection.SEARCH -> Icons.Filled.Search
    SidebarSection.FAVORITES -> Icons.Filled.Favorite
    SidebarSection.FOLDERS -> Icons.Filled.Folder
    SidebarSection.SETTINGS -> Icons.Filled.Settings
}

fun SidebarSection.unselectedIcon(): ImageVector = when (this) {
    SidebarSection.LIBRARY -> Icons.Outlined.LibraryMusic
    SidebarSection.SEARCH -> Icons.Outlined.Search
    SidebarSection.FAVORITES -> Icons.Outlined.FavoriteBorder
    SidebarSection.FOLDERS -> Icons.Outlined.Folder
    SidebarSection.SETTINGS -> Icons.Outlined.Settings
}

/**
 * Minimalist narrow vertical rail matching the left sidebar of AUREON Hi-Fi.
 * - Tablet reference: 76dp rail with static logo + labeled icon pills
 * - Compact landscape rail (phone landscape): 60dp sleek rail with >=48dp touch targets
 * Dynamically animates customizable destinations without interrupting playback.
 */
@Composable
fun Sidebar(
    activeSection: SidebarSection,
    sidebarPreferences: SidebarPreferences = SidebarPreferences.Default,
    onSelectSection: (SidebarSection) -> Unit,
    compactRail: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current
    val railWidth = if (compactRail) 60.dp else 76.dp
    val railShape = RoundedCornerShape(if (compactRail) 18.dp else 24.dp)
    val showItemLabels = !(compactRail && spec.isCompactHeight)

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .clip(railShape)
            .background(extended.railSurface)
            .border(1.dp, extended.borderSubtle, railShape)
            .padding(
                vertical = if (compactRail) 8.dp else 14.dp,
                horizontal = if (compactRail) 4.dp else 6.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top AUREON Logo — purely static visual identity, never interactive or selectable
        Box(
            modifier = Modifier
                .size(if (compactRail) 38.dp else 48.dp)
                .testTag("sidebar_logo"),
            contentAlignment = Alignment.Center,
        ) {
            AureonLogo(size = if (compactRail) 24.dp else 30.dp, color = AureonColors.TextPrimary)
        }

        Spacer(modifier = Modifier.height(if (compactRail) 6.dp else 10.dp))

        // Main navigation icons with smooth 180-200ms enter/exit and balanced redistribution
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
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
                    Box(modifier = Modifier.padding(vertical = if (compactRail) 2.dp else 3.dp)) {
                        SidebarNavItem(
                            label = section.label,
                            selectedIcon = section.selectedIcon(),
                            unselectedIcon = section.unselectedIcon(),
                            selected = activeSection == section,
                            accentColor = extended.dynamicAccent,
                            onAccentColor = extended.onDynamicAccent,
                            compact = compactRail,
                            showLabel = showItemLabels,
                            testTag = section.stableId,
                            onClick = { onSelectSection(section) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    compact: Boolean,
    showLabel: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val containerColor = if (selected) accentColor else Color.Transparent
    val iconColor = if (selected) onAccentColor else AureonColors.TextSecondary
    val textColor = if (selected) onAccentColor else AureonColors.TextSecondary

    Column(
        modifier = Modifier
            .width(if (compact) 48.dp else 62.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
            .background(containerColor)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = if (compact) 6.dp else 8.dp, horizontal = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = iconColor,
            modifier = Modifier.size(if (compact) 21.dp else 22.dp),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                color = textColor,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MaterialTheme.typography.bodySmall.fontFamily,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    letterSpacing = 0.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
