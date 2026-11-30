package com.example.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.WindowWidthClass
import com.example.ui.theme.LocalAureonColors

/**
 * Full-bleed AppShell for AUREON Hi-Fi:
 * - ZERO sidebars, ZERO navigation drawers, and ZERO app bottom navigation bars across all devices/orientations.
 * - Uses the unified customizable top navigation bar exclusively, maximizing full horizontal and vertical
 *   space for the vinyl album carousel, interactive timeline, and centered metadata-free MiniPlayer.
 */
@Composable
fun AppShell(
    topBar: (@Composable () -> Unit)?,
    miniPlayer: @Composable () -> Unit,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailingHeaderAction: (@Composable () -> Unit)? = null,
    applySafeDrawingInsets: Boolean = true,
) {
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current

    val horizontalPad = when {
        spec.widthClass == WindowWidthClass.COMPACT -> 8.dp
        spec.isCompactHeight -> 10.dp
        else -> 14.dp
    }
    val verticalPad = if (spec.isCompactHeight) 4.dp else 8.dp
    val playerGap = if (spec.isCompactHeight) 4.dp else 6.dp

    val rootModifier = modifier
        .fillMaxSize()
        .background(extended.canvasBackground)
        .let { base ->
            if (applySafeDrawingInsets) base.windowInsetsPadding(WindowInsets.safeDrawing) else base
        }

    Column(
        modifier = rootModifier.padding(horizontal = horizontalPad, vertical = verticalPad),
    ) {
        if (topBar != null) {
            if (trailingHeaderAction != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        topBar()
                    }
                    trailingHeaderAction()
                }
            } else {
                topBar()
            }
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
