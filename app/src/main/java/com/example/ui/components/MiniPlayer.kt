package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.PresentationMode
import com.example.model.PlaybackState
import com.example.ui.theme.LocalAureonColors

/**
 * Pure, symmetric, metadata-free bottom playback control console (MiniPlayer).
 * - Contains EXCLUSIVELY: interactive horizontal progress bar (elapsed/total duration) and
 *   symmetric 5-button transport controls (Shuffle, Previous, Play/Pause, Next, Repeat).
 * - ZERO vertical swipe gestures, ZERO drag handle indicator, ZERO queue button, artwork,
 *   track/artist/album metadata, status text, dividers, or volume controls.
 * - Play/Pause button stays mathematically centered horizontally across all form factors and orientations.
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
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current
    val shape = RoundedCornerShape(if (spec.isCompactHeight) 18.dp else 22.dp)
    val hasActiveTrack = playbackState.currentTrack != null && playbackState.durationMs > 0L

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.consoleSurface)
            .border(1.dp, extended.borderSubtle, shape)
            .testTag("mini_player_console"),
    ) {
        val isLargeTablet = maxWidth >= 840.dp
        val isTablet = maxWidth >= 640.dp
        val isNarrowPhone = maxWidth < 460.dp
        val isPhoneLandscape = spec.mode == PresentationMode.PHONE_LANDSCAPE ||
            (spec.isCompactHeight && !spec.isNativeCarMode && !isNarrowPhone)
        val isCarMode = spec.mode == PresentationMode.NATIVE_CAR

        val horizontalPadding = when {
            isCarMode -> 24.dp
            isPhoneLandscape -> 16.dp
            isLargeTablet -> 28.dp
            isTablet -> 22.dp
            else -> 12.dp
        }
        val verticalPadding = when {
            isPhoneLandscape -> 5.dp
            isCarMode && spec.heightDp < 520f -> 7.dp
            isCarMode -> 11.dp
            isNarrowPhone -> 8.dp
            else -> 10.dp
        }
        val playButtonSize = when {
            isCarMode -> if (spec.heightDp < 520f) 58.dp else 72.dp
            isPhoneLandscape -> 48.dp
            isLargeTablet -> 68.dp
            isTablet -> 64.dp
            else -> 56.dp
        }
        val desiredSpacing = when {
            isCarMode -> if (maxWidth >= 900.dp) 56.dp else 38.dp
            isPhoneLandscape -> 36.dp
            isLargeTablet -> 56.dp
            isTablet -> 42.dp
            maxWidth >= 400.dp -> 22.dp
            else -> 14.dp
        }
        // Guarantee symmetrical spacing fits comfortably inside any viewport width
        val innerWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(240.dp)
        val maxSafeSpacing = ((innerWidth - (200.dp + playButtonSize)) / 4f).coerceAtLeast(4.dp)
        val controlSpacing = minOf(desiredSpacing, maxSafeSpacing)

        val skipIconSize = when {
            isCarMode -> if (spec.heightDp < 520f) 34.dp else 40.dp
            isPhoneLandscape -> 28.dp
            isTablet -> 36.dp
            else -> 30.dp
        }
        val secondaryIconSize = when {
            isCarMode -> 26.dp
            isPhoneLandscape -> 20.dp
            isTablet -> 24.dp
            else -> 22.dp
        }
        val progressWidthFraction = when {
            isCarMode -> 0.92f
            isLargeTablet -> 0.88f
            isTablet -> 0.92f
            else -> 1f
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Wide minimalist progress bar with elapsed and total duration
            PlaybackProgressBar(
                positionMs = positionMs,
                durationMs = playbackState.durationMs,
                onSeekTo = onSeekTo,
                enabled = hasActiveTrack,
                modifier = Modifier.fillMaxWidth(progressWidthFraction),
            )

            Spacer(modifier = Modifier.height(if (isPhoneLandscape) 1.dp else 3.dp))

            // Symmetric centered 5-button transport controls (Play/Pause dead-center across full screen)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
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
                )
            }
        }
    }
}
