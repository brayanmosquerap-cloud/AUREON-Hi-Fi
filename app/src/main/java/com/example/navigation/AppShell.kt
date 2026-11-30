package com.example.navigation

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.model.SidebarPreferences
import com.example.model.SidebarSection
import com.example.ui.components.Sidebar
import com.example.ui.components.selectedIcon
import com.example.ui.components.unselectedIcon
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Adaptive AppShell for AUREON Hi-Fi driven by LocalAdaptiveLayoutSpec:
 * - Tablet Landscape / Wide Tablet Portrait / Phone Landscape (>= 600dp):
 *   Left Sidebar rail (76dp reference on Tablet, 60dp compact rail on Phone Landscape)
 *   + Right main column (TopNav, Content, persistent MiniPlayer).
 * - Phone Portrait / Narrow Portrait:
 *   Main content + MiniPlayer + compact bottom navigation bar with zero overlap.
 */
@Composable
fun AppShell(
    activeSection: SidebarSection,
    sidebarPreferences: SidebarPreferences = SidebarPreferences.Default,
    onSelectSection: (SidebarSection) -> Unit,
    topBar: (@Composable () -> Unit)?,
    miniPlayer: @Composable () -> Unit,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    applySafeDrawingInsets: Boolean = true,
) {
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current

    val rootModifier = modifier
        .fillMaxSize()
        .background(extended.canvasBackground)
        .let { base ->
            if (applySafeDrawingInsets) base.windowInsetsPadding(WindowInsets.safeDrawing) else base
        }

    Box(modifier = rootModifier) {
        if (spec.useLeftSidebar) {
            val horizontalPad = if (spec.useCompactRail) 8.dp else 12.dp
            val verticalPad = if (spec.isCompactHeight) 4.dp else 8.dp
            val railGap = if (spec.useCompactRail) 8.dp else 12.dp
            val playerGap = if (spec.isCompactHeight) 4.dp else 6.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPad, vertical = verticalPad),
            ) {
                Sidebar(
                    activeSection = activeSection,
                    sidebarPreferences = sidebarPreferences,
                    onSelectSection = onSelectSection,
                    compactRail = spec.useCompactRail,
                    modifier = Modifier.fillMaxHeight(),
                )

                Spacer(modifier = Modifier.width(railGap))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    if (topBar != null) {
                        topBar()
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        content()
                    }

                    Spacer(modifier = Modifier.height(playerGap))

                    miniPlayer()
                }
            }
        } else {
            val horizontalPad = if (spec.widthDp < 380f) 8.dp else 10.dp
            val verticalPad = if (spec.isCompactHeight) 4.dp else 6.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPad, vertical = verticalPad),
            ) {
                if (topBar != null) {
                    topBar()
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    content()
                }

                Spacer(modifier = Modifier.height(6.dp))

                miniPlayer()

                Spacer(modifier = Modifier.height(6.dp))

                CompactBottomNavBar(
                    activeSection = activeSection,
                    sidebarPreferences = sidebarPreferences,
                    onSelectSection = onSelectSection,
                )
            }
        }
    }
}

@Composable
private fun CompactBottomNavBar(
    activeSection: SidebarSection,
    sidebarPreferences: SidebarPreferences,
    onSelectSection: (SidebarSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(extended.railSurface)
            .border(1.dp, extended.borderSubtle, RoundedCornerShape(18.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .animateContentSize(
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            )
            .testTag("compact_bottom_nav_bar"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SidebarSection.entries.forEach { section ->
            val selected = section == activeSection
            AnimatedVisibility(
                visible = sidebarPreferences.isVisible(section),
                enter = fadeIn(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + expandHorizontally(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ),
                exit = fadeOut(
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                ) + shrinkHorizontally(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ),
            ) {
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) extended.dynamicAccent else Color.Transparent)
                        .clickable { onSelectSection(section) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag(section.stableId),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (selected) section.selectedIcon() else section.unselectedIcon(),
                        contentDescription = section.label,
                        tint = if (selected) extended.onDynamicAccent else AureonColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = section.label,
                        color = if (selected) extended.onDynamicAccent else AureonColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
