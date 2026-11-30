package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.WindowWidthClass
import com.example.model.Album
import com.example.model.LibraryCategory
import com.example.model.LibraryStatus
import com.example.model.Playlist
import com.example.model.SelectionOrigin
import com.example.model.Track
import com.example.model.TrackSelectionContext
import com.example.model.UserPreferences
import com.example.ui.components.AccordionAlbumCarousel
import com.example.ui.components.AlbumTimeline
import com.example.ui.components.AureonLogo
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters
import com.example.viewmodel.AureonViewModel
import com.example.viewmodel.LibraryUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Primary MusicLibraryScreen rendering the active top category:
 * - ALBUMS (default): AccordionAlbumCarousel + bidirectionally synchronized AlbumTimeline
 * - SONGS: Complete local track list
 * - ARTISTS: ArtistScreen
 * - PLAYLISTS: PlaylistScreen
 * - FAVORITES: FavoritesScreen
 * Also handles Loading, Scanning, PermissionRequired, Empty, and Error states gracefully.
 */
@Composable
fun MusicLibraryScreen(
    libraryState: LibraryUiState,
    activeCategory: LibraryCategory,
    carouselPosition: Animatable<Float, *>,
    playingAlbumId: String?,
    currentTrackId: String?,
    currentTrackTitle: String?,
    isPlaying: Boolean,
    preferences: UserPreferences,
    lastSelectionOrigin: SelectionOrigin = SelectionOrigin.STATE_RESTORATION,
    resolvePlaylistTracks: (Playlist) -> List<Track>,
    onExplorationStarted: () -> Unit,
    onTransitionStarted: (albumId: String) -> Unit,
    onAlbumSelectionConfirmed: (albumId: String) -> Unit,
    onOpenAlbumDetail: (Album) -> Unit,
    onPlayAlbum: (Album) -> Unit,
    onShuffleAlbum: (Album) -> Unit,
    onToggleFavoriteAlbum: (Album) -> Unit,
    onAddAlbumToQueue: (Album) -> Unit,
    onAddAlbumToPlaylist: (Album) -> Unit,
    onShowAlbumInfo: (Album) -> Unit,
    onPlayTrackInList: (List<Track>, Int, TrackSelectionContext) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onPlayTrackNext: (Track) -> Unit,
    onAddTrackToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayPlaylist: (Playlist, Boolean) -> Unit,
    onRemoveTrackFromPlaylist: (Long, Int) -> Unit,
    onReorderPlaylistTrack: (Long, Int, Int) -> Unit,
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onRescanLibrary: () -> Unit,
    onToggleDemoPreview: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current
    var timelineSnapJob by remember { mutableStateOf<Job?>(null) }

    // Synchronize carouselPosition when album order changes, when a song is directly selected,
    // or when playback switches albums (Next, Previous, Natural Auto-Advance, Android Auto, external controls)
    // WITHOUT triggering duplicate auto-play loops.
    val orderSignature = libraryState.albums.map { it.id }
    LaunchedEffect(orderSignature, libraryState.selectedAlbumIndex, lastSelectionOrigin) {
        if (libraryState.albums.isNotEmpty()) {
            val maxIdx = libraryState.albums.lastIndex
            val target = libraryState.selectedAlbumIndex.coerceIn(0, maxIdx).toFloat()
            if (kotlin.math.abs(carouselPosition.value - target) > 0.01f) {
                val shouldAnimateCentering = lastSelectionOrigin == SelectionOrigin.TRACK_DIRECT_SELECTION ||
                    lastSelectionOrigin == SelectionOrigin.SKIP_NEXT ||
                    lastSelectionOrigin == SelectionOrigin.SKIP_PREVIOUS ||
                    lastSelectionOrigin == SelectionOrigin.TRACK_AUTO_ADVANCE ||
                    lastSelectionOrigin == SelectionOrigin.ANDROID_AUTO ||
                    lastSelectionOrigin == SelectionOrigin.EXTERNAL_MEDIA_CONTROL
                if (shouldAnimateCentering && !spec.isSystemReduceMotion) {
                    val approachStart = AureonViewModel.computeSmartCarouselApproachStart(
                        currentPosition = carouselPosition.value,
                        targetPosition = target,
                        maxIndex = maxIdx,
                    )
                    if (approachStart != null) {
                        carouselPosition.snapTo(approachStart)
                    }
                    carouselPosition.animateTo(
                        targetValue = target,
                        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                    )
                } else {
                    carouselPosition.snapTo(target)
                }
            }
        }
    }

    when (val status = libraryState.status) {
        is LibraryStatus.Loading, is LibraryStatus.Scanning -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .testTag("library_scanning_state"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(color = extended.dynamicAccentSoft)
                    Text(
                        text = if (status is LibraryStatus.Scanning) "Escaneando biblioteca local…" else "Cargando biblioteca…",
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }

        is LibraryStatus.PermissionRequired, is LibraryStatus.Empty -> {
            EmptyOrPermissionLibraryView(
                needsPermission = status is LibraryStatus.PermissionRequired,
                onRequestPermission = onRequestPermission,
                onPickSafFolder = onPickSafFolder,
                onImportFiles = onImportFiles,
                onActivateDemoPreview = { onToggleDemoPreview(true) },
                modifier = modifier,
            )
        }

        is LibraryStatus.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Error al leer la biblioteca local",
                        color = AureonColors.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = status.message,
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onRescanLibrary,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.dynamicAccent,
                            contentColor = extended.onDynamicAccent,
                        ),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reintentar escaneo")
                    }
                }
            }
        }

        is LibraryStatus.Ready -> {
            Column(modifier = modifier.fillMaxSize()) {
                // Transparent preview mode indicator (never blends fake albums with real user files)
                if (libraryState.isDemoMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (spec.widthClass == WindowWidthClass.COMPACT) 4.dp else 16.dp,
                                vertical = 2.dp,
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .background(AureonColors.ContainerSurface.copy(alpha = 0.85f))
                            .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (spec.widthClass == WindowWidthClass.COMPACT) {
                                "Demostración visual · Importa música real"
                            } else {
                                "Modo de demostración visual (sin archivos locales) · Importa música para reproducir audio real"
                            },
                            color = AureonColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = onPickSafFolder) {
                                Text(
                                    if (spec.widthClass == WindowWidthClass.COMPACT) "Importar" else "Importar carpeta",
                                    color = extended.dynamicAccentSoft,
                                )
                            }
                            TextButton(onClick = { onToggleDemoPreview(false) }) {
                                Text("Salir", color = AureonColors.TextSecondary)
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = activeCategory,
                    transitionSpec = {
                        if (spec.isSystemReduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(durationMillis = 240, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing))
                        }
                    },
                    label = "library_category_transition",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { category ->
                    when (category) {
                        LibraryCategory.ALBUMS -> {
                            // Hero center area: AccordionAlbumCarousel + adaptive AlbumTimeline
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                AccordionAlbumCarousel(
                                    albums = libraryState.albums,
                                    carouselPosition = carouselPosition,
                                    playingAlbumId = playingAlbumId,
                                    isPlaybackActive = isPlaying,
                                    currentTrackTitle = currentTrackTitle,
                                    selectedAlbumId = libraryState.selectedAlbumId,
                                    autoPlayOnAlbumSelect = preferences.autoPlayOnAlbumSelect,
                                    onExplorationStarted = {
                                        timelineSnapJob?.cancel()
                                        timelineSnapJob = null
                                        onExplorationStarted()
                                    },
                                    onTransitionStarted = { id ->
                                        timelineSnapJob?.cancel()
                                        timelineSnapJob = null
                                        onTransitionStarted(id)
                                    },
                                    onAlbumSelectionConfirmed = onAlbumSelectionConfirmed,
                                    onOpenAlbumDetail = onOpenAlbumDetail,
                                    onPlayAlbum = onPlayAlbum,
                                    onShuffleAlbum = onShuffleAlbum,
                                    onToggleFavoriteAlbum = onToggleFavoriteAlbum,
                                    onAddAlbumToQueue = onAddAlbumToQueue,
                                    onAddAlbumToPlaylist = onAddAlbumToPlaylist,
                                    onShowAlbumInfo = onShowAlbumInfo,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                )

                                if (spec.showTimeline) {
                                    Spacer(modifier = Modifier.height(6.dp))

                                    AlbumTimeline(
                                        albums = libraryState.albums,
                                        carouselPosition = carouselPosition.value,
                                        playingAlbumId = playingAlbumId,
                                        sortCriteria = preferences.sortCriteria,
                                        onScrubPosition = { newPos ->
                                            timelineSnapJob?.cancel()
                                            timelineSnapJob = null
                                            onExplorationStarted()
                                            scope.launch {
                                                carouselPosition.snapTo(
                                                    newPos.coerceIn(0f, (libraryState.albums.size - 1).coerceAtLeast(0).toFloat())
                                                )
                                            }
                                        },
                                        onScrubFinished = { targetIdx ->
                                            val clamped = targetIdx.coerceIn(0, libraryState.albums.lastIndex)
                                            val targetAlbum = libraryState.albums.getOrNull(clamped) ?: return@AlbumTimeline
                                            timelineSnapJob?.cancel()
                                            onTransitionStarted(targetAlbum.id)
                                            timelineSnapJob = scope.launch {
                                                val result = carouselPosition.animateTo(
                                                    targetValue = clamped.toFloat(),
                                                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                                                )
                                                if (result.endReason == AnimationEndReason.Finished) {
                                                    onAlbumSelectionConfirmed(targetAlbum.id)
                                                }
                                            }
                                        },
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }
                        }

                        LibraryCategory.SONGS -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("songs_list_view"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                itemsIndexed(libraryState.tracks, key = { _, t -> t.id }) { idx, track ->
                                    TrackRowItem(
                                        track = track,
                                        isCurrentTrack = track.id == currentTrackId,
                                        isPlaying = isPlaying,
                                        showArtwork = true,
                                        onClick = {
                                            onPlayTrackInList(
                                                libraryState.tracks,
                                                idx,
                                                TrackSelectionContext.GENERAL_SONGS,
                                            )
                                        },
                                        onToggleFavorite = { onToggleFavoriteTrack(track) },
                                        onPlayNext = { onPlayTrackNext(track) },
                                        onAddToQueue = { onAddTrackToQueue(track) },
                                        onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                    )
                                }
                            }
                        }

                        LibraryCategory.ARTISTS -> {
                            ArtistScreen(
                                artists = libraryState.artists,
                                allTracks = libraryState.tracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                onOpenAlbum = onOpenAlbumDetail,
                                onPlayTracks = { list, idx ->
                                    onPlayTrackInList(list, idx, TrackSelectionContext.ARTIST)
                                },
                                onToggleFavoriteTrack = onToggleFavoriteTrack,
                                onPlayTrackNext = onPlayTrackNext,
                                onAddTrackToQueue = onAddTrackToQueue,
                                onAddTrackToPlaylist = onAddTrackToPlaylist,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        LibraryCategory.PLAYLISTS -> {
                            PlaylistScreen(
                                playlists = libraryState.playlists,
                                resolveTracks = resolvePlaylistTracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                onCreatePlaylist = onCreatePlaylist,
                                onRenamePlaylist = onRenamePlaylist,
                                onDeletePlaylist = onDeletePlaylist,
                                onPlayPlaylist = onPlayPlaylist,
                                onPlayTrackInList = { list, idx ->
                                    onPlayTrackInList(list, idx, TrackSelectionContext.PLAYLIST)
                                },
                                onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                                onReorderPlaylistTrack = onReorderPlaylistTrack,
                                onToggleFavoriteTrack = onToggleFavoriteTrack,
                                onPlayTrackNext = onPlayTrackNext,
                                onAddTrackToQueue = onAddTrackToQueue,
                                onAddTrackToPlaylist = onAddTrackToPlaylist,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        LibraryCategory.FAVORITES -> {
                            FavoritesScreen(
                                favoriteAlbums = libraryState.albums.filter { it.isFavorite },
                                favoriteTracks = libraryState.tracks.filter { it.isFavorite },
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                onOpenAlbum = onOpenAlbumDetail,
                                onPlayTrackInList = { list, idx ->
                                    onPlayTrackInList(list, idx, TrackSelectionContext.FAVORITES)
                                },
                                onToggleFavoriteTrack = onToggleFavoriteTrack,
                                onPlayTrackNext = onPlayTrackNext,
                                onAddTrackToQueue = onAddTrackToQueue,
                                onAddTrackToPlaylist = onAddTrackToPlaylist,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        LibraryCategory.FOLDERS, LibraryCategory.SETTINGS -> Unit
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyOrPermissionLibraryView(
    needsPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onActivateDemoPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(if (spec.isCompactHeight) 10.dp else 20.dp)
            .testTag(if (needsPermission) "library_permission_state" else "library_empty_state"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(AureonColors.SecondarySurface)
                .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(24.dp))
                .padding(if (spec.isCompactHeight) 16.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (spec.isCompactHeight) 8.dp else 14.dp),
        ) {
            AureonLogo(size = if (spec.isCompactHeight) 34.dp else 46.dp, color = AureonColors.TextPrimary)

            Text(
                text = if (needsPermission) "Acceso a tu música local" else "Tu biblioteca local está vacía",
                color = AureonColors.TextPrimary,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (needsPermission) {
                    "AUREON Hi-Fi reproduce exclusivamente archivos locales sin conexión (FLAC, WAV, MP3, AAC, M4A, OGG, OPUS). Concede permiso de lectura de audio o selecciona una carpeta."
                } else {
                    "No se encontraron archivos musicales en el dispositivo. Selecciona una carpeta musical mediante Storage Access Framework o importa pistas locales."
                },
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(2.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (needsPermission) {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.dynamicAccent,
                            contentColor = extended.onDynamicAccent,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("grant_audio_permission_button"),
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Conceder permiso de audio")
                    }
                }

                Button(
                    onClick = onPickSafFolder,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (needsPermission) AureonColors.ContainerSurface else extended.dynamicAccent,
                        contentColor = if (needsPermission) AureonColors.TextPrimary else extended.onDynamicAccent,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("empty_pick_folder_button"),
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Seleccionar carpeta")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onImportFiles,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("empty_import_files_button"),
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = AureonColors.TextPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar archivos", color = AureonColors.TextPrimary)
                }

                TextButton(
                    onClick = onActivateDemoPreview,
                    modifier = Modifier.testTag("activate_demo_preview_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = extended.dynamicAccentSoft,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Vista de demostración", color = extended.dynamicAccentSoft)
                }
            }
        }
    }
}
