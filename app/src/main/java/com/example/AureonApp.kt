package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.PresentationMode
import com.example.adaptive.rememberAdaptiveLayoutSpec
import com.example.model.Album
import com.example.model.LibraryCategory
import com.example.model.Playlist
import com.example.model.SelectionOrigin
import com.example.model.Track
import com.example.model.TrackSelectionContext
import com.example.navigation.AppShell
import com.example.ui.components.CategoryNavigation
import com.example.ui.components.MiniPlayer
import com.example.ui.layouts.NativeCarLayout
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.FolderBrowser
import com.example.ui.screens.MusicLibraryScreen
import com.example.ui.screens.PlaybackQueue
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonTheme
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters
import com.example.utilities.lerpPalette
import com.example.viewmodel.AureonViewModel
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Root AUREON Hi-Fi application composable.
 * Connects adaptive multi-device presentation (Phone Portrait/Landscape, Tablet Portrait/Landscape,
 * Native Android Car, and external Android Auto via MediaLibraryService), runtime permissions,
 * SAF document pickers, dynamic palette theming, independent carousel state, persistent MiniPlayer,
 * NowPlayingScreen, AlbumDetailScreen, PlaybackQueue, EqualizerScreen, and all library screens.
 */
@Composable
fun AureonApp(
    container: AureonAppContainer,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: AureonViewModel = viewModel(factory = AureonViewModel.factory(container))

    val libraryState by viewModel.libraryUiState.collectAsStateWithLifecycle()
    val activeCategory by viewModel.activeCategory.collectAsStateWithLifecycle()
    val isSearchOpen by viewModel.isSearchOpen.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val appearance by viewModel.appearancePreferences.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val outputDevices by viewModel.outputDevices.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isAndroidAutoConnected by viewModel.isAndroidAutoConnected.collectAsStateWithLifecycle()
    val lastSelectionOrigin by viewModel.lastSelectionOrigin.collectAsStateWithLifecycle()

    // Continuous carousel position owned at app level so AlbumDetail back-navigation & mode switches restore exact position
    val carouselPosition = remember { Animatable(0f) }

    // Modal / overlay navigation states
    var openedAlbumDetailId by remember { mutableStateOf<String?>(null) }
    var showQueuePanel by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var infoDialogAlbum by remember { mutableStateOf<Album?>(null) }
    var addToPlaylistTrackIds by remember { mutableStateOf<List<String>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Runtime audio permission launcher (READ_MEDIA_AUDIO on API 33+, READ_EXTERNAL_STORAGE on API <= 32)
    val requiredAudioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionStatusUpdated(granted)
        if (!granted) {
            viewModel.showMessage("Permiso denegado. Puedes importar carpetas manualmente desde Carpetas.")
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.importSafFolder(uri)
        }
    }

    val safFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importIndividualFiles(uris)
        }
    }

    // Initial permission check on startup
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, requiredAudioPermission) ==
            PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStatusUpdated(granted)
    }

    // Snackbar feedback for user actions and playback errors
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(playbackState.playbackError) {
        playbackState.playbackError?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.dismissPlaybackError()
        }
    }

    // Mutually exclusive global accent system:
    // - Dynamic ON: extracts & interpolates the focused album palette in real time
    // - Dynamic OFF: applies the user's persisted manual preset or custom accent color
    val targetAccentColors = remember(
        carouselPosition.value,
        libraryState.albums,
        appearance.dynamicColorsEnabled,
        appearance.manualAccentArgb,
    ) {
        if (appearance.dynamicColorsEnabled) {
            if (libraryState.albums.isEmpty()) {
                AureonColors.DefaultAccent to AureonColors.DefaultAccentBright
            } else {
                val pos = carouselPosition.value.coerceIn(0f, (libraryState.albums.size - 1).toFloat())
                val f = floor(pos).toInt().coerceIn(0, libraryState.albums.lastIndex)
                val c = ceil(pos).toInt().coerceIn(0, libraryState.albums.lastIndex)
                val blended = lerpPalette(libraryState.albums[f].palette, libraryState.albums[c].palette, pos - f)
                Color(blended.dominantArgb) to Color(blended.vibrantArgb)
            }
        } else {
            val manual = Color(appearance.manualAccentArgb)
            manual to manual
        }
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetAccentColors.first,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "global_accent_primary",
    )
    val animatedAccentBright by animateColorAsState(
        targetValue = targetAccentColors.second,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "global_accent_bright",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptiveSpec = rememberAdaptiveLayoutSpec(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            preference = appearance.interfaceMode,
            isAndroidAutoConnected = isAndroidAutoConnected,
        )

        CompositionLocalProvider(LocalAdaptiveLayoutSpec provides adaptiveSpec) {
            AureonTheme(
                amoledMode = appearance.amoledMode,
                accentColor = animatedAccent,
                accentBrightColor = animatedAccentBright,
                useAccentForFavorites = !appearance.dynamicColorsEnabled,
            ) {
                BackHandler(enabled = isSearchOpen && openedAlbumDetailId == null && !showEqualizer && !showQueuePanel) {
                    viewModel.closeSearch()
                }
                BackHandler(enabled = !isSearchOpen && activeCategory != LibraryCategory.ALBUMS && openedAlbumDetailId == null && !showEqualizer && !showQueuePanel) {
                    viewModel.selectCategory(LibraryCategory.ALBUMS)
                }

                val topBarSlot: (@Composable () -> Unit)? =
                    if (openedAlbumDetailId == null && !showEqualizer) {
                        {
                            CategoryNavigation(
                                activeCategory = activeCategory,
                                isSearchOpen = isSearchOpen,
                                topNavigationPreferences = appearance.topNavigationPreferences,
                                sortCriteria = preferences.sortCriteria,
                                sortDirection = preferences.sortDirection,
                                onToggleSearch = { viewModel.toggleSearch() },
                                onSelectCategory = { viewModel.selectCategory(it) },
                                onSelectSortCriteria = { viewModel.updateSortCriteria(it) },
                                onSetSortDirection = { viewModel.setSortDirection(it) },
                                onToggleSortDirection = { viewModel.toggleSortDirection() },
                            )
                        }
                    } else null

                val miniPlayerSlot: @Composable () -> Unit = {
                    // Isolate playbackPositionMs collection inside MiniPlayer so carousel NEVER recomposes on progress ticks!
                    val livePositionMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
                    MiniPlayer(
                        playbackState = playbackState,
                        positionMs = livePositionMs,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSkipPrevious = { viewModel.skipPrevious() },
                        onSkipNext = { viewModel.skipNext() },
                        onToggleShuffle = { viewModel.toggleShuffle() },
                        onCycleRepeat = { viewModel.cycleRepeatMode() },
                        onSeekTo = { viewModel.seekTo(it) },
                    )
                }

                val handleDirectTrackSelection: (List<Track>, Int, TrackSelectionContext) -> Unit = { tracks, idx, selectionContext ->
                    openedAlbumDetailId = null
                    showEqualizer = false
                    viewModel.playTrackInList(tracks, idx, selectionContext)
                }

                val mainContentSlot: @Composable () -> Unit = {
                    val detailAlbum = openedAlbumDetailId?.let { id ->
                        libraryState.albums.firstOrNull { it.id == id }
                    }
                    val destinationKey = when {
                        showEqualizer -> "equalizer"
                        detailAlbum != null -> "album_detail_${detailAlbum.id}"
                        isSearchOpen -> "search"
                        activeCategory == LibraryCategory.FOLDERS -> "folders"
                        activeCategory == LibraryCategory.SETTINGS -> "settings"
                        else -> "library"
                    }

                    AnimatedContent(
                        targetState = destinationKey,
                        transitionSpec = {
                            if (adaptiveSpec.isSystemReduceMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                fadeIn(tween(durationMillis = 230, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing))
                            }
                        },
                        label = "main_section_transition",
                        modifier = Modifier.fillMaxSize(),
                    ) { dest ->
                        when {
                            dest == "equalizer" -> {
                                EqualizerScreen(
                                    equalizerState = equalizerState,
                                    outputDevices = outputDevices,
                                    onBack = { showEqualizer = false },
                                    onToggleEnabled = { viewModel.setEqualizerEnabled(it) },
                                    onSelectPreset = { viewModel.selectEqualizerPreset(it) },
                                    onBandLevelChanged = { idx, mb -> viewModel.setEqualizerBandLevel(idx, mb) },
                                    onResetFlat = { viewModel.resetEqualizer() },
                                )
                            }

                            dest.startsWith("album_detail_") && detailAlbum != null -> {
                                val albumTracks = remember(detailAlbum.id, libraryState.tracks) {
                                    viewModel.getTracksForAlbum(detailAlbum.id)
                                }
                                AlbumDetailScreen(
                                    album = detailAlbum,
                                    tracks = albumTracks,
                                    currentTrackId = playbackState.currentTrackId,
                                    isPlaying = playbackState.isPlaying,
                                    onBack = { openedAlbumDetailId = null },
                                    onPlayAlbum = { viewModel.playAlbum(detailAlbum.id, shuffle = null) },
                                    onShuffleAlbum = { viewModel.playAlbum(detailAlbum.id, shuffle = true) },
                                    onToggleFavoriteAlbum = { viewModel.toggleAlbumFavorite(detailAlbum) },
                                    onAddAlbumToQueue = { viewModel.addAlbumToQueue(detailAlbum.id) },
                                    onAddAlbumToPlaylist = {
                                        addToPlaylistTrackIds = albumTracks.map { it.id }
                                    },
                                    onPlayTrackAt = { idx ->
                                        handleDirectTrackSelection(
                                            albumTracks,
                                            idx,
                                            TrackSelectionContext.ALBUM_DETAIL,
                                        )
                                    },
                                    onToggleFavoriteTrack = { viewModel.toggleTrackFavorite(it) },
                                    onPlayTrackNext = { viewModel.playTrackNext(it) },
                                    onAddTrackToQueue = { viewModel.addTrackToQueue(it) },
                                    onAddTrackToPlaylist = { addToPlaylistTrackIds = listOf(it.id) },
                                )
                            }

                            dest == "search" -> {
                                SearchScreen(
                                    query = searchQuery,
                                    results = searchResults,
                                    currentTrackId = playbackState.currentTrackId,
                                    isPlaying = playbackState.isPlaying,
                                    onQueryChange = { viewModel.updateSearchQuery(it) },
                                    onOpenAlbum = { openedAlbumDetailId = it.id },
                                    onSelectArtist = { artist ->
                                        viewModel.updateSearchQuery(artist.name)
                                    },
                                    onSelectFolder = {
                                        viewModel.selectCategory(LibraryCategory.FOLDERS)
                                    },
                                    onPlayTracks = { list, idx ->
                                        handleDirectTrackSelection(
                                            list,
                                            idx,
                                            TrackSelectionContext.SEARCH,
                                        )
                                    },
                                    onPlayPlaylist = { viewModel.playPlaylist(it, false) },
                                    onToggleFavoriteTrack = { viewModel.toggleTrackFavorite(it) },
                                    onPlayTrackNext = { viewModel.playTrackNext(it) },
                                    onAddTrackToQueue = { viewModel.addTrackToQueue(it) },
                                    onAddTrackToPlaylist = { addToPlaylistTrackIds = listOf(it.id) },
                                )
                            }

                            dest == "folders" -> {
                                FolderBrowser(
                                    folders = libraryState.folders,
                                    allTracks = libraryState.tracks,
                                    currentTrackId = playbackState.currentTrackId,
                                    isPlaying = playbackState.isPlaying,
                                    onPickSafFolder = { safFolderLauncher.launch(null) },
                                    onImportAudioFiles = { safFilesLauncher.launch(arrayOf("audio/*")) },
                                    onRescanLibrary = { viewModel.scanLibrary() },
                                    onToggleFolderExcluded = { viewModel.toggleFolderExcluded(it) },
                                    onPlayTrackInFolder = { list, idx ->
                                        handleDirectTrackSelection(
                                            list,
                                            idx,
                                            TrackSelectionContext.FOLDER,
                                        )
                                    },
                                    onToggleFavoriteTrack = { viewModel.toggleTrackFavorite(it) },
                                    onPlayTrackNext = { viewModel.playTrackNext(it) },
                                    onAddTrackToQueue = { viewModel.addTrackToQueue(it) },
                                    onAddTrackToPlaylist = { addToPlaylistTrackIds = listOf(it.id) },
                                )
                            }

                            dest == "settings" -> {
                                SettingsScreen(
                                    preferences = preferences,
                                    appearance = appearance,
                                    activePresentationMode = adaptiveSpec.mode,
                                    isAndroidAutoConnected = isAndroidAutoConnected,
                                    outputDevices = outputDevices,
                                    cacheSizeBytes = viewModel.getCacheSizeBytes(),
                                    totalTracksCount = libraryState.tracks.size,
                                    totalAlbumsCount = libraryState.albums.size,
                                    onUpdatePreferences = { viewModel.updatePreferences(it) },
                                    onSetAmoledMode = { viewModel.setAmoledMode(it) },
                                    onSetDynamicColorsEnabled = { viewModel.setDynamicColorsEnabled(it) },
                                    onSelectPresetAccent = { argb ->
                                        viewModel.setManualAccentColor(argb, isCustom = false)
                                    },
                                    onApplyCustomAccent = { argb ->
                                        viewModel.setManualAccentColor(argb, isCustom = true)
                                    },
                                    onSetTopNavCategoryVisible = { category, visible ->
                                        viewModel.setTopNavCategoryVisible(category, visible)
                                    },
                                    onResetTopNavDefaults = { viewModel.resetTopNavDefaults() },
                                    onSetInterfaceMode = { mode -> viewModel.setInterfaceMode(mode) },
                                    onResetAll = { viewModel.resetAllPreferences() },
                                    onOpenFolders = { viewModel.selectCategory(LibraryCategory.FOLDERS) },
                                    onRescanLibrary = { viewModel.scanLibrary() },
                                    onClearCaches = { viewModel.clearCaches() },
                                    onOpenEqualizer = {
                                        viewModel.refreshOutputDevices()
                                        showEqualizer = true
                                    },
                                )
                            }

                            else -> {
                                MusicLibraryScreen(
                                    libraryState = libraryState,
                                    activeCategory = activeCategory,
                                    carouselPosition = carouselPosition,
                                    playingAlbumId = playbackState.playingAlbumId,
                                    currentTrackId = playbackState.currentTrackId,
                                    currentTrackTitle = playbackState.currentTrack?.title,
                                    isPlaying = playbackState.isPlaying,
                                    preferences = preferences,
                                    lastSelectionOrigin = lastSelectionOrigin,
                                    resolvePlaylistTracks = { viewModel.resolveTracksForPlaylist(it) },
                                    onExplorationStarted = { viewModel.onAlbumExploring() },
                                    onTransitionStarted = { albumId -> viewModel.onAlbumTransitioning(albumId) },
                                    onAlbumSelectionConfirmed = { albumId ->
                                        viewModel.onAlbumSelectionConfirmed(albumId, SelectionOrigin.USER_GESTURE)
                                    },
                                    onOpenAlbumDetail = { openedAlbumDetailId = it.id },
                                    onPlayAlbum = { album ->
                                        if (album.id == playbackState.playingAlbumId) {
                                            viewModel.togglePlayPause()
                                        } else {
                                            viewModel.playAlbum(album.id, shuffle = null)
                                        }
                                    },
                                    onShuffleAlbum = { viewModel.playAlbum(it.id, shuffle = true) },
                                    onToggleFavoriteAlbum = { viewModel.toggleAlbumFavorite(it) },
                                    onAddAlbumToQueue = { viewModel.addAlbumToQueue(it.id) },
                                    onAddAlbumToPlaylist = { album ->
                                        addToPlaylistTrackIds = viewModel.getTracksForAlbum(album.id).map { it.id }
                                    },
                                    onShowAlbumInfo = { infoDialogAlbum = it },
                                    onPlayTrackInList = { list, idx, selectionContext ->
                                        handleDirectTrackSelection(list, idx, selectionContext)
                                    },
                                    onToggleFavoriteTrack = { viewModel.toggleTrackFavorite(it) },
                                    onPlayTrackNext = { viewModel.playTrackNext(it) },
                                    onAddTrackToQueue = { viewModel.addTrackToQueue(it) },
                                    onAddTrackToPlaylist = { addToPlaylistTrackIds = listOf(it.id) },
                                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                                    onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                    onPlayPlaylist = { pl, shuffle -> viewModel.playPlaylist(pl, shuffle) },
                                    onRemoveTrackFromPlaylist = { id, pos -> viewModel.removeTrackFromPlaylist(id, pos) },
                                    onReorderPlaylistTrack = { id, from, to -> viewModel.reorderPlaylistTrack(id, from, to) },
                                    onRequestPermission = { permissionLauncher.launch(requiredAudioPermission) },
                                    onPickSafFolder = { safFolderLauncher.launch(null) },
                                    onImportFiles = { safFilesLauncher.launch(arrayOf("audio/*")) },
                                    onRescanLibrary = { viewModel.scanLibrary() },
                                    onToggleDemoPreview = { viewModel.toggleDemoPreviewMode(it) },
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (adaptiveSpec.mode == PresentationMode.NATIVE_CAR) {
                        NativeCarLayout(
                            libraryState = libraryState,
                            playbackState = playbackState,
                            activeCategory = activeCategory,
                            isSearchOpen = isSearchOpen,
                            carouselPosition = carouselPosition,
                            onSelectCategory = { category ->
                                openedAlbumDetailId = null
                                showEqualizer = false
                                viewModel.selectCategory(category)
                            },
                            onOpenSearch = {
                                openedAlbumDetailId = null
                                showEqualizer = false
                                viewModel.openSearch()
                            },
                            onStepAlbumConfirmed = { album, _ ->
                                viewModel.onAlbumSelectionConfirmed(album.id, SelectionOrigin.USER_TAP)
                            },
                            onToggleFavoriteTrack = {
                                playbackState.currentTrack?.let { viewModel.toggleTrackFavorite(it) }
                            },
                            onOpenQueue = { showQueuePanel = true },
                            topBar = topBarSlot,
                            miniPlayer = miniPlayerSlot,
                            fullParkedContent = mainContentSlot,
                        )
                    } else {
                        AppShell(
                            topBar = topBarSlot,
                            miniPlayer = miniPlayerSlot,
                            content = mainContentSlot,
                        )
                    }

                    // PlaybackQueue slide-over panel
            AnimatedVisibility(
                visible = showQueuePanel,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                PlaybackQueue(
                    playbackState = playbackState,
                    onDismiss = { showQueuePanel = false },
                    onPlayAtIndex = { viewModel.playQueueItemAt(it) },
                    onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRemoveItem = { viewModel.removeQueueItem(it) },
                    onClearQueue = { viewModel.clearQueue() },
                )
            }

            // Snackbar feedback
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp),
            )
        }

        // Album technical info dialog
        infoDialogAlbum?.let { album ->
            AlertDialog(
                onDismissRequest = { infoDialogAlbum = null },
                containerColor = AureonColors.ContainerSurface,
                title = {
                    Text(
                        text = album.title,
                        color = AureonColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Artista: ${album.artist}", color = AureonColors.TextPrimary)
                        if (album.year > 0) Text("Año: ${album.year}", color = AureonColors.TextSecondary)
                        if (album.genre.isNotBlank()) Text("Género: ${album.genre}", color = AureonColors.TextSecondary)
                        Text("Pistas: ${Formatters.formatTrackCount(album.trackCount)}", color = AureonColors.TextSecondary)
                        Text(
                            "Duración total: ${Formatters.formatTotalDurationReadable(album.totalDurationMs)}",
                            color = AureonColors.TextSecondary,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { infoDialogAlbum = null }) {
                        Text("Cerrar", color = LocalAureonColors.current.dynamicAccentSoft)
                    }
                },
            )
        }

        // Add-to-Playlist modal dialog
        addToPlaylistTrackIds?.let { trackIds ->
            AddToPlaylistDialog(
                playlists = libraryState.playlists,
                onDismiss = { addToPlaylistTrackIds = null },
                onSelectPlaylist = { playlistId ->
                    viewModel.addTracksToPlaylist(playlistId, trackIds)
                    addToPlaylistTrackIds = null
                },
                onCreateAndAdd = { name ->
                    viewModel.createPlaylist(name, trackIds)
                    addToPlaylistTrackIds = null
                },
            )
        }
            }
        }
    }
}

@Composable
private fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AureonColors.ContainerSurface,
        title = { Text("Añadir a playlist", color = AureonColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlists.isNotEmpty()) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AureonColors.SecondarySurface)
                                .clickable { onSelectPlaylist(pl.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(pl.name, color = AureonColors.TextPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(
                                Formatters.formatTrackCount(pl.trackIds.size),
                                color = AureonColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    HorizontalDivider(color = AureonColors.SubtleBorder)
                }

                Text("O crear una nueva:", color = AureonColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Nombre de la playlist") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (newName.isNotBlank()) onCreateAndAdd(newName.trim()) else onDismiss()
                }
            ) {
                Text(
                    if (newName.isNotBlank()) "Crear y añadir" else "Cerrar",
                    color = LocalAureonColors.current.dynamicAccentSoft,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = AureonColors.TextSecondary) }
        },
    )
}
