package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.RepeatMode
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Symmetric 5-control transport bar strictly ordered:
 * Shuffle — Previous — Play/Pause — Next — Repeat.
 * ZERO individual containers around side icons and ZERO volume controls.
 */
@Composable
fun PlaybackControls(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    playButtonSize: Dp = 66.dp,
    spacing: Dp = 32.dp,
    skipIconSize: Dp = 36.dp,
    secondaryIconSize: Dp = 24.dp,
) {
    val extended = LocalAureonColors.current
    val shuffleTint by animateColorAsState(
        targetValue = if (shuffleEnabled) {
            extended.dynamicAccentSoft
        } else {
            AureonColors.TextPrimary.copy(alpha = 0.68f)
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "shuffle_tint",
    )
    val repeatTint by animateColorAsState(
        targetValue = if (repeatMode != RepeatMode.OFF) {
            extended.dynamicAccentSoft
        } else {
            AureonColors.TextPrimary.copy(alpha = 0.68f)
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "repeat_tint",
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .size(48.dp)
                .testTag("control_shuffle"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = if (shuffleEnabled) "Aleatorio activado" else "Activar aleatorio",
                tint = shuffleTint,
                modifier = Modifier.size(secondaryIconSize),
            )
        }

        IconButton(
            onClick = onPrevious,
            modifier = Modifier
                .size(52.dp)
                .testTag("control_previous"),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Canción anterior",
                tint = AureonColors.TextPrimary,
                modifier = Modifier.size(skipIconSize),
            )
        }

        Box(
            modifier = Modifier
                .size(playButtonSize)
                .clip(CircleShape)
                .background(Color(0xFFF5F5F7))
                .clickable(
                    role = Role.Button,
                    onClick = onTogglePlayPause,
                )
                .semantics {
                    contentDescription = if (isPlaying) "Pausar" else "Reproducir"
                }
                .testTag("control_play_pause"),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.86f, animationSpec = tween(150, easing = FastOutSlowInEasing)))
                        .togetherWith(fadeOut(tween(120, easing = FastOutSlowInEasing)))
                },
                label = "play_pause_icon_transition",
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF0A0A0D),
                    modifier = Modifier.size(playButtonSize * 0.54f),
                )
            }
        }

        IconButton(
            onClick = onNext,
            modifier = Modifier
                .size(52.dp)
                .testTag("control_next"),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Canción siguiente",
                tint = AureonColors.TextPrimary,
                modifier = Modifier.size(skipIconSize),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .size(48.dp)
                .testTag("control_repeat"),
        ) {
            Icon(
                imageVector = if (repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = when (repeatMode) {
                    RepeatMode.OFF -> "Repetición desactivada"
                    RepeatMode.ALL -> "Repetir toda la cola"
                    RepeatMode.ONE -> "Repetir canción actual"
                },
                tint = repeatTint,
                modifier = Modifier.size(secondaryIconSize),
            )
        }
    }
}
