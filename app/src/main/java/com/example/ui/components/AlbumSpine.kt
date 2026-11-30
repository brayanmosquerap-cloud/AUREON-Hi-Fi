package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Album
import com.example.ui.theme.AureonColors

/**
 * Physical vertical disc spine rendered for collapsed neighbor albums.
 * Displays rotated vertical title & artist with adaptive contrast and a crisp 1:1 bottom thumbnail.
 */
@Composable
fun AlbumSpine(
    album: Album,
    contentAlpha: Float,
    isCurrentlyPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val bgColor = Color(album.palette.spineBackgroundArgb)
    val textColor = Color(album.palette.onSpineTextArgb)
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        bgColor,
                        bgColor.copy(alpha = 0.90f),
                    )
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(contentAlpha)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Vertical rotated album title & artist (reading top-to-bottom like physical vinyl/CD spines)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Row(
                    modifier = Modifier.rotateClockwiseLayout(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isCurrentlyPlaying) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AureonColors.PlayingIndicator)
                        )
                    }
                    Text(
                        text = album.title,
                        color = textColor,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = album.artist,
                        color = textColor.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Crisp 1:1 square thumbnail anchored at the bottom of the spine
            ArtworkImage(
                artworkUri = album.artworkUri,
                title = album.title,
                palette = album.palette,
                contentDescription = "Miniatura de ${album.title}",
                cornerRadius = 7.dp,
                seed = album.demoSeed.takeIf { it != 0 } ?: album.id.hashCode(),
                isThumbnail = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
            )
        }
    }
}

/**
 * Custom layout modifier rotating content 90 degrees clockwise while swapping width/height constraints
 * so long album titles truncate cleanly with ellipsis instead of clipping prematurely.
 */
private fun Modifier.rotateClockwiseLayout(): Modifier = this.layout { measurable, constraints ->
    val rotatedConstraints = Constraints(
        minWidth = 0,
        maxWidth = constraints.maxHeight,
        minHeight = 0,
        maxHeight = constraints.maxWidth,
    )
    val placeable = measurable.measure(rotatedConstraints)
    layout(width = placeable.height, height = placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2,
        ) {
            rotationZ = 90f
        }
    }
}
