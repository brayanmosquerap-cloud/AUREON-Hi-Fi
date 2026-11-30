package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Album
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AureonColors

@Composable
fun FavoritesScreen(
    favoriteAlbums: List<Album>,
    favoriteTracks: List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onOpenAlbum: (Album) -> Unit,
    onPlayTrackInList: (List<Track>, Int) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onPlayTrackNext: (Track) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favoriteAlbums.isEmpty() && favoriteTracks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("favorites_empty_view"),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = AureonColors.InactiveElement,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = "Aún no tienes favoritos guardados",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Marca tus álbumes y canciones preferidas para acceder rápidamente desde aquí.",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (favoriteAlbums.isNotEmpty()) {
            item {
                Text(
                    text = "Álbumes favoritos",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(favoriteAlbums, key = { it.id }) { album ->
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AureonColors.SecondarySurface)
                                .clickable { onOpenAlbum(album) }
                                .padding(10.dp),
                        ) {
                            ArtworkImage(
                                artworkUri = album.artworkUri,
                                title = album.title,
                                palette = album.palette,
                                contentDescription = album.title,
                                cornerRadius = 10.dp,
                                seed = album.demoSeed.takeIf { it != 0 } ?: album.id.hashCode(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = album.title,
                                color = AureonColors.TextPrimary,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = album.artist,
                                color = AureonColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (favoriteTracks.isNotEmpty()) {
            item {
                Text(
                    text = "Canciones favoritas",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            itemsIndexed(favoriteTracks, key = { _, t -> t.id }) { idx, track ->
                TrackRowItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    showArtwork = true,
                    onClick = { onPlayTrackInList(favoriteTracks, idx) },
                    onToggleFavorite = { onToggleFavoriteTrack(track) },
                    onPlayNext = { onPlayTrackNext(track) },
                    onAddToQueue = { onAddTrackToQueue(track) },
                    onAddToPlaylist = { onAddTrackToPlaylist(track) },
                )
            }
        }
    }
}
