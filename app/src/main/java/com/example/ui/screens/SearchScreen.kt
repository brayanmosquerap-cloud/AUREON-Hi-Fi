package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.model.Artist
import com.example.model.AudioFolder
import com.example.model.Playlist
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters
import com.example.viewmodel.SearchResults

@Composable
fun SearchScreen(
    query: String,
    results: SearchResults,
    currentTrackId: String?,
    isPlaying: Boolean,
    onQueryChange: (String) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onSelectArtist: (Artist) -> Unit,
    onSelectFolder: (AudioFolder) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onPlayTrackNext: (Track) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("search_screen"),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    "Buscar canciones, álbumes, artistas, playlists, géneros o carpetas…",
                    color = AureonColors.TextSecondary,
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = AureonColors.TextSecondary)
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda", tint = AureonColors.TextSecondary)
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AureonColors.SecondarySurface,
                unfocusedContainerColor = AureonColors.SecondarySurface,
                focusedBorderColor = extended.dynamicAccentSoft,
                unfocusedBorderColor = AureonColors.SubtleBorder,
                focusedTextColor = AureonColors.TextPrimary,
                unfocusedTextColor = AureonColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_input_field"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        val isAllEmpty = results.albums.isEmpty() &&
            results.tracks.isEmpty() &&
            results.artists.isEmpty() &&
            results.playlists.isEmpty() &&
            results.genres.isEmpty() &&
            results.folders.isEmpty()

        if (query.isBlank()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Busca canciones, álbumes, artistas, playlists, géneros o carpetas musicales.",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else if (isAllEmpty) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Sin resultados para \"${results.query}\"",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (results.albums.isNotEmpty()) {
                    item {
                        Text(
                            text = "Álbumes",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(results.albums, key = { it.id }) { album ->
                                Column(
                                    modifier = Modifier
                                        .width(146.dp)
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
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = album.title,
                                        color = AureonColors.TextPrimary,
                                        style = MaterialTheme.typography.titleSmall,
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

                if (results.artists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Artistas",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(results.artists, key = { it.name }) { artist ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AureonColors.ContainerSurface)
                                        .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(12.dp))
                                        .clickable { onSelectArtist(artist) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = extended.dynamicAccentSoft,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = artist.name,
                                        color = AureonColors.TextPrimary,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.genres.isNotEmpty()) {
                    item {
                        Text(
                            text = "Géneros",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(results.genres, key = { it }) { genre ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AureonColors.ContainerSurface)
                                        .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(12.dp))
                                        .clickable { onQueryChange(genre) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = extended.dynamicAccentSoft,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = genre,
                                        color = AureonColors.TextPrimary,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.folders.isNotEmpty()) {
                    item {
                        Text(
                            text = "Carpetas musicales",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(results.folders, key = { it.path }) { folder ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AureonColors.ContainerSurface)
                                        .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(12.dp))
                                        .clickable { onSelectFolder(folder) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = extended.dynamicAccentSoft,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "${folder.displayName} · ${Formatters.formatTrackCount(folder.trackCount)}",
                                        color = AureonColors.TextPrimary,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.playlists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Playlists",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(results.playlists, key = { it.id }) { pl ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AureonColors.ContainerSurface)
                                        .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(12.dp))
                                        .clickable { onPlayPlaylist(pl) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = "${pl.name} · ${Formatters.formatTrackCount(pl.trackIds.size)}",
                                        color = AureonColors.TextPrimary,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.tracks.isNotEmpty()) {
                    item {
                        Text(
                            text = "Canciones",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    itemsIndexed(results.tracks, key = { _, t -> t.id }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentTrack = track.id == currentTrackId,
                            isPlaying = isPlaying,
                            showArtwork = true,
                            onClick = { onPlayTracks(results.tracks, idx) },
                            onToggleFavorite = { onToggleFavoriteTrack(track) },
                            onPlayNext = { onPlayTrackNext(track) },
                            onAddToQueue = { onAddTrackToQueue(track) },
                            onAddToPlaylist = { onAddTrackToPlaylist(track) },
                        )
                    }
                }
            }
        }
    }
}
