package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlbumColorPalette
import com.example.model.LyricsData
import com.example.model.OutputDeviceInfo
import com.example.model.PlaybackState
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.PlaybackControls
import com.example.ui.components.PlaybackProgressBar
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

/**
 * Full-screen tablet-first NowPlayingScreen:
 * - Left: Large 1:1 square artwork over subtle palette-derived ambient glow
 * - Right: Track metadata, genuine technical readout (source file vs device output),
 *   progress bar, 5 transport controls in exact order (ZERO volume controls),
 *   favorites, local lyrics viewer, equalizer button, queue button
 * - Swipe-down gesture returns smoothly to the library without interrupting playback
 */
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    positionMs: Long,
    palette: AlbumColorPalette,
    lyricsData: LyricsData?,
    outputDevices: List<OutputDeviceInfo>,
    ambientGlowIntensity: Float,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    val extended = LocalAureonColors.current
    val track = playbackState.currentTrack
    val activeMeta = playbackState.activeAudioFormat ?: track?.audioMetadata
    val formatBadge = activeMeta?.buildTechnicalBadge()
    var showLyrics by remember { mutableStateOf(false) }
    var dragDownOffsetPx by remember { mutableFloatStateOf(0f) }

    val vibrant = Color(palette.vibrantArgb)
    val darkTint = Color(palette.darkArgb)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragDownOffsetPx
            }
            .background(extended.canvasBackground)
            .drawBehind {
                if (ambientGlowIntensity > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                vibrant.copy(alpha = 0.28f * ambientGlowIntensity),
                                darkTint.copy(alpha = 0.45f * ambientGlowIntensity),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.28f, size.height * 0.46f),
                            radius = size.maxDimension * 0.72f,
                        )
                    )
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragDownOffsetPx = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount > 0f || dragDownOffsetPx > 0f) {
                            dragDownOffsetPx = (dragDownOffsetPx + dragAmount).coerceAtLeast(0f)
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        if (dragDownOffsetPx > 140f) {
                            onDismiss()
                        }
                        dragDownOffsetPx = 0f
                    },
                    onDragCancel = {
                        dragDownOffsetPx = 0f
                    },
                )
            }
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 16.dp)
            .testTag("now_playing_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with dismiss button & drag handle
            Box(
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .testTag("now_playing_dismiss"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Regresar a la biblioteca",
                        tint = AureonColors.TextPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(46.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AureonColors.TextSecondary.copy(alpha = 0.45f))
                )

                Text(
                    text = "REPRODUCCIÓN EN CURSO",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AureonMonoFontFamily,
                        letterSpacing = 1.4.sp,
                    ),
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val isLandscapeSplit = maxWidth >= 700.dp

                if (isLandscapeSplit) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(42.dp),
                    ) {
                        // Left sector: Large square 1:1 album artwork
                        Box(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ArtworkImage(
                                artworkUri = track?.artworkUri,
                                title = track?.albumTitle ?: "AUREON Hi-Fi",
                                palette = palette,
                                contentDescription = "Carátula de ${track?.albumTitle.orEmpty()}",
                                cornerRadius = 22.dp,
                                isThumbnail = false,
                                modifier = Modifier
                                    .widthIn(max = 460.dp)
                                    .fillMaxWidth(0.92f),
                            )
                        }

                        // Right sector: Metadata OR Local Lyrics + Technical Readout + Progress + Controls
                        Column(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            if (showLyrics) {
                                LocalLyricsPanel(
                                    lyricsData = lyricsData,
                                    positionMs = positionMs,
                                    accentColor = extended.dynamicAccentSoft,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                )
                            } else {
                                NowPlayingMetadataBlock(
                                    track = track,
                                    formatBadge = formatBadge,
                                    activeMeta = activeMeta,
                                    outputDevices = outputDevices,
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            PlaybackProgressBar(
                                positionMs = positionMs,
                                durationMs = playbackState.durationMs,
                                onSeekTo = onSeekTo,
                                enabled = track != null && playbackState.durationMs > 0L,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Strictly ordered controls: Shuffle — Previous — Play/Pause — Next — Repeat
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlaybackControls(
                                    isPlaying = playbackState.isPlaying,
                                    shuffleEnabled = playbackState.shuffleEnabled,
                                    repeatMode = playbackState.repeatMode,
                                    onToggleShuffle = onToggleShuffle,
                                    onPrevious = onSkipPrevious,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onNext = onSkipNext,
                                    onCycleRepeat = onCycleRepeat,
                                    playButtonSize = 68.dp,
                                    spacing = 26.dp,
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            NowPlayingUtilityActions(
                                track = track,
                                showLyrics = showLyrics,
                                onToggleFavorite = { track?.let(onToggleFavorite) },
                                onToggleLyrics = { showLyrics = !showLyrics },
                                onOpenEqualizer = onOpenEqualizer,
                                onOpenQueue = onOpenQueue,
                            )
                        }
                    }
                } else {
                    // Portrait adaptation
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        if (showLyrics) {
                            LocalLyricsPanel(
                                lyricsData = lyricsData,
                                positionMs = positionMs,
                                accentColor = extended.dynamicAccentSoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp),
                            )
                        } else {
                            ArtworkImage(
                                artworkUri = track?.artworkUri,
                                title = track?.albumTitle ?: "AUREON Hi-Fi",
                                palette = palette,
                                contentDescription = "Carátula actual",
                                cornerRadius = 18.dp,
                                isThumbnail = false,
                                modifier = Modifier
                                    .widthIn(max = 340.dp)
                                    .fillMaxWidth(0.86f),
                            )
                            NowPlayingMetadataBlock(
                                track = track,
                                formatBadge = formatBadge,
                                activeMeta = activeMeta,
                                outputDevices = outputDevices,
                            )
                        }
                        PlaybackProgressBar(
                            positionMs = positionMs,
                            durationMs = playbackState.durationMs,
                            onSeekTo = onSeekTo,
                            enabled = track != null && playbackState.durationMs > 0L,
                        )
                        PlaybackControls(
                            isPlaying = playbackState.isPlaying,
                            shuffleEnabled = playbackState.shuffleEnabled,
                            repeatMode = playbackState.repeatMode,
                            onToggleShuffle = onToggleShuffle,
                            onPrevious = onSkipPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onNext = onSkipNext,
                            onCycleRepeat = onCycleRepeat,
                            playButtonSize = 64.dp,
                            spacing = 16.dp,
                        )
                        NowPlayingUtilityActions(
                            track = track,
                            showLyrics = showLyrics,
                            onToggleFavorite = { track?.let(onToggleFavorite) },
                            onToggleLyrics = { showLyrics = !showLyrics },
                            onOpenEqualizer = onOpenEqualizer,
                            onOpenQueue = onOpenQueue,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingMetadataBlock(
    track: Track?,
    formatBadge: String?,
    activeMeta: com.example.model.AudioMetadata?,
    outputDevices: List<OutputDeviceInfo>,
) {
    val extended = LocalAureonColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = track?.title ?: "Sin pista activa",
            color = AureonColors.TextPrimary,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = track?.artist ?: "Selecciona música desde tu biblioteca local",
            color = AureonColors.TextPrimary.copy(alpha = 0.80f),
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (track != null) {
            Text(
                text = if (track.year > 0) "${track.albumTitle} • ${track.year}" else track.albumTitle,
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Real technical information (source stream vs active output device)
        val details = buildList {
            activeMeta?.sampleRateHz?.let { add("${it / 1000.0} kHz".replace(".0 ", " ")) }
            activeMeta?.bitDepth?.let { add("$it bit") }
            activeMeta?.bitrateBps?.takeIf { it > 0 }?.let { add("${it / 1000} kbps") }
            activeMeta?.channelCount?.let {
                add(if (it == 2) "Estéreo" else if (it == 1) "Mono" else "$it canales")
            }
            activeMeta?.fileSizeBytes?.let { add(Formatters.formatFileSize(it)) }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (formatBadge != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, extended.dynamicAccentSoft.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .background(extended.dynamicAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = formatBadge,
                        color = Color(0xFFDCD5FF),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
                    )
                }
            }
            if (details.isNotEmpty()) {
                Text(
                    text = "Archivo: ${details.joinToString(" · ")}",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AureonMonoFontFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val activeOutput = outputDevices.firstOrNull { it.isUsbDac }
            ?: outputDevices.firstOrNull { it.isWiredHeadset }
            ?: outputDevices.firstOrNull { it.isBluetooth }
            ?: outputDevices.firstOrNull()
        if (activeOutput != null) {
            Text(
                text = "Salida Android: ${activeOutput.typeLabel} (${activeOutput.name})",
                color = AureonColors.TextSecondary.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NowPlayingUtilityActions(
    track: Track?,
    showLyrics: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val extended = LocalAureonColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onToggleFavorite,
            enabled = track != null,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_favorite"),
        ) {
            Icon(
                imageVector = if (track?.isFavorite == true) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Favorito",
                tint = if (track?.isFavorite == true) extended.favorite else AureonColors.TextSecondary,
            )
        }

        IconButton(
            onClick = onToggleLyrics,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_lyrics"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = "Letras locales",
                tint = if (showLyrics) extended.dynamicAccentSoft else AureonColors.TextSecondary,
            )
        }

        IconButton(
            onClick = onOpenEqualizer,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_equalizer"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Equalizer,
                contentDescription = "Ecualizador",
                tint = AureonColors.TextSecondary,
            )
        }

        IconButton(
            onClick = onOpenQueue,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_queue"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Cola de reproducción",
                tint = AureonColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun LocalLyricsPanel(
    lyricsData: LyricsData?,
    positionMs: Long,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    val activeLineIndex = remember(lyricsData, positionMs) {
        if (lyricsData == null || !lyricsData.isSynced) -1
        else lyricsData.lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= positionMs }
    }

    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0) {
            listState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AureonColors.SecondarySurface.copy(alpha = 0.72f))
            .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(18.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (lyricsData == null || lyricsData.lines.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = AureonColors.InactiveElement,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "Letras locales no disponibles",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Coloca un archivo .lrc o .txt con el mismo nombre junto al archivo de audio local para ver letras sincronizadas sin conexión.",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = lyricsData.sourceLabel,
                        color = accentColor,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                itemsIndexed(lyricsData.lines) { idx, line ->
                    val active = idx == activeLineIndex
                    Text(
                        text = line.text,
                        color = if (active) AureonColors.TextPrimary else AureonColors.TextSecondary.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            fontSize = if (active) 20.sp else 16.sp,
                        ),
                    )
                }
            }
        }
    }
}
