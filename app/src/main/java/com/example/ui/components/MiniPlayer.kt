package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.PlaybackState
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Pure, symmetric, metadata-free bottom playback control console (MiniPlayer).
 * - ZERO artwork, album/track/artist metadata, status placeholders, dividers, or volume controls
 * - Wide interactive horizontal progress bar above the 5 transport controls
 * - Play/Pause button (64–72dp on tablet) mathematically centered horizontally across the console
 * - Queue access button anchored cleanly on the far right edge without shifting center alignment
 * - Upward drag gesture across free console areas opens full-screen NowPlayingScreen
 */
@Composable
fun MiniPlayer(
    playbackState: PlaybackState,
    positionMs: Long,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenQueue: () -> Unit,
    onDragUpProgress: (Float) -> Unit,
    onDragUpReleased: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val shape = RoundedCornerShape(22.dp)
    val hasActiveTrack = playbackState.currentTrack != null && playbackState.durationMs > 0L

    var accumulatedUpDrag by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.consoleSurface)
            .border(1.dp, extended.borderSubtle, shape)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { accumulatedUpDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount < -1f || accumulatedUpDrag > 0f) {
                            accumulatedUpDrag = (accumulatedUpDrag - dragAmount).coerceIn(0f, 360f)
                            onDragUpProgress((accumulatedUpDrag / 220f).coerceIn(0f, 1f))
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        val shouldOpen = accumulatedUpDrag > 75f
                        accumulatedUpDrag = 0f
                        onDragUpReleased(shouldOpen)
                    },
                    onDragCancel = {
                        accumulatedUpDrag = 0f
                        onDragUpReleased(false)
                    },
                )
            }
            .testTag("mini_player_console"),
    ) {
        val isLargeTablet = maxWidth >= 840.dp
        val isTablet = maxWidth >= 640.dp

        val horizontalPadding = when {
            isLargeTablet -> 28.dp
            isTablet -> 22.dp
            else -> 14.dp
        }
        val playButtonSize = when {
            isLargeTablet -> 68.dp
            isTablet -> 64.dp
            else -> 56.dp
        }
        val controlSpacing = when {
            isLargeTablet -> 44.dp
            isTablet -> 30.dp
            else -> 10.dp
        }
        val skipIconSize = when {
            isTablet -> 36.dp
            else -> 32.dp
        }
        val secondaryIconSize = when {
            isTablet -> 24.dp
            else -> 22.dp
        }
        val progressWidthFraction = when {
            isLargeTablet -> 0.86f
            isTablet -> 0.90f
            else -> 1f
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Wide minimalist progress bar above playback controls
            PlaybackProgressBar(
                positionMs = positionMs,
                durationMs = playbackState.durationMs,
                onSeekTo = onSeekTo,
                enabled = hasActiveTrack,
                modifier = Modifier.fillMaxWidth(progressWidthFraction),
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Symmetric centered 5-button controls + far-right Queue access
            Box(
                modifier = Modifier.fillMaxWidth(),
            ) {
                PlaybackControls(
                    isPlaying = playbackState.isPlaying,
                    shuffleEnabled = playbackState.shuffleEnabled,
                    repeatMode = playbackState.repeatMode,
                    onToggleShuffle = onToggleShuffle,
                    onPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onSkipNext,
                    onCycleRepeat = onCycleRepeat,
                    playButtonSize = playButtonSize,
                    spacing = controlSpacing,
                    skipIconSize = skipIconSize,
                    secondaryIconSize = secondaryIconSize,
                    modifier = Modifier.align(Alignment.Center),
                )

                IconButton(
                    onClick = onOpenQueue,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .testTag("mini_player_queue_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Abrir cola de reproducción",
                        tint = AureonColors.TextPrimary.copy(alpha = 0.88f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Subtle horizontal drag handle centered underneath Play/Pause
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(AureonColors.TextSecondary.copy(alpha = 0.45f))
                    .testTag("mini_player_drag_handle"),
            )
        }
    }
}
