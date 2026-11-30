package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.example.AureonApplication
import com.example.MainActivity
import com.example.model.AudioMetadata
import com.example.model.SelectionOrigin
import com.example.repository.MusicLibraryRepository
import com.example.settings.UserPreferencesRepository
import com.example.utilities.Formatters
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.concurrent.atomic.AtomicReference

/**
 * In-process bridge exposing genuine ExoPlayer audioSessionId, decoded stream Format,
 * live Android Auto connection status, playback transition origins, and service-level playback errors.
 */
object PlaybackEngineBridge {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _decodedFormat = MutableStateFlow<AudioMetadata?>(null)
    val decodedFormat: StateFlow<AudioMetadata?> = _decodedFormat.asStateFlow()

    private val _isAndroidAutoConnected = MutableStateFlow(false)
    val isAndroidAutoConnected: StateFlow<Boolean> = _isAndroidAutoConnected.asStateFlow()

    private val _lastTransitionOrigin = MutableStateFlow(SelectionOrigin.STATE_RESTORATION)
    val lastTransitionOrigin: StateFlow<SelectionOrigin> = _lastTransitionOrigin.asStateFlow()

    private val _serviceErrorMessage = MutableStateFlow<String?>(null)
    val serviceErrorMessage: StateFlow<String?> = _serviceErrorMessage.asStateFlow()

    private val pendingLocalOrigin = AtomicReference<SelectionOrigin?>(null)

    internal fun updateAudioSessionId(sessionId: Int) {
        if (sessionId > 0) _audioSessionId.value = sessionId
    }

    internal fun updateDecodedFormat(metadata: AudioMetadata?) {
        _decodedFormat.value = metadata
    }

    internal fun updateAndroidAutoConnected(connected: Boolean) {
        _isAndroidAutoConnected.value = connected
    }

    internal fun markPendingLocalOrigin(origin: SelectionOrigin) {
        pendingLocalOrigin.set(origin)
    }

    internal fun consumePendingLocalOriginOrExternal(): SelectionOrigin {
        val pending = pendingLocalOrigin.getAndSet(null)
        if (pending != null) return pending
        return if (_isAndroidAutoConnected.value) {
            SelectionOrigin.ANDROID_AUTO
        } else {
            SelectionOrigin.EXTERNAL_MEDIA_CONTROL
        }
    }

    internal fun recordTransitionOrigin(origin: SelectionOrigin) {
        _lastTransitionOrigin.value = origin
    }

    internal fun updateServiceError(message: String?) {
        _serviceErrorMessage.value = message
    }
}

/**
 * Unified Media3 MediaLibraryService powering:
 * - Local phone, tablet, and native Android car UI via MediaController
 * - Official Android Auto (USB & Wireless) browse, voice search, steering wheel controls,
 *   and background playback resumption even when MainActivity is closed or screen is off.
 * - Centralized continuous track & album navigation via AureonContinuousPlayer.
 */
class AureonPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private var continuousPlayer: AureonContinuousPlayer? = null
    private val continuousEngine = ContinuousPlaybackEngine()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val connectedAutoPackages = Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    private var latestSnapshot: AureonMediaLibraryTree.LibrarySnapshot =
        AureonMediaLibraryTree.LibrarySnapshot(emptyList(), emptyList(), emptyList(), emptyList(), emptySet())

    private val libraryRepository: MusicLibraryRepository
        get() = (application as AureonApplication).container.libraryRepository

    private val preferencesRepository: UserPreferencesRepository
        get() = (application as AureonApplication).container.preferencesRepository

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true) // Auto-pauses when headphones/Bluetooth disconnect
            .setWakeMode(C.WAKE_MODE_LOCAL)    // Keeps audio running smoothly with screen off
            .build()

        PlaybackEngineBridge.updateAudioSessionId(exoPlayer.audioSessionId)

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlaybackEngineBridge.updateAudioSessionId(audioSessionId)
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioFormat = extractSelectedAudioFormat(tracks)
                PlaybackEngineBridge.updateDecodedFormat(audioFormat)
            }
        })

        val wrappedPlayer = AureonContinuousPlayer(
            exoPlayer = exoPlayer,
            engine = continuousEngine,
            resolveTrackById = { id -> latestSnapshot.tracksById[id] },
            onQueueChanged = { ids ->
                serviceScope.launch {
                    runCatching { libraryRepository.savePlaybackQueue(ids) }
                }
            },
            onErrorMessage = { msg ->
                PlaybackEngineBridge.updateServiceError(msg)
            },
        )

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, wrappedPlayer, AureonLibrarySessionCallback())
            .setSessionActivity(sessionActivityIntent)
            .build()
        player = exoPlayer
        continuousPlayer = wrappedPlayer

        observeLocalLibraryForCarBrowse()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        connectedAutoPackages.clear()
        PlaybackEngineBridge.updateAndroidAutoConnected(false)
        mediaLibrarySession?.run {
            player?.release()
            release()
            mediaLibrarySession = null
        }
        continuousPlayer = null
        player = null
        super.onDestroy()
    }

    private fun observeLocalLibraryForCarBrowse() {
        serviceScope.launch {
            val sortPrefsFlow = preferencesRepository.preferencesFlow
                .map { it.sortCriteria to it.sortDirection }
                .distinctUntilChanged()

            combine(
                libraryRepository.tracksFlow,
                libraryRepository.playlistsFlow,
                libraryRepository.favoriteAlbumIds,
                sortPrefsFlow,
            ) { tracks, playlists, favAlbumIds, (sortCriteria, sortDirection) ->
                AureonMediaLibraryTree.LibrarySnapshot.fromRaw(
                    tracks = tracks,
                    playlists = playlists,
                    favoriteAlbumIds = favAlbumIds,
                    sortCriteria = sortCriteria,
                    sortDirection = sortDirection,
                )
            }.collect { snapshot ->
                latestSnapshot = snapshot
                withContext(Dispatchers.Main.immediate) {
                    continuousPlayer?.updateLibraryOrder(
                        orderedAlbums = snapshot.albums,
                        playableTracks = snapshot.playableTracks,
                    )
                }
                val session = mediaLibrarySession ?: return@collect
                session.notifyChildrenChanged(AureonMediaLibraryTree.ROOT_ID, 5, null)
                session.notifyChildrenChanged(AureonMediaLibraryTree.ALBUMS_ID, snapshot.albums.size, null)
                session.notifyChildrenChanged(AureonMediaLibraryTree.SONGS_ID, snapshot.playableTracks.size, null)
                session.notifyChildrenChanged(AureonMediaLibraryTree.ARTISTS_ID, snapshot.artists.size, null)
                session.notifyChildrenChanged(AureonMediaLibraryTree.PLAYLISTS_ID, snapshot.playlists.size, null)
                val favCount = snapshot.albums.count { it.isFavorite } + snapshot.playableTracks.count { it.isFavorite }
                session.notifyChildrenChanged(AureonMediaLibraryTree.FAVORITES_ID, favCount, null)
            }
        }
    }

    private suspend fun ensureSnapshotLoaded(): AureonMediaLibraryTree.LibrarySnapshot {
        val current = latestSnapshot
        if (current.playableTracks.isNotEmpty()) return current
        val tracks = runCatching { libraryRepository.tracksFlow.first() }.getOrDefault(emptyList())
        val playlists = runCatching { libraryRepository.playlistsFlow.first() }.getOrDefault(emptyList())
        val favAlbums = runCatching { libraryRepository.favoriteAlbumIds.first() }.getOrDefault(emptySet())
        val prefs = runCatching { preferencesRepository.preferencesFlow.first() }.getOrNull()
        return AureonMediaLibraryTree.LibrarySnapshot.fromRaw(
            tracks = tracks,
            playlists = playlists,
            favoriteAlbumIds = favAlbums,
            sortCriteria = prefs?.sortCriteria ?: com.example.model.SortCriteria.YEAR,
            sortDirection = prefs?.sortDirection ?: com.example.model.SortDirection.ASCENDING,
        ).also { snapshot ->
            latestSnapshot = snapshot
            withContext(Dispatchers.Main.immediate) {
                continuousPlayer?.updateLibraryOrder(snapshot.albums, snapshot.playableTracks)
            }
        }
    }

    private fun isAndroidAutoController(controller: MediaSession.ControllerInfo): Boolean {
        val pkg = controller.packageName
        return pkg == "com.google.android.projection.gearhead" ||
            pkg == "com.google.android.gms.car" ||
            pkg.startsWith("com.android.car.media")
    }

    @OptIn(UnstableApi::class)
    private inner class AureonLibrarySessionCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            if (isAndroidAutoController(controller)) {
                connectedAutoPackages.add(controller.packageName)
                PlaybackEngineBridge.updateAndroidAutoConnected(true)
            }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
        }

        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ) {
            if (connectedAutoPackages.remove(controller.packageName)) {
                PlaybackEngineBridge.updateAndroidAutoConnected(connectedAutoPackages.isNotEmpty())
            }
            super.onDisconnected(session, controller)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootParams = LibraryParams.Builder()
                .setExtras(AureonMediaLibraryTree.buildRootParamsExtras())
                .build()
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            future.set(LibraryResult.ofItem(AureonMediaLibraryTree.buildRootMediaItem(), rootParams))
            return future
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                try {
                    val snapshot = ensureSnapshotLoaded()
                    val allChildren = AureonMediaLibraryTree.getChildren(snapshot, parentId)
                    val paged = AureonMediaLibraryTree.paginate(allChildren, page, pageSize)
                    future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
                } catch (_: Exception) {
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch {
                val snapshot = ensureSnapshotLoaded()
                val item = AureonMediaLibraryTree.getItem(snapshot, mediaId)
                if (item != null) {
                    future.set(LibraryResult.ofItem(item, null))
                } else {
                    future.set(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
                }
            }
            return future
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            val future = SettableFuture.create<LibraryResult<Void>>()
            serviceScope.launch {
                val snapshot = ensureSnapshotLoaded()
                val matches = AureonMediaLibraryTree.searchPlayableTracks(snapshot, query)
                session.notifySearchResultChanged(browser, query, matches.size, params)
                future.set(LibraryResult.ofVoid())
            }
            return future
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val snapshot = ensureSnapshotLoaded()
                val matches = AureonMediaLibraryTree.searchPlayableTracks(snapshot, query)
                    .map { AureonMediaLibraryTree.buildTrackItem(it) }
                val paged = AureonMediaLibraryTree.paginate(matches, page, pageSize)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
            }
            return future
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val future = SettableFuture.create<MutableList<MediaItem>>()
            serviceScope.launch {
                val snapshot = ensureSnapshotLoaded()
                val resolved = mutableListOf<MediaItem>()
                for (item in mediaItems) {
                    if (item.localConfiguration?.uri != null) {
                        resolved.add(item)
                        continue
                    }
                    val query = item.requestMetadata.searchQuery
                    if (!query.isNullOrBlank()) {
                        val matches = AureonMediaLibraryTree.searchPlayableTracks(snapshot, query)
                        matches.forEach { resolved.add(AureonMediaLibraryTree.buildTrackItem(it)) }
                    } else if (item.mediaId.isNotBlank()) {
                        val (tracks, _) = AureonMediaLibraryTree.resolveTracksForMediaId(snapshot, item.mediaId)
                        tracks.forEach { resolved.add(AureonMediaLibraryTree.buildTrackItem(it)) }
                    }
                }
                future.set(resolved)
            }
            return future
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                val snapshot = ensureSnapshotLoaded()
                // If local app already provided fully resolved playable URIs, pass directly with zero delay
                if (mediaItems.isNotEmpty() && mediaItems.all { it.localConfiguration?.uri != null }) {
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(
                            mediaItems,
                            startIndex.coerceIn(0, mediaItems.lastIndex),
                            startPositionMs,
                        )
                    )
                    return@launch
                }

                // Single item from Android Auto / voice search: expand to full album/playlist/search queue
                val first = mediaItems.firstOrNull()
                if (mediaItems.size == 1 && first != null) {
                    val query = first.requestMetadata.searchQuery
                    if (!query.isNullOrBlank()) {
                        val matches = AureonMediaLibraryTree.searchPlayableTracks(snapshot, query)
                            .map { AureonMediaLibraryTree.buildTrackItem(it) }
                        future.set(MediaSession.MediaItemsWithStartPosition(matches, 0, 0L))
                        return@launch
                    }
                    if (first.mediaId.isNotBlank()) {
                        val (tracks, resolvedIdx) = AureonMediaLibraryTree.resolveTracksForMediaId(
                            snapshot,
                            first.mediaId,
                        )
                        val items = tracks.map { AureonMediaLibraryTree.buildTrackItem(it) }
                        val safeIdx = if (items.isNotEmpty()) resolvedIdx.coerceIn(0, items.lastIndex) else 0
                        future.set(MediaSession.MediaItemsWithStartPosition(items, safeIdx, 0L))
                        return@launch
                    }
                }

                // Multi-item resolution fallback
                val resolved = mediaItems.flatMap { item ->
                    if (item.localConfiguration?.uri != null) {
                        listOf(item)
                    } else {
                        val track = snapshot.tracksById[item.mediaId]
                        if (track != null) listOf(AureonMediaLibraryTree.buildTrackItem(track)) else emptyList()
                    }
                }
                val safeStart = if (resolved.isNotEmpty()) startIndex.coerceIn(0, resolved.lastIndex) else 0
                future.set(MediaSession.MediaItemsWithStartPosition(resolved, safeStart, startPositionMs))
            }
            return future
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                val snapshot = ensureSnapshotLoaded()
                val savedIds = runCatching { libraryRepository.getSavedQueueTrackIds() }.getOrDefault(emptyList())
                val restoredTracks = savedIds.mapNotNull { snapshot.tracksById[it] }
                val finalTracks = restoredTracks.ifEmpty { snapshot.playableTracks.take(40) }
                val items = finalTracks.map { AureonMediaLibraryTree.buildTrackItem(it) }
                future.set(MediaSession.MediaItemsWithStartPosition(items, 0, 0L))
            }
            return future
        }
    }

    @OptIn(UnstableApi::class)
    private fun extractSelectedAudioFormat(tracks: Tracks): AudioMetadata? {
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO && group.isSelected) {
                for (i in 0 until group.length) {
                    if (group.isTrackSelected(i)) {
                        val format: Format = group.getTrackFormat(i)
                        val sampleRate = format.sampleRate.takeIf { it != Format.NO_VALUE && it > 0 }
                        val channels = format.channelCount.takeIf { it != Format.NO_VALUE && it > 0 }
                        val bitrate = format.bitrate.takeIf { it != Format.NO_VALUE && it > 0 }
                        val bitDepth = when (format.pcmEncoding) {
                            C.ENCODING_PCM_8BIT -> 8
                            C.ENCODING_PCM_16BIT -> 16
                            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
                            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
                            else -> null
                        }
                        val mime = format.sampleMimeType ?: format.containerMimeType
                        return AudioMetadata(
                            formatLabel = Formatters.inferFormatLabelFromMimeOrName(mime, null),
                            codec = format.codecs ?: mime,
                            sampleRateHz = sampleRate,
                            bitDepth = bitDepth,
                            bitrateBps = bitrate,
                            channelCount = channels,
                            mimeType = mime,
                        )
                    }
                }
            }
        }
        return null
    }
}
