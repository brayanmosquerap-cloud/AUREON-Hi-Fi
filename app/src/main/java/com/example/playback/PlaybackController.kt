package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.AudioMetadata
import com.example.model.PlaybackState
import com.example.model.RepeatMode
import com.example.model.SelectionOrigin
import com.example.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages a single persistent connection to AureonPlaybackService via Media3 MediaController.
 * Separates playbackPositionMs into its own StateFlow so carousel composables never recompose on time ticks.
 */
class PlaybackController(
    private val context: Context,
    private val onQueuePersisted: (List<String>) -> Unit = {},
) {
    private data class PendingPlayRequest(
        val tracks: List<Track>,
        val startIndex: Int,
        val shuffle: Boolean?,
        val origin: SelectionOrigin,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionPollingJob: Job? = null
    private var pendingPlayRequest: PendingPlayRequest? = null

    private var trackLookupById: Map<String, Track> = emptyMap()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    // Strictly isolated position stream to avoid recomposing the album carousel at 4Hz
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    val isAndroidAutoConnected: StateFlow<Boolean> = PlaybackEngineBridge.isAndroidAutoConnected
    val lastTransitionOrigin: StateFlow<SelectionOrigin> = PlaybackEngineBridge.lastTransitionOrigin

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromController()
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _playbackPositionMs.value = 0L
            syncFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromController()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromController()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromController()
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
            syncFromController()
        }

        override fun onPlayerError(error: PlaybackException) {
            // AureonContinuousPlayer handles bounded auto-skipping for missing/corrupted files;
            // only reflect terminal error messages from PlaybackEngineBridge here.
            syncFromController()
        }
    }

    init {
        scope.launch {
            PlaybackEngineBridge.audioSessionId.collect { sessionId ->
                _playbackState.update { it.copy(audioSessionId = sessionId) }
            }
        }
        scope.launch {
            PlaybackEngineBridge.decodedFormat.collect { decoded ->
                if (decoded != null) {
                    _playbackState.update { state ->
                        val base = state.currentTrack?.audioMetadata
                        state.copy(activeAudioFormat = mergeMetadata(base, decoded))
                    }
                }
            }
        }
        scope.launch {
            PlaybackEngineBridge.serviceErrorMessage.collect { msg ->
                if (msg != null) {
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false, playbackError = msg) }
                }
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, AureonPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    val pending = pendingPlayRequest
                    pendingPlayRequest = null
                    if (pending != null) {
                        playTracks(
                            tracks = pending.tracks,
                            startIndex = pending.startIndex,
                            shuffle = pending.shuffle,
                            origin = pending.origin,
                        )
                    } else {
                        syncFromController()
                        if (controller.isPlaying) startPositionPolling()
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun updateCatalogTracks(tracks: List<Track>) {
        trackLookupById = tracks.associateBy { it.id }
        syncFromController()
    }

    /**
     * Loads the full track list into Media3/ExoPlayer.
     * - [shuffle] == null preserves the user's current shuffle toggle (e.g. album carousel selection).
     * - [shuffle] == true/false explicitly enables or disables shuffle before loading items.
     */
    fun playTracks(
        tracks: List<Track>,
        startIndex: Int = 0,
        shuffle: Boolean? = null,
        origin: SelectionOrigin = SelectionOrigin.USER_TAP,
    ) {
        val playable = tracks.filter { ContinuousPlaybackEngine.isTrackPlayable(it) }
        if (playable.isEmpty()) {
            _playbackState.update {
                it.copy(
                    playbackError = "Estas pistas pertenecen al modo de demostración visual. Importa archivos de audio locales para reproducir."
                )
            }
            return
        }

        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = PendingPlayRequest(playable, startIndex, shuffle, origin)
            connect()
            return
        }

        val targetIdx = startIndex.coerceIn(0, playable.lastIndex)

        // Register in lookup immediately
        trackLookupById = trackLookupById + playable.associateBy { it.id }

        if (shuffle != null && controller.shuffleModeEnabled != shuffle) {
            controller.shuffleModeEnabled = shuffle
        }

        val mediaItems = playable.map { it.toMediaItem() }
        PlaybackEngineBridge.markPendingLocalOrigin(origin)
        PlaybackEngineBridge.updateServiceError(null)
        controller.setMediaItems(mediaItems, targetIdx, 0L)
        controller.prepare()
        controller.play()

        onQueuePersisted(playable.map { it.id })
        _playbackState.update { it.copy(playbackError = null) }
        syncFromController()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, controller.duration.coerceAtLeast(0L))
        _playbackPositionMs.value = clamped
        controller.seekTo(clamped)
    }

    /**
     * Advances to the next track inside the current album, or seamlessly to the first track
     * of the next album in the user's sorted library order via AureonContinuousPlayer.
     */
    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return
        PlaybackEngineBridge.markPendingLocalOrigin(SelectionOrigin.SKIP_NEXT)
        when {
            controller.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) -> {
                controller.seekToNextMediaItem()
            }
            controller.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT) -> {
                controller.seekToNext()
            }
        }
    }

    /**
     * Retreats immediately to the previous track inside the current album (or shuffle history),
     * or seamlessly to the last track of the previous album in the user's sorted library order.
     * Never traps the user by merely restarting the current track.
     */
    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return
        PlaybackEngineBridge.markPendingLocalOrigin(SelectionOrigin.SKIP_PREVIOUS)
        when {
            controller.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) -> {
                controller.seekToPreviousMediaItem()
            }
            controller.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS) -> {
                controller.seekToPrevious()
            }
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        syncFromController()
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromController()
    }

    fun addToQueue(tracks: List<Track>) {
        val controller = mediaController ?: return
        val playable = tracks.filter { ContinuousPlaybackEngine.isTrackPlayable(it) }
        if (playable.isEmpty()) return
        trackLookupById = trackLookupById + playable.associateBy { it.id }
        controller.addMediaItems(playable.map { it.toMediaItem() })
        if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
        }
        persistCurrentQueue(controller)
        syncFromController()
    }

    fun playNext(track: Track) {
        val controller = mediaController ?: return
        if (!ContinuousPlaybackEngine.isTrackPlayable(track)) return
        trackLookupById = trackLookupById + (track.id to track)
        val insertIndex = if (controller.mediaItemCount == 0) 0 else (controller.currentMediaItemIndex + 1)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
        }
        persistCurrentQueue(controller)
        syncFromController()
    }

    fun playQueueItemAt(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.prepare()
            controller.play()
            syncFromController()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (fromIndex in 0 until count && toIndex in 0 until count && fromIndex != toIndex) {
            controller.moveMediaItem(fromIndex, toIndex)
            persistCurrentQueue(controller)
            syncFromController()
        }
    }

    fun removeQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
            persistCurrentQueue(controller)
            syncFromController()
        }
    }

    fun clearQueue() {
        val controller = mediaController ?: return
        controller.stop()
        controller.clearMediaItems()
        _playbackPositionMs.value = 0L
        onQueuePersisted(emptyList())
        syncFromController()
    }

    fun restoreSavedQueueIfIdle(tracks: List<Track>) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount > 0 || tracks.isEmpty()) return
        val playable = tracks.filter { ContinuousPlaybackEngine.isTrackPlayable(it) }
        if (playable.isEmpty()) return
        trackLookupById = trackLookupById + playable.associateBy { it.id }
        PlaybackEngineBridge.markPendingLocalOrigin(SelectionOrigin.STATE_RESTORATION)
        controller.setMediaItems(playable.map { it.toMediaItem() }, 0, 0L)
        controller.prepare()
        syncFromController()
    }

    fun clearError() {
        PlaybackEngineBridge.updateServiceError(null)
        _playbackState.update { it.copy(playbackError = null) }
    }

    fun release() {
        stopPositionPolling()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun startPositionPolling() {
        if (positionPollingJob?.isActive == true) return
        positionPollingJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    _playbackPositionMs.value = controller.currentPosition.coerceAtLeast(0L)
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = null
    }

    private fun syncFromController() {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        val queueTracks = (0 until count).mapNotNull { idx ->
            val item = controller.getMediaItemAt(idx)
            trackLookupById[item.mediaId] ?: item.toFallbackTrack()
        }
        val currentIdx = controller.currentMediaItemIndex.takeIf { it in queueTracks.indices } ?: -1
        val currentTrack = queueTracks.getOrNull(currentIdx)
        val duration = controller.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L
        val repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        val mergedFormat = mergeMetadata(currentTrack?.audioMetadata, PlaybackEngineBridge.decodedFormat.value)

        _playbackState.update { prev ->
            prev.copy(
                playingAlbumId = currentTrack?.albumId,
                currentTrackId = currentTrack?.id,
                currentTrack = currentTrack,
                queue = queueTracks,
                currentQueueIndex = currentIdx,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                durationMs = duration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeatMode,
                activeAudioFormat = mergedFormat,
                audioSessionId = PlaybackEngineBridge.audioSessionId.value,
            )
        }
        _playbackPositionMs.value = controller.currentPosition.coerceAtLeast(0L)
    }

    private fun persistCurrentQueue(controller: MediaController) {
        val ids = (0 until controller.mediaItemCount).map { controller.getMediaItemAt(it).mediaId }
        onQueuePersisted(ids)
    }

    private fun Track.toMediaItem(): MediaItem = AureonMediaLibraryTree.buildTrackItem(this)

    private fun MediaItem.toFallbackTrack(): Track {
        val md = mediaMetadata
        val extraAlbumId = md.extras?.getString(AureonMediaLibraryTree.EXTRA_ALBUM_ID)
        return Track(
            id = mediaId,
            contentUri = localConfiguration?.uri?.toString().orEmpty(),
            title = md.title?.toString() ?: "Pista local",
            artist = md.artist?.toString() ?: "Artista desconocido",
            albumArtist = md.albumArtist?.toString() ?: md.artist?.toString() ?: "Artista desconocido",
            albumId = extraAlbumId?.takeIf { it.isNotBlank() } ?: "unknown_${md.albumTitle?.toString().orEmpty()}",
            albumTitle = md.albumTitle?.toString() ?: "Álbum desconocido",
            trackNumber = md.trackNumber ?: 0,
            discNumber = md.discNumber ?: 1,
            year = md.recordingYear ?: 0,
            genre = md.genre?.toString() ?: "Sin género",
            durationMs = 0L,
            dateAddedSec = 0L,
            fileName = md.title?.toString() ?: "Pista",
            folderPath = "",
            artworkUri = md.artworkUri?.toString(),
        )
    }

    private fun mergeMetadata(fileMeta: AudioMetadata?, decodedMeta: AudioMetadata?): AudioMetadata? {
        if (fileMeta == null && decodedMeta == null) return null
        return AudioMetadata(
            formatLabel = fileMeta?.formatLabel ?: decodedMeta?.formatLabel,
            codec = decodedMeta?.codec ?: fileMeta?.codec,
            sampleRateHz = decodedMeta?.sampleRateHz ?: fileMeta?.sampleRateHz,
            bitDepth = decodedMeta?.bitDepth ?: fileMeta?.bitDepth,
            bitrateBps = fileMeta?.bitrateBps ?: decodedMeta?.bitrateBps,
            channelCount = decodedMeta?.channelCount ?: fileMeta?.channelCount,
            fileSizeBytes = fileMeta?.fileSizeBytes,
            mimeType = fileMeta?.mimeType ?: decodedMeta?.mimeType,
        )
    }
}
