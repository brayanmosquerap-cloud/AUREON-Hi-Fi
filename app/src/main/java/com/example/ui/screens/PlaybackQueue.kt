package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.model.PlaybackState
import com.example.ui.components.ArtworkImage
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

/**
 * PlaybackQueue side panel strictly synchronized with Media3 MediaController's live queue.
 * Supports jumping to any track, moving items up/down, removing items, and clearing with confirmation.
 */
@Composable
fun PlaybackQueue(
    playbackState: PlaybackState,
    onDismiss: () -> Unit,
    onPlayAtIndex: (Int) -> Unit,
    onMoveItem: (from: Int, to: Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    val extended = LocalAureonColors.current
    var showClearConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .widthIn(min = 340.dp, max = 460.dp)
                .fillMaxWidth(0.86f)
                .safeDrawingPadding()
                .padding(12.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(AureonColors.SecondarySurface)
                .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(24.dp))
                .clickable(enabled = false, onClick = {})
                .padding(20.dp)
                .testTag("playback_queue_panel"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Cola de reproducción",
                        color = AureonColors.TextPrimary,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = Formatters.formatTrackCount(playbackState.queue.size),
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (playbackState.queue.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("queue_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Limpiar cola",
                                tint = AureonColors.TextSecondary,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("queue_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar cola",
                            tint = AureonColors.TextPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (playbackState.queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "La cola de reproducción está vacía",
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(
                        items = playbackState.queue,
                        key = { idx, track -> "${track.id}_$idx" },
                    ) { index, track ->
                        val isCurrent = index == playbackState.currentQueueIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isCurrent) extended.dynamicAccent.copy(alpha = 0.22f)
                                    else AureonColors.ContainerSurface.copy(alpha = 0.6f)
                                )
                                .clickable { onPlayAtIndex(index) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkImage(
                                artworkUri = track.artworkUri,
                                title = track.albumTitle,
                                palette = AlbumColorPalette.Default,
                                contentDescription = track.albumTitle,
                                cornerRadius = 8.dp,
                                isThumbnail = true,
                                modifier = Modifier.size(42.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = "Actual",
                                            tint = extended.dynamicAccentSoft,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .padding(end = 4.dp),
                                        )
                                    }
                                    Text(
                                        text = track.title,
                                        color = if (isCurrent) extended.dynamicAccentSoft else AureonColors.TextPrimary,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = track.artist,
                                    color = AureonColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            IconButton(
                                onClick = { if (index > 0) onMoveItem(index, index - 1) },
                                enabled = index > 0,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Subir en la cola",
                                    tint = if (index > 0) AureonColors.TextSecondary else AureonColors.InactiveElement.copy(alpha = 0.4f),
                                )
                            }
                            IconButton(
                                onClick = { if (index < playbackState.queue.lastIndex) onMoveItem(index, index + 1) },
                                enabled = index < playbackState.queue.lastIndex,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Bajar en la cola",
                                    tint = if (index < playbackState.queue.lastIndex) AureonColors.TextSecondary else AureonColors.InactiveElement.copy(alpha = 0.4f),
                                )
                            }
                            IconButton(
                                onClick = { onRemoveItem(index) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Eliminar de la cola",
                                    tint = AureonColors.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = AureonColors.ContainerSurface,
            title = { Text("Limpiar cola", color = AureonColors.TextPrimary) },
            text = {
                Text(
                    "¿Seguro que deseas vaciar la cola de reproducción actual?",
                    color = AureonColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearQueue()
                    }
                ) {
                    Text("Limpiar", color = AureonColors.ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancelar", color = AureonColors.TextSecondary)
                }
            },
        )
    }
}
