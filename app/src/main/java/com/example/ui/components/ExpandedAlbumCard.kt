package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Album
import com.example.utilities.Formatters

/**
 * Centered expanded album card with strictly 1:1 square artwork on top, extracted palette surface,
 * album title, artist & year, active track title + discrete playback indicator (when playing),
 * circular Play button, and contextual menu button.
 * Adapts spacing smoothly for phone portrait, phone landscape, tablet, and car displays.
 */
@Composable
fun ExpandedAlbumCard(
    album: Album,
    contentAlpha: Float,
    isAlbumCurrentlyPlaying: Boolean,
    isPlaybackActive: Boolean,
    currentTrackTitle: String? = null,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dominant = Color(album.palette.dominantArgb)
    val dark = Color(album.palette.darkArgb)
    val primaryText = Color(album.palette.onCardTextArgb)
    val secondaryText = Color(album.palette.onCardSecondaryTextArgb)
    val shape = RoundedCornerShape(18.dp)

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(dominant, dark)
                )
            ),
    ) {
        val isCompactCardHeight = maxHeight < 290.dp
        val isNarrowCardWidth = maxWidth < 240.dp
        val cardPadding = if (isCompactCardHeight) 8.dp else if (isNarrowCardWidth) 11.dp else 14.dp
        val coverSpacer = if (isCompactCardHeight) 4.dp else 10.dp
        val buttonSpacer = if (isCompactCardHeight) 4.dp else 8.dp
        val titleStyle = when {
            isCompactCardHeight -> MaterialTheme.typography.titleMedium
            isNarrowCardWidth -> MaterialTheme.typography.titleLarge
            else -> MaterialTheme.typography.headlineSmall
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(contentAlpha)
                .padding(cardPadding),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Strictly 1:1 square high-res album artwork
            ArtworkImage(
                artworkUri = album.artworkUri,
                title = album.title,
                palette = album.palette,
                contentDescription = "Carátula de ${album.title}",
                cornerRadius = if (isCompactCardHeight) 10.dp else 12.dp,
                seed = album.demoSeed.takeIf { it != 0 } ?: album.id.hashCode(),
                isThumbnail = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            )

            Spacer(modifier = Modifier.height(coverSpacer))

            // Metadata & explicit Play + Contextual Menu buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isCompactCardHeight) 1.dp else 2.dp),
            ) {
                Text(
                    text = album.title,
                    color = primaryText,
                    style = titleStyle.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = if (album.year > 0) {
                    "${album.artist} • ${album.year}"
                } else {
                    album.artist
                }
                Text(
                    text = subtitle,
                    color = secondaryText,
                    style = if (isCompactCardHeight) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Active song title + discrete playback indicator when this album is playing
                val activeTrackName = if (isAlbumCurrentlyPlaying) currentTrackTitle?.takeIf { it.isNotBlank() } else null
                if (activeTrackName != null) {
                    val pulseAlpha = if (isPlaybackActive) {
                        val infiniteTransition = rememberInfiniteTransition(label = "playing_indicator_pulse")
                        val animated by infiniteTransition.animateFloat(
                            initialValue = 0.50f,
                            targetValue = 1.0f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "playing_dot_alpha",
                        )
                        animated
                    } else {
                        0.45f
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("album_card_playing_track_${album.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = if (isPlaybackActive) "Reproduciendo" else "En pausa",
                            tint = primaryText.copy(alpha = pulseAlpha),
                            modifier = Modifier.size(14.dp),
                        )
                        AnimatedContent(
                            targetState = activeTrackName,
                            transitionSpec = {
                                fadeIn(tween(180, easing = FastOutSlowInEasing))
                                    .togetherWith(fadeOut(tween(140, easing = FastOutSlowInEasing)))
                            },
                            label = "album_card_track_title",
                            modifier = Modifier.weight(1f),
                        ) { trackTitle ->
                            Text(
                                text = trackTitle,
                                color = primaryText.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else if (!isCompactCardHeight) {
                    Text(
                        text = Formatters.formatTrackCount(album.trackCount),
                        color = secondaryText.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.height(buttonSpacer))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Explicit circular Play button (strictly >= 48dp touch target on all devices)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF5F5F7))
                            .clickable(
                                role = Role.Button,
                                onClick = onPlayClick,
                            )
                            .semantics {
                                contentDescription = if (isAlbumCurrentlyPlaying && isPlaybackActive) {
                                    "Pausar ${album.title}"
                                } else {
                                    "Reproducir álbum ${album.title}"
                                }
                            }
                            .testTag("album_play_button_${album.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isAlbumCurrentlyPlaying && isPlaybackActive) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            tint = Color(0xFF101014),
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    // Contextual menu button (strictly >= 48dp touch target on all devices)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(
                                role = Role.Button,
                                onClick = onMoreClick,
                            )
                            .semantics { contentDescription = "Opciones del álbum ${album.title}" }
                            .testTag("album_more_button_${album.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = null,
                            tint = primaryText,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
        }
    }
}
