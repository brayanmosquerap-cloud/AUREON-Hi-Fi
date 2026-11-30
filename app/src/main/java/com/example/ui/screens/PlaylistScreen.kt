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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AlbumColorPalette
import com.example.model.Playlist
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

@Composable
fun PlaylistScreen(
    playlists: List<Playlist>,
    resolveTracks: (Playlist) -> List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayPlaylist: (Playlist, Boolean) -> Unit,
    onPlayTrackInList: (List<Track>, Int) -> Unit,
    onRemoveTrackFromPlaylist: (Long, Int) -> Unit,
    onReorderPlaylistTrack: (Long, Int, Int) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onPlayTrackNext: (Track) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }

    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        playlists.firstOrNull { it.id == selectedPlaylistId }
    }

    if (selectedPlaylist != null) {
        BackHandler { selectedPlaylistId = null }
        val resolvedTracks = remember(selectedPlaylist, resolveTracks) { resolveTracks(selectedPlaylist) }
        val missingCount = (selectedPlaylist.trackIds.size - resolvedTracks.size).coerceAtLeast(0)

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("playlist_detail_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedPlaylistId = null }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver a playlists",
                                tint = AureonColors.TextPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = selectedPlaylist.name,
                                color = AureonColors.TextPrimary,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = buildString {
                                    append(Formatters.formatTrackCount(resolvedTracks.size))
                                    if (missingCount > 0) append(" · $missingCount no disponibles")
                                },
                                color = AureonColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { renameTarget = selectedPlaylist }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Renombrar playlist", tint = AureonColors.TextSecondary)
                        }
                        IconButton(onClick = { deleteTarget = selectedPlaylist }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar playlist", tint = AureonColors.ErrorRed)
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onPlayPlaylist(selectedPlaylist, false) },
                        enabled = resolvedTracks.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF5F5F7),
                            contentColor = Color(0xFF0A0A0D),
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reproducir", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onPlayPlaylist(selectedPlaylist, true) },
                        enabled = resolvedTracks.isNotEmpty(),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = AureonColors.TextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aleatorio", color = AureonColors.TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (resolvedTracks.isEmpty()) {
                item {
                    Text(
                        text = "Esta playlist está vacía. Usa el menú de cualquier álbum o canción para añadir música.",
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                itemsIndexed(resolvedTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    TrackRowItem(
                        track = track,
                        isCurrentTrack = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        showArtwork = true,
                        onClick = { onPlayTrackInList(resolvedTracks, idx) },
                        onToggleFavorite = { onToggleFavoriteTrack(track) },
                        onPlayNext = { onPlayTrackNext(track) },
                        onAddToQueue = { onAddTrackToQueue(track) },
                        onAddToPlaylist = { onAddTrackToPlaylist(track) },
                        trailingExtra = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (idx > 0) onReorderPlaylistTrack(selectedPlaylist.id, idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir", tint = AureonColors.TextSecondary)
                                }
                                IconButton(
                                    onClick = { if (idx < resolvedTracks.lastIndex) onReorderPlaylistTrack(selectedPlaylist.id, idx, idx + 1) },
                                    enabled = idx < resolvedTracks.lastIndex,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Bajar", tint = AureonColors.TextSecondary)
                                }
                                IconButton(
                                    onClick = { onRemoveTrackFromPlaylist(selectedPlaylist.id, idx) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar de playlist", tint = AureonColors.TextSecondary)
                                }
                            }
                        },
                    )
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp)
                .testTag("playlist_list_screen"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Playlists locales",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.dynamicAccent,
                        contentColor = extended.onDynamicAccent,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("create_playlist_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nueva playlist")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (playlists.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Crea tu primera playlist local para organizar tu colección Hi-Fi.",
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AureonColors.SecondarySurface)
                                .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(16.dp))
                                .clickable { selectedPlaylistId = playlist.id }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (playlist.artworkUri != null) {
                                ArtworkImage(
                                    artworkUri = playlist.artworkUri,
                                    title = playlist.name,
                                    palette = AlbumColorPalette.Default,
                                    contentDescription = playlist.name,
                                    cornerRadius = 10.dp,
                                    isThumbnail = true,
                                    modifier = Modifier.size(54.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AureonColors.ContainerSurface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = null,
                                        tint = extended.dynamicAccentSoft,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = AureonColors.TextPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = Formatters.formatTrackCount(playlist.trackIds.size),
                                    color = AureonColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            IconButton(onClick = { onPlayPlaylist(playlist, false) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Reproducir playlist", tint = AureonColors.TextPrimary)
                            }
                            IconButton(onClick = { deleteTarget = playlist }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar playlist", tint = AureonColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AureonColors.ContainerSurface,
            title = { Text("Nueva playlist", color = AureonColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Nombre de la playlist") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name.trim())
                            showCreateDialog = false
                        }
                    }
                ) { Text("Crear", color = extended.dynamicAccentSoft) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancelar", color = AureonColors.TextSecondary) }
            },
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = AureonColors.ContainerSurface,
            title = { Text("Renombrar playlist", color = AureonColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onRenamePlaylist(target.id, name.trim())
                            renameTarget = null
                        }
                    }
                ) { Text("Guardar", color = extended.dynamicAccentSoft) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancelar", color = AureonColors.TextSecondary) }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = AureonColors.ContainerSurface,
            title = { Text("Eliminar playlist", color = AureonColors.TextPrimary) },
            text = {
                Text(
                    "¿Deseas eliminar \"${target.name}\"? Los archivos de audio locales no se verán afectados.",
                    color = AureonColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(target.id)
                        if (selectedPlaylistId == target.id) selectedPlaylistId = null
                        deleteTarget = null
                    }
                ) { Text("Eliminar", color = AureonColors.ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancelar", color = AureonColors.TextSecondary) }
            },
        )
    }
}
