package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import com.example.model.Album
import com.example.model.RepeatMode
import com.example.model.SelectionOrigin
import com.example.model.Track
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Media3 ForwardingPlayer wrapping ExoPlayer inside AureonPlaybackService.
 *
 * Ensures ALL playback clients — local UI (phone/tablet/native car), Android Auto,
 * steering-wheel controls, Bluetooth devices, and Android system notifications — share
 * the exact same continuous track & album navigation engine:
 * - Loads full sorted albums with real URIs & metadata
 * - Advances and retreats across tracks AND across album boundaries respecting active sort order
 * - Never traps Previous by merely restarting the current track
 * - Automatically continues to the next album when an album finishes naturally
 * - Supports Repeat OFF / Repeat Album (ALL) / Repeat Track (ONE, with manual skip still working)
 * - Supports non-repeating Shuffle with history traversal and zero-glitch mid-song reordering
 * - Safely skips missing/damaged files with bounded retry protection
 */
@OptIn(UnstableApi::class)
class AureonContinuousPlayer(
    private val exoPlayer: ExoPlayer,
    private val engine: ContinuousPlaybackEngine,
    private val resolveTrackById: (String) -> Track?,
    private val onQueueChanged: (List<String>) -> Unit,
    private val onErrorMessage: (String?) -> Unit,
) : ForwardingPlayer(exoPlayer) {

    private val registeredListeners = CopyOnWriteArrayList<Player.Listener>()
    private var isInternalMutation = false

    private val internalListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (isInternalMutation) return
            when (playbackState) {
                Player.STATE_READY -> {
                    engine.markPlaybackHealthy()
                    onErrorMessage(null)
                }

                Player.STATE_ENDED -> {
                    val cmd = engine.resolveNaturalAlbumEnd()
                    executeCommand(cmd, wasNaturalEnd = true)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                engine.markPlaybackHealthy()
                onErrorMessage(null)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isInternalMutation) return
            val idx = exoPlayer.currentMediaItemIndex
            val id = mediaItem?.mediaId

            when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> {
                    PlaybackEngineBridge.recordTransitionOrigin(SelectionOrigin.TRACK_AUTO_ADVANCE)
                    engine.onActiveTrackChanged(idx, id, recordInHistory = true)
                    notifyAvailableCommandsChanged()
                }

                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> {
                    if (engine.repeatMode == RepeatMode.ALL && engine.shuffleEnabled) {
                        val reorder = engine.resolveNaturalAlbumRepeatShuffle(id)
                        if (reorder != null) {
                            applyReorderWithoutInterruptingAudio(reorder)
                        }
                    } else {
                        engine.onActiveTrackChanged(idx, id, recordInHistory = false)
                    }
                    notifyAvailableCommandsChanged()
                }

                else -> {
                    engine.onActiveTrackChanged(idx, id, recordInHistory = true)
                    notifyAvailableCommandsChanged()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (isInternalMutation) return
            val failedId = exoPlayer.currentMediaItem?.mediaId
            val cmd = engine.resolvePlaybackError(failedId)
            when (cmd) {
                is ContinuousPlaybackEngine.NavigationCommand.StopAtLibraryEnd,
                is ContinuousPlaybackEngine.NavigationCommand.BoundaryReached -> {
                    val readableMessage = when (error.errorCode) {
                        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                            "El archivo de audio ya no se encuentra disponible en el dispositivo."
                        PlaybackException.ERROR_CODE_DECODING_FAILED,
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                            "Formato de audio no compatible o archivo dañado."
                        else ->
                            "No se pudo reproducir la pista (${error.localizedMessage ?: "error de reproducción"})."
                    }
                    onErrorMessage(readableMessage)
                }

                else -> {
                    // Safely skip broken/missing file and continue playback
                    executeCommand(cmd, wasNaturalEnd = false)
                }
            }
        }
    }

    init {
        exoPlayer.addListener(internalListener)
    }

    fun updateLibraryOrder(orderedAlbums: List<Album>, playableTracks: List<Track>) {
        engine.updateLibrary(orderedAlbums, playableTracks)
        notifyAvailableCommandsChanged()
    }

    override fun addListener(listener: Player.Listener) {
        registeredListeners.addIfAbsent(listener)
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        registeredListeners.remove(listener)
        super.removeListener(listener)
    }

    override fun setMediaItem(mediaItem: MediaItem) {
        setMediaItems(listOf(mediaItem), /* startIndex = */ 0, /* startPositionMs = */ 0L)
    }

    override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) {
        setMediaItems(listOf(mediaItem), /* startIndex = */ 0, if (resetPosition) 0L else exoPlayer.currentPosition)
    }

    override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) {
        setMediaItems(listOf(mediaItem), /* startIndex = */ 0, startPositionMs)
    }

    override fun setMediaItems(mediaItems: MutableList<MediaItem>) {
        setMediaItems(mediaItems, /* resetPosition = */ true)
    }

    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
        setMediaItems(mediaItems, /* startIndex = */ 0, if (resetPosition) 0L else exoPlayer.currentPosition)
    }

    override fun setMediaItems(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ) {
        if (mediaItems.isEmpty()) {
            isInternalMutation = true
            try {
                engine.loadQueue(emptyList(), 0)
                super.setMediaItems(emptyList(), 0, 0L)
            } finally {
                isInternalMutation = false
            }
            notifyAvailableCommandsChanged()
            return
        }

        val origin = PlaybackEngineBridge.consumePendingLocalOriginOrExternal()
        PlaybackEngineBridge.recordTransitionOrigin(origin)

        val resolvedTracks = mediaItems.map { item ->
            resolveTrackById(item.mediaId) ?: item.toFallbackTrack()
        }
        val safeStart = startIndex.coerceIn(0, resolvedTracks.lastIndex)

        val plan = engine.loadQueue(
            tracks = resolvedTracks,
            startIndex = safeStart,
            origin = origin,
            keepStartTrackFirstWhenShuffled = safeStart > 0 || origin == SelectionOrigin.TRACK_DIRECT_SELECTION,
        )

        val itemsById = mediaItems.associateBy { it.mediaId }
        val finalMediaItems = plan.tracks.map { track ->
            itemsById[track.id] ?: AureonMediaLibraryTree.buildTrackItem(track)
        }

        isInternalMutation = true
        try {
            super.setMediaItems(finalMediaItems, plan.startIndex, startPositionMs)
            syncExoShuffleOrder()
        } finally {
            isInternalMutation = false
        }

        onQueueChanged(plan.tracks.map { it.id })
        notifyAvailableCommandsChanged()
    }

    override fun addMediaItems(mediaItems: List<MediaItem>) {
        super.addMediaItems(mediaItems)
        syncEngineFromExoTimeline()
    }

    override fun addMediaItem(index: Int, mediaItem: MediaItem) {
        super.addMediaItem(index, mediaItem)
        syncEngineFromExoTimeline()
    }

    override fun moveMediaItem(currentIndex: Int, newIndex: Int) {
        super.moveMediaItem(currentIndex, newIndex)
        syncEngineFromExoTimeline()
    }

    override fun removeMediaItem(index: Int) {
        super.removeMediaItem(index)
        syncEngineFromExoTimeline()
    }

    override fun clearMediaItems() {
        super.clearMediaItems()
        engine.loadQueue(emptyList(), 0)
        notifyAvailableCommandsChanged()
    }

    override fun setRepeatMode(repeatMode: Int) {
        engine.updateRepeatMode(repeatMode.toDomainRepeatMode())
        super.setRepeatMode(repeatMode)
        notifyAvailableCommandsChanged()
    }

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        val reorder = engine.updateShuffleEnabled(shuffleModeEnabled)
        isInternalMutation = true
        try {
            if (reorder != null) {
                applyReorderWithoutInterruptingAudio(reorder)
            }
            super.setShuffleModeEnabled(shuffleModeEnabled)
            syncExoShuffleOrder()
        } finally {
            isInternalMutation = false
        }
        onQueueChanged(engine.currentQueue.map { it.id })
        notifyAvailableCommandsChanged()
    }

    override fun seekToNext() {
        handleManualSkipNext()
    }

    override fun seekToNextMediaItem() {
        handleManualSkipNext()
    }

    override fun seekToPrevious() {
        handleManualSkipPrevious()
    }

    override fun seekToPreviousMediaItem() {
        handleManualSkipPrevious()
    }

    override fun hasNextMediaItem(): Boolean = engine.canSkipNext()

    override fun hasPreviousMediaItem(): Boolean = engine.canSkipPrevious()

    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        if (exoPlayer.mediaItemCount == 0) return base
        val builder = base.buildUpon()
        if (engine.canSkipNext()) {
            builder.add(COMMAND_SEEK_TO_NEXT)
            builder.add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        }
        if (engine.canSkipPrevious()) {
            builder.add(COMMAND_SEEK_TO_PREVIOUS)
            builder.add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        }
        return builder.build()
    }

    override fun isCommandAvailable(command: Int): Boolean {
        return when (command) {
            COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ->
                engine.canSkipNext() || super.isCommandAvailable(command)
            COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ->
                engine.canSkipPrevious() || super.isCommandAvailable(command)
            else -> super.isCommandAvailable(command)
        }
    }

    private fun handleManualSkipNext() {
        val origin = PlaybackEngineBridge.consumePendingLocalOriginOrExternal()
        val cmd = engine.resolveManualNext(origin = origin)
        executeCommand(cmd, wasNaturalEnd = false)
    }

    private fun handleManualSkipPrevious() {
        val origin = PlaybackEngineBridge.consumePendingLocalOriginOrExternal()
        val cmd = engine.resolveManualPrevious(origin = origin)
        executeCommand(cmd, wasNaturalEnd = false)
    }

    private fun executeCommand(
        command: ContinuousPlaybackEngine.NavigationCommand,
        wasNaturalEnd: Boolean,
    ) {
        when (command) {
            is ContinuousPlaybackEngine.NavigationCommand.SeekInCurrentQueue -> {
                PlaybackEngineBridge.recordTransitionOrigin(command.origin)
                isInternalMutation = true
                try {
                    val shouldResume = wasNaturalEnd || exoPlayer.playWhenReady || exoPlayer.isPlaying
                    exoPlayer.seekTo(command.targetIndex, 0L)
                    if (exoPlayer.playbackState == Player.STATE_IDLE || exoPlayer.playbackState == Player.STATE_ENDED) {
                        exoPlayer.prepare()
                    }
                    if (shouldResume) {
                        exoPlayer.play()
                    }
                } finally {
                    isInternalMutation = false
                }
                notifyAvailableCommandsChanged()
            }

            is ContinuousPlaybackEngine.NavigationCommand.LoadAlbumQueue -> {
                PlaybackEngineBridge.recordTransitionOrigin(command.origin)
                val items = command.tracks.map { AureonMediaLibraryTree.buildTrackItem(it) }
                isInternalMutation = true
                try {
                    exoPlayer.setMediaItems(items, command.startIndex, 0L)
                    syncExoShuffleOrder()
                    exoPlayer.prepare()
                    if (command.playImmediately) {
                        exoPlayer.play()
                    }
                } finally {
                    isInternalMutation = false
                }
                onQueueChanged(command.tracks.map { it.id })
                notifyAvailableCommandsChanged()
            }

            is ContinuousPlaybackEngine.NavigationCommand.ReorderCurrentQueue -> {
                isInternalMutation = true
                try {
                    applyReorderWithoutInterruptingAudio(command)
                    syncExoShuffleOrder()
                } finally {
                    isInternalMutation = false
                }
                onQueueChanged(command.newOrder.map { it.id })
                notifyAvailableCommandsChanged()
            }

            ContinuousPlaybackEngine.NavigationCommand.StopAtLibraryEnd -> {
                isInternalMutation = true
                try {
                    exoPlayer.pause()
                } finally {
                    isInternalMutation = false
                }
                notifyAvailableCommandsChanged()
            }

            ContinuousPlaybackEngine.NavigationCommand.BoundaryReached -> {
                notifyAvailableCommandsChanged()
            }
        }
    }

    /**
     * Reorders ExoPlayer's live timeline to match [reorder.newOrder] using moveMediaItem,
     * keeping the currently playing audio stream running smoothly with zero interruption.
     */
    private fun applyReorderWithoutInterruptingAudio(
        reorder: ContinuousPlaybackEngine.NavigationCommand.ReorderCurrentQueue,
    ) {
        val count = exoPlayer.mediaItemCount
        if (count <= 1 || reorder.newOrder.size != count) return

        val currentIds = (0 until count).map { exoPlayer.getMediaItemAt(it).mediaId }.toMutableList()
        val targetIds = reorder.newOrder.map { it.id }

        for (targetIdx in targetIds.indices) {
            val desiredId = targetIds[targetIdx]
            var foundIdx = -1
            for (scan in targetIdx until currentIds.size) {
                if (currentIds[scan] == desiredId) {
                    foundIdx = scan
                    break
                }
            }
            if (foundIdx >= 0 && foundIdx != targetIdx) {
                exoPlayer.moveMediaItem(foundIdx, targetIdx)
                val moved = currentIds.removeAt(foundIdx)
                currentIds.add(targetIdx, moved)
            }
        }
    }

    /**
     * Keeps ExoPlayer's internal shuffle traversal strictly linear over our already-shuffled
     * queue so tracks play gaplessly without duplicates and match our history stack 1-to-1.
     */
    private fun syncExoShuffleOrder() {
        if (exoPlayer.mediaItemCount > 0) {
            exoPlayer.setShuffleOrder(ShuffleOrder.UnshuffledShuffleOrder(exoPlayer.mediaItemCount))
        }
    }

    private fun syncEngineFromExoTimeline() {
        val count = exoPlayer.mediaItemCount
        val tracks = (0 until count).map { idx ->
            val item = exoPlayer.getMediaItemAt(idx)
            resolveTrackById(item.mediaId) ?: item.toFallbackTrack()
        }
        val currentIdx = exoPlayer.currentMediaItemIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        engine.syncExternalQueueOrder(tracks, currentIdx)
        syncExoShuffleOrder()
        onQueueChanged(tracks.map { it.id })
        notifyAvailableCommandsChanged()
    }

    private fun notifyAvailableCommandsChanged() {
        val commands = availableCommands
        registeredListeners.forEach { listener ->
            runCatching { listener.onAvailableCommandsChanged(commands) }
        }
    }

    private fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        else -> RepeatMode.OFF
    }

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
}
