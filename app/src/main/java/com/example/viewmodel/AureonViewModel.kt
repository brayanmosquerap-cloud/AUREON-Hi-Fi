package com.example.viewmodel

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AureonAppContainer
import com.example.library.DemoCatalogProvider
import com.example.model.Album
import com.example.model.AlbumColorPalette
import com.example.model.AlbumSelectionPhase
import com.example.model.AppearancePreferences
import com.example.model.Artist
import com.example.model.AudioFolder
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import com.example.model.InterfaceModePreference
import com.example.model.LibraryCategory
import com.example.model.LibraryStatus
import com.example.model.LyricsData
import com.example.model.OutputDeviceInfo
import com.example.model.PlaybackState
import com.example.model.Playlist
import com.example.model.SelectionOrigin
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.model.TopNavigationPreferences
import com.example.model.Track
import com.example.model.TrackSelectionContext
import com.example.model.UserPreferences
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LibraryUiState(
    val status: LibraryStatus = LibraryStatus.Loading,
    val albums: List<Album> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val selectedAlbumId: String? = null,
    val selectedAlbumIndex: Int = 0,
    val isDemoMode: Boolean = false,
)

@Immutable
data class SearchResults(
    val query: String = "",
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val genres: List<String> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
)

@OptIn(FlowPreview::class)
class AureonViewModel(
    private val container: AureonAppContainer,
) : ViewModel() {

    private val repo = container.libraryRepository
    private val prefsRepo = container.preferencesRepository
    private val playback = container.playbackController
    private val equalizer = container.equalizerController
    private val outputInspector = container.audioOutputInspector

    // Independent top navigation & search state (completely decoupled from playbackState!)
    private val _activeCategory = MutableStateFlow(LibraryCategory.ALBUMS)
    val activeCategory: StateFlow<LibraryCategory> = _activeCategory.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _selectedAlbumId = MutableStateFlow<String?>(null)
    val selectedAlbumId: StateFlow<String?> = _selectedAlbumId.asStateFlow()

    private val _albumSelectionPhase = MutableStateFlow<AlbumSelectionPhase>(AlbumSelectionPhase.Idle)
    val albumSelectionPhase: StateFlow<AlbumSelectionPhase> = _albumSelectionPhase.asStateFlow()

    private var lastAutoPlayTriggeredAlbumId: String? = null

    private val _isScanning = MutableStateFlow(false)
    private val _hasAudioPermission = MutableStateFlow(false)
    private val _demoModeEnabled = MutableStateFlow(false)
    private val _libraryError = MutableStateFlow<String?>(null)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // Preferences
    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val appearancePreferences: StateFlow<AppearancePreferences> = prefsRepo.appearancePreferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppearancePreferences.Default)

    val topNavigationPreferences: StateFlow<TopNavigationPreferences> = prefsRepo.topNavigationPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, TopNavigationPreferences.Default)

    // Playback state & isolated position state (carousel never observes playbackPositionMs)
    val playbackState: StateFlow<PlaybackState> = playback.playbackState
    val playbackPositionMs: StateFlow<Long> = playback.playbackPositionMs
    val isAndroidAutoConnected: StateFlow<Boolean> = playback.isAndroidAutoConnected

    private val _lastSelectionOrigin = MutableStateFlow(SelectionOrigin.STATE_RESTORATION)
    val lastSelectionOrigin: StateFlow<SelectionOrigin> = _lastSelectionOrigin.asStateFlow()

    // Equalizer & Output hardware info
    val equalizerState: StateFlow<EqualizerState> = equalizer.state
    private val _outputDevices = MutableStateFlow<List<OutputDeviceInfo>>(emptyList())
    val outputDevices: StateFlow<List<OutputDeviceInfo>> = _outputDevices.asStateFlow()

    // Lyrics state for current playing track
    private val _lyricsData = MutableStateFlow<LyricsData?>(null)
    val lyricsData: StateFlow<LyricsData?> = _lyricsData.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Cached demo catalog (never mixed with real local tracks)
    private val demoCatalog by lazy { DemoCatalogProvider.createPreviewCatalog() }

    private data class RawLibraryInputs(
        val tracks: List<Track>,
        val palettes: Map<String, AlbumColorPalette>,
        val favAlbumIds: Set<String>,
        val playlists: List<Playlist>,
        val folders: List<AudioFolder>,
    )

    private val rawInputsFlow = combine(
        repo.tracksFlow,
        repo.palettesMap,
        repo.favoriteAlbumIds,
        repo.playlistsFlow,
        repo.foldersFlow,
    ) { tracks, palettes, favAlbums, playlists, folders ->
        RawLibraryInputs(tracks, palettes, favAlbums, playlists, folders)
    }

    private data class MetaFlags(
        val isScanning: Boolean,
        val hasPermission: Boolean,
        val demoMode: Boolean,
        val error: String?,
        val selectedAlbumId: String?,
    )

    private val metaFlagsFlow = combine(
        _isScanning,
        _hasAudioPermission,
        _demoModeEnabled,
        _libraryError,
        _selectedAlbumId,
    ) { scanning, hasPerm, demo, err, selId ->
        MetaFlags(scanning, hasPerm, demo, err, selId)
    }

    val libraryUiState: StateFlow<LibraryUiState> = combine(
        rawInputsFlow,
        preferences,
        metaFlagsFlow,
    ) { raw, prefs, flags ->
        val useDemo = flags.demoMode && raw.tracks.isEmpty()

        val activeTracks = if (useDemo) demoCatalog.tracks else raw.tracks
        val unsortedAlbums = if (useDemo) {
            demoCatalog.albums.map { it.copy(isFavorite = it.id in raw.favAlbumIds) }
        } else {
            buildAlbumsFromTracks(raw.tracks, raw.palettes, raw.favAlbumIds)
        }

        val sortedAlbums = sortAlbums(unsortedAlbums, prefs.sortCriteria, prefs.sortDirection)
        val artists = buildArtistsFromAlbums(sortedAlbums, activeTracks)

        // Preserve selected album by its unique ID across sort/filter changes!
        val resolvedSelectedId = when {
            sortedAlbums.isEmpty() -> null
            flags.selectedAlbumId != null && sortedAlbums.any { it.id == flags.selectedAlbumId } ->
                flags.selectedAlbumId
            useDemo -> sortedAlbums.getOrNull(4)?.id ?: sortedAlbums.first().id
            else -> sortedAlbums.first().id
        }
        val resolvedIndex = if (resolvedSelectedId != null) {
            sortedAlbums.indexOfFirst { it.id == resolvedSelectedId }.coerceAtLeast(0)
        } else 0

        val status = when {
            flags.error != null -> LibraryStatus.Error(flags.error)
            flags.isScanning && sortedAlbums.isEmpty() -> LibraryStatus.Scanning
            sortedAlbums.isNotEmpty() -> LibraryStatus.Ready(isDemoMode = useDemo)
            !flags.hasPermission -> LibraryStatus.PermissionRequired
            else -> LibraryStatus.Empty
        }

        LibraryUiState(
            status = status,
            albums = sortedAlbums,
            tracks = activeTracks,
            artists = artists,
            playlists = raw.playlists,
            folders = raw.folders,
            selectedAlbumId = resolvedSelectedId,
            selectedAlbumIndex = resolvedIndex,
            isDemoMode = useDemo,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUiState())

    val searchResults: StateFlow<SearchResults> = combine(
        _searchQuery.debounce(150L),
        libraryUiState,
    ) { query, lib ->
        val q = query.trim()
        if (q.isEmpty()) {
            SearchResults(query = "")
        } else {
            val matchedGenres = lib.tracks
                .asSequence()
                .map { it.genre.trim() }
                .filter { it.isNotBlank() && it.contains(q, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .take(20)
                .toList()
            val matchedFolders = lib.folders.filter {
                !it.isExcluded && (
                    it.displayName.contains(q, ignoreCase = true) ||
                        it.path.contains(q, ignoreCase = true)
                    )
            }.take(20)

            SearchResults(
                query = q,
                tracks = lib.tracks.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        it.albumTitle.contains(q, ignoreCase = true) ||
                        it.genre.contains(q, ignoreCase = true) ||
                        it.folderPath.contains(q, ignoreCase = true) ||
                        it.fileName.contains(q, ignoreCase = true)
                }.take(80),
                albums = lib.albums.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        it.genre.contains(q, ignoreCase = true)
                }.take(40),
                artists = lib.artists.filter {
                    it.name.contains(q, ignoreCase = true)
                }.take(30),
                playlists = lib.playlists.filter {
                    it.name.contains(q, ignoreCase = true)
                }.take(20),
                genres = matchedGenres,
                folders = matchedFolders,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    init {
        playback.connect()
        refreshOutputDevices()

        // Clean up any obsolete visual/gesture preferences without disturbing user data or other settings
        viewModelScope.launch {
            prefsRepo.cleanupObsoletePreferences()
        }

        // Keep PlaybackController lookup synced with real tracks & restore last queue if idle
        viewModelScope.launch {
            repo.tracksFlow.collect { realTracks ->
                playback.updateCatalogTracks(realTracks)
                if (realTracks.isNotEmpty()) {
                    _demoModeEnabled.value = false
                    val savedIds = repo.getSavedQueueTrackIds()
                    if (savedIds.isNotEmpty()) {
                        val map = realTracks.associateBy { it.id }
                        val restored = savedIds.mapNotNull { map[it] }
                        playback.restoreSavedQueueIfIdle(restored)
                    }
                }
            }
        }

        // Bind real hardware Equalizer whenever ExoPlayer provides a valid audioSessionId
        viewModelScope.launch {
            playbackState
                .map { it.audioSessionId }
                .distinctUntilChanged()
                .collect { sessionId ->
                    if (sessionId > 0) {
                        val prefs = preferences.first()
                        equalizer.attachToSession(
                            audioSessionId = sessionId,
                            initialEnabled = prefs.equalizerEnabled,
                            initialPreset = prefs.equalizerPreset,
                            savedCustomLevels = prefs.customEqLevelsMb,
                        )
                    }
                }
        }

        // Enrich metadata & load local lyrics whenever currentTrack changes
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { a, b -> a?.id == b?.id }
                .collect { track ->
                    if (track == null) {
                        _lyricsData.value = null
                    } else {
                        launch { repo.enrichTrackMetadataIfNeeded(track) }
                        launch { _lyricsData.value = repo.loadLyrics(track) }
                    }
                }
        }

        // If the currently active top navigation category becomes hidden, safely return to Albums
        viewModelScope.launch {
            var previousPrefs = topNavigationPreferences.value
            topNavigationPreferences.collect { currentPrefs ->
                val active = _activeCategory.value
                if (previousPrefs.isVisible(active) && !currentPrefs.isVisible(active)) {
                    _activeCategory.value = LibraryCategory.ALBUMS
                }
                previousPrefs = currentPrefs
            }
        }

        // Synchronize centered album whenever playback changes albums (Next, Previous, Natural Auto-Advance,
        // Android Auto, steering wheel, or external media controls) WITHOUT firing a second playback request.
        viewModelScope.launch {
            playbackState
                .map { it.playingAlbumId }
                .distinctUntilChanged()
                .collect { playingAlbumId ->
                    if (playingAlbumId.isNullOrBlank()) return@collect
                    val phase = _albumSelectionPhase.value
                    val isUserActivelyDragging = phase is AlbumSelectionPhase.Exploring ||
                        phase is AlbumSelectionPhase.Transitioning
                    if (!isUserActivelyDragging && _selectedAlbumId.value != playingAlbumId) {
                        val reportedOrigin = playback.lastTransitionOrigin.value
                        val resolvedOrigin = when (reportedOrigin) {
                            SelectionOrigin.TRACK_DIRECT_SELECTION,
                            SelectionOrigin.SKIP_NEXT,
                            SelectionOrigin.SKIP_PREVIOUS,
                            SelectionOrigin.TRACK_AUTO_ADVANCE,
                            SelectionOrigin.ANDROID_AUTO,
                            SelectionOrigin.EXTERNAL_MEDIA_CONTROL,
                            SelectionOrigin.STATE_RESTORATION -> reportedOrigin
                            else -> if (isAndroidAutoConnected.value) {
                                SelectionOrigin.ANDROID_AUTO
                            } else {
                                SelectionOrigin.EXTERNAL_MEDIA_CONTROL
                            }
                        }
                        syncSelectedAlbumFromExternalPlayback(playingAlbumId, resolvedOrigin)
                    }
                }
        }
    }

    // --- Permissions & Library Scanning ---

    fun onPermissionStatusUpdated(granted: Boolean) {
        val wasGranted = _hasAudioPermission.value
        _hasAudioPermission.value = granted
        if (granted && !wasGranted) {
            scanLibrary()
        }
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            _libraryError.value = null
            try {
                val count = repo.scanFullLocalLibrary()
                if (count > 0) {
                    _demoModeEnabled.value = false
                    showMessage("Biblioteca actualizada: $count pistas locales")
                }
            } catch (e: Exception) {
                _libraryError.value = "Error al escanear la biblioteca: ${e.localizedMessage ?: "error desconocido"}"
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importSafFolder(uri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val added = repo.importSafFolder(uri)
                if (added > 0) {
                    _demoModeEnabled.value = false
                    showMessage("Carpeta importada: $added pistas encontradas")
                } else {
                    showMessage("No se encontraron archivos de audio compatibles en la carpeta seleccionada")
                }
            } catch (e: Exception) {
                showMessage("No se pudo leer la carpeta seleccionada")
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importIndividualFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val added = repo.importIndividualFiles(uris)
                if (added > 0) {
                    _demoModeEnabled.value = false
                    showMessage("Importadas $added pistas locales")
                } else {
                    showMessage("Ninguno de los archivos seleccionados es un formato de audio compatible")
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun toggleDemoPreviewMode(enabled: Boolean) {
        _demoModeEnabled.value = enabled
        if (enabled) {
            _selectedAlbumId.value = null
        }
    }

    fun toggleFolderExcluded(folder: AudioFolder) {
        viewModelScope.launch {
            repo.toggleFolderExcluded(folder)
        }
    }

    // --- Navigation & Selection (NEVER alters active playback!) ---

    fun selectCategory(category: LibraryCategory) {
        _isSearchOpen.value = false
        _activeCategory.value = category
    }

    fun openSearch() {
        _isSearchOpen.value = true
    }

    fun closeSearch() {
        _isSearchOpen.value = false
    }

    fun toggleSearch() {
        _isSearchOpen.value = !_isSearchOpen.value
    }

    fun selectAlbumById(albumId: String, origin: SelectionOrigin = SelectionOrigin.STATE_RESTORATION) {
        if (_selectedAlbumId.value != albumId) {
            _lastSelectionOrigin.value = origin
            _selectedAlbumId.value = albumId
        }
    }

    /**
     * Updates the focused carousel album in response to Android Auto, steering-wheel controls,
     * or external MediaController changes. Strictly updates visual focus without re-triggering playback.
     */
    fun syncSelectedAlbumFromExternalPlayback(albumId: String, origin: SelectionOrigin) {
        if (albumId.isBlank()) return
        if (libraryUiState.value.albums.none { it.id == albumId }) return
        _lastSelectionOrigin.value = origin
        lastAutoPlayTriggeredAlbumId = albumId
        _albumSelectionPhase.value = AlbumSelectionPhase.Confirmed(albumId)
        _selectedAlbumId.value = albumId
    }

    /**
     * Marks the carousel as actively being dragged/explored by the user.
     * Cancels any pending transition confirmation without disturbing current playback.
     */
    fun onAlbumExploring() {
        _lastSelectionOrigin.value = SelectionOrigin.USER_GESTURE
        _albumSelectionPhase.value = AlbumSelectionPhase.Exploring
        lastAutoPlayTriggeredAlbumId = null
    }

    /**
     * Marks the carousel as animating toward a destination album after release or tap.
     * Intermediate albums do not trigger playback during transition.
     */
    fun onAlbumTransitioning(targetAlbumId: String) {
        _albumSelectionPhase.value = AlbumSelectionPhase.Transitioning(targetAlbumId)
        lastAutoPlayTriggeredAlbumId = null
    }

    /**
     * Single definitive confirmation event fired ONLY when an intentional user selection
     * (drag/fling settle, side-spine tap settle, or timeline scrub settle) finishes centering.
     * Never called during app startup, library scanning, queue restoration, orientation change,
     * interface mode change, Android Auto sync, or re-sorting.
     */
    fun onAlbumSelectionConfirmed(
        albumId: String,
        origin: SelectionOrigin = SelectionOrigin.USER_GESTURE,
    ) {
        _lastSelectionOrigin.value = origin
        _selectedAlbumId.value = albumId
        _albumSelectionPhase.value = AlbumSelectionPhase.Confirmed(albumId)

        val shouldAutoPlay = shouldAutoPlayOnConfirmedSelection(
            confirmedAlbumId = albumId,
            currentlyPlayingAlbumId = playbackState.value.playingAlbumId,
            autoPlayEnabled = preferences.value.autoPlayOnAlbumSelect,
            lastTriggeredAlbumId = lastAutoPlayTriggeredAlbumId,
            origin = origin,
        )
        if (!shouldAutoPlay) return

        val orderedTracks = getTracksForAlbum(albumId)
        val playableTracks = orderedTracks.filter { !it.isDemo && it.contentUri.isNotBlank() }
        if (playableTracks.isEmpty()) return

        lastAutoPlayTriggeredAlbumId = albumId
        playback.playTracks(
            tracks = playableTracks,
            startIndex = 0,
            shuffle = null, // Preserve user's active shuffle toggle
            origin = origin,
        )
    }

    fun updateSortCriteria(criteria: SortCriteria) {
        // Ensure current album stays selected by ID before re-sorting
        val currentId = libraryUiState.value.selectedAlbumId
        if (currentId != null) _selectedAlbumId.value = currentId
        viewModelScope.launch {
            prefsRepo.updatePreferences { it.copy(sortCriteria = criteria) }
        }
    }

    fun toggleSortDirection() {
        val currentId = libraryUiState.value.selectedAlbumId
        if (currentId != null) _selectedAlbumId.value = currentId
        viewModelScope.launch {
            prefsRepo.updatePreferences { prefs ->
                val nextDir = if (prefs.sortDirection == SortDirection.ASCENDING) {
                    SortDirection.DESCENDING
                } else {
                    SortDirection.ASCENDING
                }
                prefs.copy(sortDirection = nextDir)
            }
        }
    }

    fun setSortDirection(direction: SortDirection) {
        val currentId = libraryUiState.value.selectedAlbumId
        if (currentId != null) _selectedAlbumId.value = currentId
        viewModelScope.launch {
            prefsRepo.updatePreferences { it.copy(sortDirection = direction) }
        }
    }

    // --- Explicit Playback Actions (ONLY started on explicit user request!) ---

    fun playAlbum(albumId: String, shuffle: Boolean? = null) {
        val tracks = getTracksForAlbum(albumId)
        if (tracks.isEmpty()) return
        lastAutoPlayTriggeredAlbumId = albumId
        playback.playTracks(tracks, startIndex = 0, shuffle = shuffle, origin = SelectionOrigin.USER_TAP)
    }

    fun playTrackInList(
        tracks: List<Track>,
        startIndex: Int,
        context: TrackSelectionContext = TrackSelectionContext.GENERAL_SONGS,
    ) {
        val selectedTrack = tracks.getOrNull(startIndex) ?: return
        playSelectedTrack(
            track = selectedTrack,
            contextTracks = tracks,
            context = context,
        )
    }

    /**
     * Single-tap unified entry point whenever the user explicitly selects a song to play from any section
     * (General Songs, Search, Artists, Album Detail, Favorites, Playlists, or Music Folders):
     * 1. Builds the exact playback queue preserving context (album sequence vs. playlist/favorites sequence).
     * 2. Starts playback at the exact selected track index (never restarting from track #1).
     * 3. Automatically navigates to Biblioteca -> Álbumes and centers/expands the owning album cover
     *    with SelectionOrigin.TRACK_DIRECT_SELECTION so carousel centering never triggers duplicate playback.
     */
    fun playSelectedTrack(
        track: Track,
        contextTracks: List<Track>,
        context: TrackSelectionContext,
    ) {
        val currentLib = libraryUiState.value
        val plan = resolveDirectTrackPlaybackPlan(
            selectedTrack = track,
            contextTracks = contextTracks,
            context = context,
            allLibraryTracks = currentLib.tracks,
            orderedAlbums = currentLib.albums,
        )

        // Update carousel & navigation state atomically BEFORE/WITH playback trigger.
        // Setting TRACK_DIRECT_SELECTION + lastAutoPlayTriggeredAlbumId prevents any auto-play loop.
        _lastSelectionOrigin.value = plan.selectionOrigin
        plan.targetAlbumId?.let { targetAlbumId ->
            lastAutoPlayTriggeredAlbumId = targetAlbumId
            _albumSelectionPhase.value = AlbumSelectionPhase.Confirmed(targetAlbumId)
            _selectedAlbumId.value = targetAlbumId
        }
        _isSearchOpen.value = false
        _activeCategory.value = plan.targetCategory

        playback.playTracks(
            tracks = plan.queueTracks,
            startIndex = plan.startIndex,
            shuffle = null,
            origin = plan.selectionOrigin,
        )
    }

    fun playPlaylist(playlist: Playlist, shuffle: Boolean? = null) {
        val tracks = resolveTracksForPlaylist(playlist)
        if (tracks.isEmpty()) {
            showMessage("La playlist no contiene pistas locales disponibles")
            return
        }
        playback.playTracks(tracks, startIndex = 0, shuffle = shuffle, origin = SelectionOrigin.USER_TAP)
    }

    fun addAlbumToQueue(albumId: String) {
        val tracks = getTracksForAlbum(albumId)
        if (tracks.isEmpty()) return
        if (tracks.all { it.isDemo }) {
            showMessage("Importa archivos de audio locales para añadirlos a la cola")
            return
        }
        playback.addToQueue(tracks)
        showMessage("Álbum añadido a la cola de reproducción")
    }

    fun addTrackToQueue(track: Track) {
        if (track.isDemo) {
            showMessage("Importa archivos de audio locales para añadirlos a la cola")
            return
        }
        playback.addToQueue(listOf(track))
        showMessage("Añadida a la cola: ${track.title}")
    }

    fun playTrackNext(track: Track) {
        if (track.isDemo) {
            showMessage("Importa archivos de audio locales para reproducir")
            return
        }
        playback.playNext(track)
        showMessage("Se reproducirá a continuación: ${track.title}")
    }

    fun togglePlayPause() = playback.togglePlayPause()
    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)
    fun skipNext() = playback.skipNext()
    fun skipPrevious() = playback.skipPrevious()
    fun toggleShuffle() = playback.toggleShuffle()
    fun cycleRepeatMode() = playback.cycleRepeatMode()
    fun playQueueItemAt(index: Int) = playback.playQueueItemAt(index)
    fun moveQueueItem(from: Int, to: Int) = playback.moveQueueItem(from, to)
    fun removeQueueItem(index: Int) = playback.removeQueueItem(index)
    fun clearQueue() = playback.clearQueue()
    fun dismissPlaybackError() = playback.clearError()

    // --- Favorites & Playlists ---

    fun toggleTrackFavorite(track: Track) {
        viewModelScope.launch {
            repo.toggleTrackFavorite(track.id, track.isFavorite)
        }
    }

    fun toggleAlbumFavorite(album: Album) {
        viewModelScope.launch {
            repo.toggleAlbumFavorite(album.id, album.isFavorite)
        }
    }

    fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.createPlaylist(name, initialTrackIds)
            showMessage("Playlist \"$name\" creada")
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { repo.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repo.deletePlaylist(playlistId)
            showMessage("Playlist eliminada")
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        viewModelScope.launch {
            repo.addTracksToPlaylist(playlistId, trackIds)
            showMessage("Añadido a la playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, position: Int) {
        viewModelScope.launch { repo.removeTrackFromPlaylist(playlistId, position) }
    }

    fun reorderPlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { repo.reorderPlaylistTrack(playlistId, fromIndex, toIndex) }
    }

    // --- Equalizer ---

    fun setEqualizerEnabled(enabled: Boolean) {
        equalizer.setEnabled(enabled)
        viewModelScope.launch {
            prefsRepo.updatePreferences { it.copy(equalizerEnabled = enabled) }
        }
    }

    fun setEqualizerBandLevel(bandIndex: Short, levelMb: Short) {
        val levels = equalizer.setBandLevel(bandIndex, levelMb)
        viewModelScope.launch {
            prefsRepo.updatePreferences {
                it.copy(
                    equalizerPreset = EqualizerPreset.CUSTOM,
                    customEqLevelsMb = levels,
                )
            }
        }
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        equalizer.applyPreset(preset)
        viewModelScope.launch {
            prefsRepo.updatePreferences { it.copy(equalizerPreset = preset) }
        }
    }

    fun resetEqualizer() {
        equalizer.resetFlat()
        viewModelScope.launch {
            prefsRepo.updatePreferences {
                it.copy(equalizerPreset = EqualizerPreset.FLAT, customEqLevelsMb = emptyList())
            }
        }
    }

    fun refreshOutputDevices() {
        _outputDevices.value = outputInspector.getActiveOutputDevices()
    }

    // --- Search ---

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // --- Preferences & Cache ---

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { prefsRepo.updatePreferences(transform) }
    }

    fun setAmoledMode(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAmoledMode(enabled) }
    }

    fun setDynamicColorsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicColorsEnabled(enabled) }
    }

    fun setManualAccentColor(argb: Int, isCustom: Boolean = false) {
        viewModelScope.launch { prefsRepo.setManualAccentColor(argb, isCustom) }
    }

    fun setInterfaceMode(mode: InterfaceModePreference) {
        _lastSelectionOrigin.value = SelectionOrigin.ORIENTATION_OR_MODE_CHANGE
        viewModelScope.launch { prefsRepo.setInterfaceMode(mode) }
    }

    fun setTopNavCategoryVisible(category: LibraryCategory, visible: Boolean) {
        if (category.isAlwaysVisible) return
        viewModelScope.launch {
            prefsRepo.setTopNavCategoryVisible(category, visible)
        }
        if (!visible && _activeCategory.value == category) {
            _activeCategory.value = LibraryCategory.ALBUMS
        }
    }

    fun resetTopNavDefaults() {
        viewModelScope.launch {
            prefsRepo.resetTopNavDefaults()
            showMessage("Navegación superior restaurada a valores predeterminados")
        }
    }

    fun resetAllPreferences() {
        viewModelScope.launch {
            prefsRepo.resetAllDefaults()
            showMessage("Configuración restablecida")
        }
    }

    fun clearCaches() {
        viewModelScope.launch {
            repo.clearCaches()
            showMessage("Caché de carátulas y paletas limpiada")
        }
    }

    fun getCacheSizeBytes(): Long = repo.getCacheSizeBytes()

    fun getTracksForAlbum(albumId: String): List<Track> {
        return com.example.playback.ContinuousPlaybackEngine.sortAlbumTracks(
            libraryUiState.value.tracks.filter { it.albumId == albumId }
        )
    }

    fun resolveTracksForPlaylist(playlist: Playlist): List<Track> {
        val byId = libraryUiState.value.tracks.associateBy { it.id }
        return playlist.trackIds.mapNotNull { byId[it] }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    override fun onCleared() {
        equalizer.release()
        super.onCleared()
    }

    companion object {
        data class DirectTrackPlaybackPlan(
            val selectedTrack: Track,
            val queueTracks: List<Track>,
            val startIndex: Int,
            val targetAlbumId: String?,
            val targetAlbumIndex: Int,
            val targetCategory: LibraryCategory = LibraryCategory.ALBUMS,
            val selectionOrigin: SelectionOrigin = SelectionOrigin.TRACK_DIRECT_SELECTION,
        )

        /**
         * Pure deterministic planner for direct song selection across all sections:
         * - Preserves Playlist / Favorites queue sequence when launched from PLAYLIST or FAVORITES.
         * - Loads the owning album's canonical sorted tracks (discNumber, trackNumber, title) when launched
         *   from GENERAL_SONGS, ALBUM_DETAIL, SEARCH, ARTIST, or FOLDER so track-to-track and album-to-album
         *   continuity works identically to the carousel.
         * - Always resolves exact startIndex of [selectedTrack] by unique track ID (never resets to 0).
         * - Resolves target album in [orderedAlbums] with safe fallback for unknown/missing album metadata.
         */
        fun resolveDirectTrackPlaybackPlan(
            selectedTrack: Track,
            contextTracks: List<Track>,
            context: TrackSelectionContext,
            allLibraryTracks: List<Track>,
            orderedAlbums: List<Album>,
        ): DirectTrackPlaybackPlan {
            val isSelectedPlayable = com.example.playback.ContinuousPlaybackEngine.isTrackPlayable(selectedTrack)

            val preserveContextOrder = context == TrackSelectionContext.PLAYLIST ||
                context == TrackSelectionContext.FAVORITES

            val rawQueue: List<Track> = if (preserveContextOrder) {
                val baseList = if (isSelectedPlayable) {
                    contextTracks.filter { com.example.playback.ContinuousPlaybackEngine.isTrackPlayable(it) }
                } else {
                    contextTracks
                }
                if (baseList.any { it.id == selectedTrack.id }) {
                    baseList
                } else {
                    listOf(selectedTrack)
                }
            } else {
                val matchingAlbumTracks = allLibraryTracks.filter { it.albumId == selectedTrack.albumId }
                val filteredAlbumTracks = if (isSelectedPlayable) {
                    matchingAlbumTracks.filter { com.example.playback.ContinuousPlaybackEngine.isTrackPlayable(it) }
                } else {
                    matchingAlbumTracks
                }
                val combined = if (filteredAlbumTracks.any { it.id == selectedTrack.id }) {
                    filteredAlbumTracks
                } else {
                    filteredAlbumTracks + selectedTrack
                }
                com.example.playback.ContinuousPlaybackEngine.sortAlbumTracks(combined)
            }

            val resolvedStartIndex = rawQueue.indexOfFirst { it.id == selectedTrack.id }.coerceAtLeast(0)

            // Resolve owning album in orderedAlbums, with fallback for incomplete/unknown album metadata
            val exactAlbumIdx = orderedAlbums.indexOfFirst { it.id == selectedTrack.albumId }
            val resolvedAlbumIdx = when {
                exactAlbumIdx >= 0 -> exactAlbumIdx
                selectedTrack.albumTitle.isNotBlank() -> {
                    val byTitle = orderedAlbums.indexOfFirst {
                        it.title.equals(selectedTrack.albumTitle, ignoreCase = true)
                    }
                    if (byTitle >= 0) byTitle else {
                        orderedAlbums.indexOfFirst {
                            it.title.equals("Álbum desconocido", ignoreCase = true) ||
                                it.id.startsWith("unknown_")
                        }.takeIf { it >= 0 } ?: 0
                    }
                }
                else -> orderedAlbums.indexOfFirst {
                    it.title.equals("Álbum desconocido", ignoreCase = true) ||
                        it.id.startsWith("unknown_")
                }.takeIf { it >= 0 } ?: 0
            }

            val resolvedAlbumId = orderedAlbums.getOrNull(resolvedAlbumIdx)?.id ?: selectedTrack.albumId.takeIf { it.isNotBlank() }

            return DirectTrackPlaybackPlan(
                selectedTrack = selectedTrack,
                queueTracks = rawQueue,
                startIndex = resolvedStartIndex,
                targetAlbumId = resolvedAlbumId,
                targetAlbumIndex = resolvedAlbumIdx.coerceIn(0, (orderedAlbums.size - 1).coerceAtLeast(0)),
            )
        }

        /**
         * Optimizes long-distance carousel jumps so opening an album far away from the current
         * carousel position does not scroll slowly across hundreds of covers:
         * - When distance <= [farJumpThreshold], returns null (animate directly to target).
         * - When distance > [farJumpThreshold], returns a nearby staging position (~1.5 slots before
         *   the target along the travel direction) so the UI snaps near the destination and finishes
         *   with a short, smooth 250–400ms centering & expansion animation.
         */
        fun computeSmartCarouselApproachStart(
            currentPosition: Float,
            targetPosition: Float,
            maxIndex: Int,
            farJumpThreshold: Float = 2.5f,
            approachOffset: Float = 1.5f,
        ): Float? {
            if (maxIndex <= 0) return null
            val clampedTarget = targetPosition.coerceIn(0f, maxIndex.toFloat())
            val delta = clampedTarget - currentPosition
            if (abs(delta) <= farJumpThreshold) return null
            return (clampedTarget - sign(delta) * approachOffset).coerceIn(0f, maxIndex.toFloat())
        }

        /**
         * Pure decision rule enforcing:
         * - Auto-play preference respected
         * - Continuity: selecting the currently playing album never restarts playback or resets position
         * - Deduplication: prevents duplicate engine triggers for the same transition
         * - Origin safety: direct song selection and playback-driven sync NEVER trigger album auto-play
         */
        fun shouldAutoPlayOnConfirmedSelection(
            confirmedAlbumId: String,
            currentlyPlayingAlbumId: String?,
            autoPlayEnabled: Boolean,
            lastTriggeredAlbumId: String?,
            origin: SelectionOrigin = SelectionOrigin.USER_GESTURE,
        ): Boolean {
            if (origin != SelectionOrigin.USER_GESTURE && origin != SelectionOrigin.USER_TAP) return false
            if (!autoPlayEnabled) return false
            if (confirmedAlbumId.isBlank()) return false
            if (confirmedAlbumId == currentlyPlayingAlbumId) return false
            if (confirmedAlbumId == lastTriggeredAlbumId) return false
            return true
        }

        fun buildAlbumsFromTracks(
            tracks: List<Track>,
            palettes: Map<String, AlbumColorPalette>,
            favAlbumIds: Set<String>,
        ): List<Album> {
            return tracks.groupBy { it.albumId }.map { (albumId, albumTracks) ->
                val sorted = com.example.playback.ContinuousPlaybackEngine.sortAlbumTracks(albumTracks)
                val first = sorted.first()
                val year = sorted.map { it.year }.filter { it > 0 }.maxOrNull() ?: 0
                val artwork = sorted.firstNotNullOfOrNull { it.artworkUri }
                val latestDate = sorted.maxOfOrNull { it.dateAddedSec } ?: 0L
                Album(
                    id = albumId,
                    title = first.albumTitle,
                    artist = first.albumArtist.ifBlank { first.artist },
                    year = year,
                    genre = first.genre,
                    dateAddedSec = latestDate,
                    artworkUri = artwork,
                    trackCount = sorted.size,
                    totalDurationMs = sorted.sumOf { it.durationMs },
                    palette = palettes[albumId] ?: AlbumColorPalette.Default,
                    isFavorite = albumId in favAlbumIds,
                    isDemo = first.isDemo,
                )
            }
        }

        fun sortAlbums(
            albums: List<Album>,
            criteria: SortCriteria,
            direction: SortDirection,
        ): List<Album> {
            val comparator: Comparator<Album> = when (criteria) {
                SortCriteria.ALBUM_NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                SortCriteria.ARTIST_NAME -> compareBy<Album, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
                    .thenBy { it.year }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                SortCriteria.YEAR -> compareBy<Album>({ if (it.year == 0) Int.MAX_VALUE else it.year })
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                SortCriteria.DATE_ADDED -> compareBy<Album>({ it.dateAddedSec })
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            }
            return if (direction == SortDirection.ASCENDING) {
                albums.sortedWith(comparator)
            } else {
                albums.sortedWith(comparator.reversed())
            }
        }

        private fun buildArtistsFromAlbums(albums: List<Album>, tracks: List<Track>): List<Artist> {
            val trackCountByArtist = tracks.groupingBy { it.albumArtist.ifBlank { it.artist } }.eachCount()
            return albums.groupBy { it.artist }.map { (artistName, artistAlbums) ->
                Artist(
                    name = artistName,
                    albumCount = artistAlbums.size,
                    trackCount = trackCountByArtist[artistName] ?: artistAlbums.sumOf { it.trackCount },
                    artworkUri = artistAlbums.firstNotNullOfOrNull { it.artworkUri },
                    albums = artistAlbums.sortedBy { it.year },
                )
            }.sortedBy { it.name.lowercase() }
        }

        fun factory(container: AureonAppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AureonViewModel(container) as T
                }
            }
    }
}
