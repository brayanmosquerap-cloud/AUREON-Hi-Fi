package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Album
import com.example.model.AlbumColorPalette
import com.example.model.Artist
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AureonColors
import com.example.utilities.Formatters

@Composable
fun ArtistScreen(
    artists: List<Artist>,
    allTracks: List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onOpenAlbum: (Album) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onPlayTrackNext: (Track) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    val selectedArtist = remember(artists, selectedArtistName) {
        artists.firstOrNull { it.name == selectedArtistName }
    }

    if (selectedArtist != null) {
        BackHandler { selectedArtistName = null }
        val artistTracks = remember(allTracks, selectedArtist.name) {
            allTracks.filter {
                it.albumArtist.equals(selectedArtist.name, ignoreCase = true) ||
                    it.artist.equals(selectedArtist.name, ignoreCase = true)
            }
        }
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("artist_detail_view"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selectedArtistName = null }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver a artistas",
                            tint = AureonColors.TextPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = selectedArtist.name,
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "${Formatters.formatAlbumCount(selectedArtist.albumCount)} · ${Formatters.formatTrackCount(artistTracks.size)}",
                            color = AureonColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Álbumes",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(selectedArtist.albums, key = { it.id }) { album ->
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
                            if (album.year > 0) {
                                Text(
                                    text = album.year.toString(),
                                    color = AureonColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Canciones",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            itemsIndexed(artistTracks, key = { _, t -> t.id }) { idx, track ->
                TrackRowItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    showArtwork = true,
                    onClick = { onPlayTracks(artistTracks, idx) },
                    onToggleFavorite = { onToggleFavoriteTrack(track) },
                    onPlayNext = { onPlayTrackNext(track) },
                    onAddToQueue = { onAddTrackToQueue(track) },
                    onAddToPlaylist = { onAddTrackToPlaylist(track) },
                )
            }
        }
    } else if (artists.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No hay artistas disponibles en tu biblioteca local",
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("artist_list_view"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(artists, key = { it.name }) { artist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AureonColors.SecondarySurface)
                        .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(14.dp))
                        .clickable { selectedArtistName = artist.name }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (artist.artworkUri != null) {
                        ArtworkImage(
                            artworkUri = artist.artworkUri,
                            title = artist.name,
                            palette = artist.albums.firstOrNull()?.palette ?: AlbumColorPalette.Default,
                            contentDescription = artist.name,
                            cornerRadius = 26.dp,
                            isThumbnail = true,
                            modifier = Modifier.size(52.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(AureonColors.ContainerSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = AureonColors.TextSecondary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${Formatters.formatAlbumCount(artist.albumCount)} · ${Formatters.formatTrackCount(artist.trackCount)}",
                            color = AureonColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
