package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Album
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

/**
 * AlbumDetailScreen maintaining visual & chromatic continuity with ExpandedAlbumCard.
 * Returns seamlessly to the carousel while preserving carouselPosition.
 */
@Composable
fun AlbumDetailScreen(
    album: Album,
    tracks: List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAlbum: () -> Unit,
    onShuffleAlbum: () -> Unit,
    onToggleFavoriteAlbum: () -> Unit,
    onAddAlbumToQueue: () -> Unit,
    onAddAlbumToPlaylist: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onPlayTrackNext: (Track) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val dominant = Color(album.palette.dominantArgb)
    val dark = Color(album.palette.darkArgb)
    val hasMultipleDiscs = tracks.map { it.discNumber }.distinct().size > 1

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("album_detail_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(dominant.copy(alpha = 0.85f), dark.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .padding(20.dp),
            ) {
                Column {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("album_detail_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver al carrusel",
                            tint = AureonColors.TextPrimary,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        ArtworkImage(
                            artworkUri = album.artworkUri,
                            title = album.title,
                            palette = album.palette,
                            contentDescription = "Carátula de ${album.title}",
                            cornerRadius = 16.dp,
                            seed = album.demoSeed.takeIf { it != 0 } ?: album.id.hashCode(),
                            isThumbnail = false,
                            modifier = Modifier.size(196.dp),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = album.title,
                                color = AureonColors.TextPrimary,
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = album.artist,
                                color = AureonColors.TextPrimary.copy(alpha = 0.86f),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val metaLine = buildList {
                                if (album.year > 0) add(album.year.toString())
                                if (album.genre.isNotBlank() && album.genre != "Sin género") add(album.genre)
                                add(Formatters.formatTrackCount(album.trackCount))
                                add(Formatters.formatTotalDurationReadable(album.totalDurationMs))
                            }.joinToString(" • ")

                            Text(
                                text = metaLine,
                                color = AureonColors.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = onPlayAlbum,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFF5F5F7),
                                        contentColor = Color(0xFF0A0A0D),
                                    ),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.testTag("album_detail_play"),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reproducir", fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = onShuffleAlbum,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.testTag("album_detail_shuffle"),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = AureonColors.TextPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Aleatorio", color = AureonColors.TextPrimary)
                                }

                                IconButton(
                                    onClick = onToggleFavoriteAlbum,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (album.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = "Favorito",
                                        tint = if (album.isFavorite) LocalAureonColors.current.favorite else AureonColors.TextPrimary,
                                    )
                                }

                                IconButton(
                                    onClick = onAddAlbumToQueue,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = "Añadir álbum a la cola",
                                        tint = AureonColors.TextPrimary,
                                    )
                                }

                                IconButton(
                                    onClick = onAddAlbumToPlaylist,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = "Añadir álbum a playlist",
                                        tint = AureonColors.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }

        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val prevDisc = tracks.getOrNull(index - 1)?.discNumber
            if (hasMultipleDiscs && prevDisc != track.discNumber) {
                Text(
                    text = "DISCO ${track.discNumber}",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                )
            }
            TrackRowItem(
                track = track,
                isCurrentTrack = track.id == currentTrackId,
                isPlaying = isPlaying,
                showArtwork = false,
                palette = album.palette,
                onClick = { onPlayTrackAt(index) },
                onToggleFavorite = { onToggleFavoriteTrack(track) },
                onPlayNext = { onPlayTrackNext(track) },
                onAddToQueue = { onAddTrackToQueue(track) },
                onAddToPlaylist = { onAddTrackToPlaylist(track) },
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
