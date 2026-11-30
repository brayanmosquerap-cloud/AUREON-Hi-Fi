package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlbumColorPalette
import com.example.model.Track
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

/**
 * Reusable TrackListRow used across Songs, AlbumDetail, Artist, Favorites, Search, and Playlists.
 */
@Composable
fun TrackRowItem(
    track: Track,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    showArtwork: Boolean,
    palette: AlbumColorPalette = AlbumColorPalette.Default,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    trailingExtra: (@Composable () -> Unit)? = null,
) {
    val extended = LocalAureonColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBg = if (isCurrentTrack) {
        extended.dynamicAccent.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArtwork) {
            ArtworkImage(
                artworkUri = track.artworkUri,
                title = track.albumTitle,
                palette = palette,
                contentDescription = "Carátula de ${track.albumTitle}",
                cornerRadius = 8.dp,
                isThumbnail = true,
                modifier = Modifier.size(44.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
        } else {
            Box(
                modifier = Modifier.width(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrentTrack) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = if (isPlaying) "Reproduciendo" else "Pausado",
                        tint = extended.dynamicAccentSoft,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = if (track.trackNumber > 0) track.trackNumber.toString().padStart(2, '0') else "—",
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrentTrack) extended.dynamicAccentSoft else AureonColors.TextPrimary,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 14.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (showArtwork) "${track.artist} • ${track.albumTitle}" else track.artist,
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Verified audio format tag when available
        val formatLabel = track.audioMetadata.formatLabel
        if (!formatLabel.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(AureonColors.ContainerSurface)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatLabel,
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AureonMonoFontFamily,
                        fontSize = 10.sp,
                    ),
                )
            }
        }

        Text(
            text = Formatters.formatDuration(track.durationMs),
            color = AureonColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (track.isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                tint = if (track.isFavorite) extended.favorite else AureonColors.InactiveElement,
                modifier = Modifier.size(20.dp),
            )
        }

        if (trailingExtra != null) {
            trailingExtra()
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Más opciones de pista",
                    tint = AureonColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = AureonColors.ContainerSurface,
            ) {
                DropdownMenuItem(
                    text = { Text("Reproducir a continuación", color = AureonColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Añadir a la cola", color = AureonColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onAddToQueue()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Añadir a playlist", color = AureonColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    },
                )
            }
        }
    }
}
