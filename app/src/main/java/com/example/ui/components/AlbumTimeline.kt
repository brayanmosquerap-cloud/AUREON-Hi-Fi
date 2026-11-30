package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.WindowWidthClass
import com.example.model.Album
import com.example.model.SortCriteria
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Interactive audiophile precision tick timeline located below AccordionAlbumCarousel.
 * - Supports tap & drag scrubbing with bidirectional carousel sync and zero feedback loops
 * - Scales cleanly for libraries of 10 to 5,000+ albums using a fixed visual tick density
 * - Adapts bottom labels to active SortCriteria (Years / Alphabetical / Timeline) and screen width
 * - Highlights currently playing album position with a subtle indicator dot independent of selection
 */
@Composable
fun AlbumTimeline(
    albums: List<Album>,
    carouselPosition: Float,
    playingAlbumId: String?,
    sortCriteria: SortCriteria,
    onScrubPosition: (Float) -> Unit,
    onScrubFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (albums.isEmpty()) return

    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current
    val maxLabels = when (spec.widthClass) {
        WindowWidthClass.COMPACT -> 5
        WindowWidthClass.MEDIUM -> 6
        else -> 8
    }
    val tickCount = if (spec.widthClass == WindowWidthClass.COMPACT) 48 else 72
    val horizontalOuterPad = if (spec.widthClass == WindowWidthClass.COMPACT) 10.dp else 24.dp

    var widthPx by remember { mutableFloatStateOf(1f) }
    val maxIdx = (albums.size - 1).coerceAtLeast(1)
    val normalizedPos = (carouselPosition / maxIdx.toFloat()).coerceIn(0f, 1f)
    val playingIdx = remember(albums, playingAlbumId) {
        if (playingAlbumId == null) -1 else albums.indexOfFirst { it.id == playingAlbumId }
    }
    val playingNorm = if (playingIdx >= 0) (playingIdx.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f) else -1f

    // Adaptive non-crowded axis labels distributed across the library
    val axisLabels = remember(albums, sortCriteria, maxLabels) {
        buildTimelineLabels(albums, sortCriteria, maxLabels = maxLabels)
    }

    fun xToAlbumPosition(x: Float): Float {
        val ratio = (x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return ratio * (albums.size - 1).coerceAtLeast(0)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalOuterPad)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(albums.size) {
                detectTapGestures { offset ->
                    val target = xToAlbumPosition(offset.x).roundToInt()
                    onScrubFinished(target)
                }
            }
            .pointerInput(albums.size) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onScrubPosition(xToAlbumPosition(change.position.x))
                    },
                    onDragEnd = {
                        onScrubFinished(carouselPosition.roundToInt().coerceIn(0, albums.lastIndex))
                    },
                    onDragCancel = {
                        onScrubFinished(carouselPosition.roundToInt().coerceIn(0, albums.lastIndex))
                    },
                )
            }
            .testTag("album_timeline"),
    ) {
        // Precision tick ruler with downward triangular active needle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val horizontalPad = 8.dp.toPx()
                val usableW = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
                val centerY = size.height * 0.64f
                val activeTickF = normalizedPos * (tickCount - 1)
                val playingTickF = if (playingNorm >= 0f) playingNorm * (tickCount - 1) else -10f

                // Active downward pointer triangle above ruler
                val activeX = horizontalPad + normalizedPos * usableW
                val triSize = 5.5.dp.toPx()
                val triPath = Path().apply {
                    moveTo(activeX, centerY - 9.dp.toPx())
                    lineTo(activeX - triSize, centerY - 14.5.dp.toPx())
                    lineTo(activeX + triSize, centerY - 14.5.dp.toPx())
                    close()
                }
                drawPath(path = triPath, color = extended.dynamicAccentSoft)

                for (i in 0 until tickCount) {
                    val ratio = i.toFloat() / (tickCount - 1).toFloat()
                    val x = horizontalPad + ratio * usableW
                    val dist = abs(i - activeTickF)
                    val bell = exp(-(dist * dist) / 7.5f).toFloat()

                    val isPlayingMark = abs(i - playingTickF) < 0.6f
                    val barHeight = (3.dp.toPx() + 9.5.dp.toPx() * bell)
                    val barWidth = if (dist < 0.6f) 2.6.dp.toPx() else 2.0.dp.toPx()

                    val color = when {
                        dist < 0.6f -> extended.dynamicAccentSoft
                        isPlayingMark -> AureonColors.PlayingIndicator
                        bell > 0.15f -> AureonColors.TextPrimary.copy(alpha = 0.45f + 0.50f * bell)
                        else -> AureonColors.InactiveElement.copy(alpha = 0.65f)
                    }

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x - barWidth / 2f, centerY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            }
        }

        // Adaptive bottom labels (Years / Initials / Dates)
        val activeIdx = carouselPosition.roundToInt().coerceIn(0, albums.lastIndex)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            axisLabels.forEach { (idx, label) ->
                val isNearActive = abs(idx - activeIdx) <= (albums.size / 14).coerceAtLeast(0)
                Text(
                    text = label,
                    color = if (isNearActive) AureonColors.TextPrimary else AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AureonMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (isNearActive) FontWeight.Bold else FontWeight.Normal,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun buildTimelineLabels(
    albums: List<Album>,
    sortCriteria: SortCriteria,
    maxLabels: Int,
): List<Pair<Int, String>> {
    if (albums.isEmpty()) return emptyList()
    if (albums.size <= maxLabels) {
        return albums.mapIndexed { idx, album -> idx to labelForAlbum(album, sortCriteria) }
    }
    val step = (albums.size - 1).toFloat() / (maxLabels - 1).toFloat()
    return (0 until maxLabels).map { slot ->
        val idx = (slot * step).roundToInt().coerceIn(0, albums.lastIndex)
        idx to labelForAlbum(albums[idx], sortCriteria)
    }
}

private fun labelForAlbum(album: Album, criteria: SortCriteria): String = when (criteria) {
    SortCriteria.YEAR -> if (album.year > 0) album.year.toString() else "—"
    SortCriteria.ALBUM_NAME -> album.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    SortCriteria.ARTIST_NAME -> album.artist.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    SortCriteria.DATE_ADDED -> {
        if (album.dateAddedSec > 0L) {
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = album.dateAddedSec * 1000L
            }
            val monthNames = arrayOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
            val m = cal.get(java.util.Calendar.MONTH).coerceIn(0, 11)
            "${monthNames[m]} ${cal.get(java.util.Calendar.YEAR) % 100}"
        } else "—"
    }
}
