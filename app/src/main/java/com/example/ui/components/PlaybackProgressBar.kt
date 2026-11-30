package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

/**
 * Visually sleek, thin audiophile progress bar with a generous 48dp vertical touch area.
 * Prevents visual jump-back while scrubbing and invokes real Media3 seekTo upon release.
 */
@Composable
fun PlaybackProgressBar(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val extended = LocalAureonColors.current
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayedFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayedMs = if (isScrubbing) (scrubFraction * safeDuration).toLong() else positionMs

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = Formatters.formatDuration(displayedMs),
            color = AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AureonMonoFontFamily,
                fontSize = 12.sp,
            ),
            modifier = Modifier.widthIn(min = 40.dp),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled, durationMs) {
                    if (!enabled || durationMs <= 0L) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        onSeekTo((frac * durationMs).toLong())
                    }
                }
                .pointerInput(enabled, durationMs) {
                    if (!enabled || durationMs <= 0L) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            scrubFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val targetMs = (scrubFraction * durationMs).toLong()
                            isScrubbing = false
                            onSeekTo(targetMs)
                        },
                        onDragCancel = {
                            isScrubbing = false
                        },
                    )
                }
                .testTag("playback_progress_bar"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            ) {
                val trackHeight = 4.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                // Inactive rail
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(0f, cy - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner,
                )

                // Active accent fill
                val fillW = (size.width * displayedFraction).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = extended.dynamicAccentSoft,
                        topLeft = Offset(0f, cy - trackHeight / 2f),
                        size = Size(fillW, trackHeight),
                        cornerRadius = corner,
                    )
                }

                // Crisp thumb handle
                val thumbRadius = if (isScrubbing) 8.dp.toPx() else 6.dp.toPx()
                val thumbX = fillW.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f),
                    radius = thumbRadius + 3.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius,
                    center = Offset(thumbX, cy),
                )
            }
        }

        Text(
            text = Formatters.formatDuration(durationMs),
            color = AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AureonMonoFontFamily,
                fontSize = 12.sp,
            ),
            modifier = Modifier.widthIn(min = 40.dp),
        )
    }
}
