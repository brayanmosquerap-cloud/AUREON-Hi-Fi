package com.example.playback

import com.example.model.Album
import com.example.model.RepeatMode
import com.example.model.SelectionOrigin
import com.example.model.Track
import kotlin.random.Random

/**
 * Centralized, deterministic continuous playback state machine shared across all AUREON Hi-Fi
 * clients (phone, tablet, native Android car, Android Auto, steering wheel, Bluetooth, notifications).
 *
 * Responsibilities:
 * - Canonical album track ordering: 1) discNumber, 2) trackNumber, 3) title / fileName fallback
 * - Continuous cross-track & cross-album navigation respecting the user's active library sort order
 * - Full RepeatMode semantics:
 *   - OFF: continue across tracks and albums; stop cleanly at end of last album
 *   - ALL (Repetir álbum): loop current album on completion (fresh shuffle pass if shuffle ON)
 *   - ONE (Repetir canción): repeat current track on natural end while manual Next/Previous still advance
 * - Non-repeating album Shuffle with playback history stack so Previous returns to prior played tracks
 * - Bounded error skipping for deleted/damaged audio files preventing infinite loops
 */
class ContinuousPlaybackEngine(
    private val random: Random = Random.Default,
) {

    data class HistoryEntry(
        val albumId: String,
        val trackId: String,
    )

    data class LoadedQueuePlan(
        val tracks: List<Track>,
        val startIndex: Int,
        val albumId: String?,
    )

    sealed interface NavigationCommand {
        /** Seek directly to another item already loaded in ExoPlayer's active timeline. */
        data class SeekInCurrentQueue(
            val targetIndex: Int,
            val track: Track,
            val origin: SelectionOrigin,
        ) : NavigationCommand

        /** Replace ExoPlayer's queue with the complete sorted/shuffled track list of target album. */
        data class LoadAlbumQueue(
            val albumId: String,
            val tracks: List<Track>,
            val startIndex: Int,
            val origin: SelectionOrigin,
            val playImmediately: Boolean = true,
        ) : NavigationCommand

        /** Reorder ExoPlayer's active queue around the playing track (zero audio interruption). */
        data class ReorderCurrentQueue(
            val newOrder: List<Track>,
            val currentTrackNewIndex: Int,
        ) : NavigationCommand

        /** Natural completion reached the final track of the final album with RepeatMode.OFF. */
        data object StopAtLibraryEnd : NavigationCommand

        /** Library boundary reached safely without error or crash. */
        data object BoundaryReached : NavigationCommand
    }

    private var orderedAlbumIds: List<String> = emptyList()
    private var tracksByAlbumId: Map<String, List<Track>> = emptyMap()

    private var activeQueue: List<Track> = emptyList()
    private var activeIndex: Int = -1
    private var activeAlbumId: String? = null
    private var isSingleAlbumQueue: Boolean = true

    var repeatMode: RepeatMode = RepeatMode.OFF
        private set

    var shuffleEnabled: Boolean = false
        private set

    private val history = ArrayDeque<HistoryEntry>()
    private val playedTrackIdsInCurrentAlbum = mutableSetOf<String>()

    private var consecutiveErrorCount: Int = 0
    private val failedTrackIdsInChain = mutableSetOf<String>()

    val currentQueue: List<Track> get() = activeQueue
    val currentIndex: Int get() = activeIndex
    val currentAlbumId: String? get() = activeAlbumId
    val currentTrack: Track? get() = activeQueue.getOrNull(activeIndex)

    /**
     * Updates the ordered library catalog whenever tracks, folders, or user sort criteria/direction change.
     * Uses stable album IDs so the currently playing album's identity never drifts on re-sort.
     */
    fun updateLibrary(
        orderedAlbums: List<Album>,
        allPlayableTracks: List<Track>,
    ) {
        val grouped = allPlayableTracks
            .filter { isTrackPlayable(it) }
            .groupBy { it.albumId }
            .mapValues { (_, list) -> sortAlbumTracks(list) }

        tracksByAlbumId = grouped
        orderedAlbumIds = orderedAlbums
            .map { it.id }
            .distinct()
            .filter { grouped[it]?.isNotEmpty() == true }
    }

    /**
     * Prepares and records a newly loaded queue (from carousel selection, album detail, playlist,
     * song list, queue restoration, or Android Auto).
     *
     * When shuffle is active:
     * - If [keepStartTrackFirstWhenShuffled] is true (e.g. user explicitly tapped track #3),
     *   track #3 is placed at index 0 and all remaining tracks follow in non-repeating random order.
     * - If false (e.g. starting an album from the beginning), all tracks are shuffled randomly.
     */
    fun loadQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        origin: SelectionOrigin = SelectionOrigin.USER_TAP,
        keepStartTrackFirstWhenShuffled: Boolean = startIndex > 0,
        clearHistory: Boolean = false,
    ): LoadedQueuePlan {
        val playable = tracks.filter { isTrackPlayable(it) }
        if (playable.isEmpty()) {
            activeQueue = emptyList()
            activeIndex = -1
            activeAlbumId = null
            isSingleAlbumQueue = true
            return LoadedQueuePlan(emptyList(), 0, null)
        }

        val safeStart = startIndex.coerceIn(0, playable.lastIndex)
        val distinctAlbums = playable.map { it.albumId }.distinct()
        val singleAlbum = distinctAlbums.size == 1

        val finalTracks: List<Track>
        val finalStartIndex: Int
        if (shuffleEnabled && playable.size > 1) {
            if (keepStartTrackFirstWhenShuffled) {
                val pinned = playable[safeStart]
                val rest = playable.filterIndexed { idx, _ -> idx != safeStart }.shuffled(random)
                finalTracks = listOf(pinned) + rest
            } else {
                finalTracks = playable.shuffled(random)
            }
            finalStartIndex = 0
        } else {
            finalTracks = playable
            finalStartIndex = safeStart
        }

        val newAlbumId = finalTracks[finalStartIndex].albumId
        val albumChanged = newAlbumId != activeAlbumId

        if (clearHistory) {
            history.clear()
        }
        if (albumChanged) {
            playedTrackIdsInCurrentAlbum.clear()
        }

        activeQueue = finalTracks
        activeIndex = finalStartIndex
        activeAlbumId = newAlbumId
        isSingleAlbumQueue = singleAlbum
        resetErrorChain()

        recordPlayedTrack(finalTracks[finalStartIndex], pushToHistory = origin != SelectionOrigin.STATE_RESTORATION)

        return LoadedQueuePlan(
            tracks = finalTracks,
            startIndex = finalStartIndex,
            albumId = newAlbumId,
        )
    }

    /**
     * Synchronizes engine state when ExoPlayer transitions to a different track within the active queue
     * (e.g. gapless auto-advance, repeat-all loop, or manual queue item selection).
     */
    fun onActiveTrackChanged(
        newIndex: Int,
        trackId: String? = null,
        recordInHistory: Boolean = true,
    ) {
        if (activeQueue.isEmpty()) return
        val resolvedIdx = when {
            newIndex in activeQueue.indices && (trackId == null || activeQueue[newIndex].id == trackId) -> newIndex
            trackId != null -> activeQueue.indexOfFirst { it.id == trackId }
            else -> -1
        }
        if (resolvedIdx !in activeQueue.indices) return

        val track = activeQueue[resolvedIdx]
        if (track.albumId != activeAlbumId) {
            activeAlbumId = track.albumId
            playedTrackIdsInCurrentAlbum.clear()
        }
        activeIndex = resolvedIdx
        recordPlayedTrack(track, pushToHistory = recordInHistory)
    }

    /**
     * Synchronizes engine queue verbatim after explicit queue mutations (add/move/remove)
     * without altering shuffle state or reordering user-arranged tracks.
     */
    fun syncExternalQueueOrder(
        tracks: List<Track>,
        currentIndex: Int,
    ) {
        activeQueue = tracks
        activeIndex = if (tracks.isEmpty()) -1 else currentIndex.coerceIn(0, tracks.lastIndex)
        activeAlbumId = activeQueue.getOrNull(activeIndex)?.albumId
        isSingleAlbumQueue = tracks.map { it.albumId }.distinct().size <= 1
    }

    /**
     * Called when ExoPlayer successfully prepares/starts audio for the active track.
     */
    fun markPlaybackHealthy() {
        resetErrorChain()
    }

    fun updateRepeatMode(mode: RepeatMode) {
        repeatMode = mode
    }

    /**
     * Toggles Shuffle mode without interrupting the currently playing track.
     * Returns a [NavigationCommand.ReorderCurrentQueue] instruction when ExoPlayer's queue
     * should be reordered around the active track via moveMediaItem.
     */
    fun updateShuffleEnabled(enabled: Boolean): NavigationCommand.ReorderCurrentQueue? {
        if (shuffleEnabled == enabled) return null
        shuffleEnabled = enabled

        val current = currentTrack ?: return null
        if (activeQueue.size <= 1) return null

        val reordered: List<Track>
        val newIndex: Int
        if (enabled) {
            // Keep active track playing at index 0; put unplayed tracks first in random order,
            // followed by any already-played tracks if needed, ensuring zero duplicates in this pass.
            val remaining = activeQueue.filterIndexed { idx, _ -> idx != activeIndex }
            val unplayed = remaining.filter { it.id !in playedTrackIdsInCurrentAlbum }.shuffled(random)
            val alreadyPlayed = remaining.filter { it.id in playedTrackIdsInCurrentAlbum }.shuffled(random)
            // Keep current track at index 0 followed by unplayed tracks; already-played stay behind
            // so advancing forward finishes the album cleanly without repeating already-heard tracks!
            reordered = alreadyPlayed + listOf(current) + unplayed
            newIndex = alreadyPlayed.size
        } else {
            // Restore canonical disc/track order when in a single-album queue
            val canonical = if (isSingleAlbumQueue && activeAlbumId != null) {
                val catalogOrder = tracksByAlbumId[activeAlbumId]
                if (catalogOrder != null && catalogOrder.size == activeQueue.size) {
                    catalogOrder
                } else {
                    sortAlbumTracks(activeQueue)
                }
            } else {
                activeQueue
            }
            reordered = canonical
            newIndex = canonical.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        }

        activeQueue = reordered
        activeIndex = newIndex
        return NavigationCommand.ReorderCurrentQueue(
            newOrder = reordered,
            currentTrackNewIndex = newIndex,
        )
    }

    fun canSkipNext(): Boolean {
        if (activeQueue.isEmpty()) return false
        if (activeIndex < activeQueue.lastIndex) return true
        if (repeatMode == RepeatMode.ALL) return true
        return findAdjacentAlbumId(step = +1) != null
    }

    fun canSkipPrevious(): Boolean {
        if (activeQueue.isEmpty()) return false
        if (shuffleEnabled && hasPreviousHistoryEntry()) return true
        if (activeIndex > 0) return true
        if (repeatMode == RepeatMode.ALL) return true
        return findAdjacentAlbumId(step = -1) != null
    }

    /**
     * Resolves a manual Next command from MiniPlayer, NowPlaying, NativeCar, Android Auto,
     * steering wheel, Bluetooth, or media notification.
     * Always advances even when [RepeatMode.ONE] is active.
     */
    fun resolveManualNext(origin: SelectionOrigin = SelectionOrigin.SKIP_NEXT): NavigationCommand {
        if (activeQueue.isEmpty()) return NavigationCommand.BoundaryReached

        // 1. Next track inside the currently loaded album/queue
        val nextIndex = activeIndex + 1
        if (nextIndex in activeQueue.indices) {
            val nextTrack = activeQueue[nextIndex]
            activeIndex = nextIndex
            activeAlbumId = nextTrack.albumId
            recordPlayedTrack(nextTrack, pushToHistory = true)
            return NavigationCommand.SeekInCurrentQueue(
                targetIndex = nextIndex,
                track = nextTrack,
                origin = origin,
            )
        }

        // 2. Last track of current album/queue reached
        if (repeatMode == RepeatMode.ALL) {
            return buildCurrentAlbumRepeatCommand(origin)
        }

        // 3. Advance to first track of next album in current library sort order
        // (Applies to both RepeatMode.OFF and manual Next during RepeatMode.ONE)
        return loadNextPlayableAlbum(
            step = +1,
            startAtEnd = false,
            origin = origin,
            skipFailedTracks = false,
        ) ?: NavigationCommand.BoundaryReached
    }

    /**
     * Resolves a manual Previous command.
     * NEVER traps the user by merely restarting the current track:
     * - When Shuffle is ON and history contains a prior track, navigates back to that exact track.
     * - Otherwise if an earlier track exists in the active album/queue, navigates directly to it.
     * - If on the first track of the album:
     *   - RepeatMode.ALL: wraps to the last track of the current album.
     *   - RepeatMode.OFF / RepeatMode.ONE: loads the previous album in library sort order at its LAST track.
     */
    fun resolveManualPrevious(origin: SelectionOrigin = SelectionOrigin.SKIP_PREVIOUS): NavigationCommand {
        if (activeQueue.isEmpty()) return NavigationCommand.BoundaryReached

        // 1. In Shuffle mode, honor genuine playback history so the user returns to prior played tracks
        if (shuffleEnabled) {
            val historyCmd = resolveFromShuffleHistory(origin)
            if (historyCmd != null) return historyCmd
        }

        // 2. Previous track inside the currently loaded album/queue
        val prevIndex = activeIndex - 1
        if (prevIndex in activeQueue.indices) {
            val prevTrack = activeQueue[prevIndex]
            activeIndex = prevIndex
            activeAlbumId = prevTrack.albumId
            recordPlayedTrack(prevTrack, pushToHistory = false)
            return NavigationCommand.SeekInCurrentQueue(
                targetIndex = prevIndex,
                track = prevTrack,
                origin = origin,
            )
        }

        // 3. First track of current album/queue reached
        if (repeatMode == RepeatMode.ALL) {
            val lastIdx = activeQueue.lastIndex
            val lastTrack = activeQueue[lastIdx]
            activeIndex = lastIdx
            activeAlbumId = lastTrack.albumId
            return NavigationCommand.SeekInCurrentQueue(
                targetIndex = lastIdx,
                track = lastTrack,
                origin = origin,
            )
        }

        // 4. Retreat to the LAST track of the previous album in current library sort order
        return loadNextPlayableAlbum(
            step = -1,
            startAtEnd = true,
            origin = origin,
            skipFailedTracks = false,
        ) ?: NavigationCommand.BoundaryReached
    }

    /**
     * Resolves natural playback completion when the last track of the active queue finishes.
     */
    fun resolveNaturalAlbumEnd(): NavigationCommand {
        if (activeQueue.isEmpty()) return NavigationCommand.StopAtLibraryEnd

        return when (repeatMode) {
            RepeatMode.ONE -> {
                val track = currentTrack ?: return NavigationCommand.StopAtLibraryEnd
                NavigationCommand.SeekInCurrentQueue(
                    targetIndex = activeIndex,
                    track = track,
                    origin = SelectionOrigin.TRACK_AUTO_ADVANCE,
                )
            }

            RepeatMode.ALL -> buildCurrentAlbumRepeatCommand(SelectionOrigin.TRACK_AUTO_ADVANCE)

            RepeatMode.OFF -> {
                loadNextPlayableAlbum(
                    step = +1,
                    startAtEnd = false,
                    origin = SelectionOrigin.TRACK_AUTO_ADVANCE,
                    skipFailedTracks = false,
                ) ?: NavigationCommand.StopAtLibraryEnd
            }
        }
    }

    /**
     * When RepeatMode.ALL + Shuffle ON wraps naturally via ExoPlayer, produces a fresh non-repeating
     * order of the current album avoiding immediate repetition of the previous final track when possible.
     */
    fun resolveNaturalAlbumRepeatShuffle(newCurrentTrackId: String?): NavigationCommand.ReorderCurrentQueue? {
        if (!shuffleEnabled || repeatMode != RepeatMode.ALL || activeQueue.size <= 1) return null
        val currentIdx = if (newCurrentTrackId != null) {
            activeQueue.indexOfFirst { it.id == newCurrentTrackId }.takeIf { it >= 0 }
        } else {
            0
        } ?: 0

        val current = activeQueue[currentIdx]
        val rest = activeQueue.filterIndexed { idx, _ -> idx != currentIdx }.shuffled(random)
        val reordered = listOf(current) + rest
        playedTrackIdsInCurrentAlbum.clear()
        playedTrackIdsInCurrentAlbum.add(current.id)
        activeQueue = reordered
        activeIndex = 0
        return NavigationCommand.ReorderCurrentQueue(
            newOrder = reordered,
            currentTrackNewIndex = 0,
        )
    }

    /**
     * Handles missing, deleted, or corrupted audio files safely without ever entering an infinite loop.
     */
    fun resolvePlaybackError(failedTrackId: String?): NavigationCommand {
        if (failedTrackId != null) {
            failedTrackIdsInChain.add(failedTrackId)
        }
        consecutiveErrorCount++
        val totalKnownTracks = tracksByAlbumId.values.sumOf { it.size }.coerceAtLeast(activeQueue.size)
        val maxAttempts = totalKnownTracks.coerceIn(1, MAX_CONSECUTIVE_ERROR_SKIPS)
        if (consecutiveErrorCount > maxAttempts) {
            return NavigationCommand.StopAtLibraryEnd
        }

        // Look for next non-failed track in active queue
        for (idx in (activeIndex + 1) until activeQueue.size) {
            val candidate = activeQueue[idx]
            if (candidate.id !in failedTrackIdsInChain) {
                activeIndex = idx
                activeAlbumId = candidate.albumId
                return NavigationCommand.SeekInCurrentQueue(
                    targetIndex = idx,
                    track = candidate,
                    origin = SelectionOrigin.TRACK_AUTO_ADVANCE,
                )
            }
        }

        // If RepeatMode.ALL, check earlier tracks in current album before stopping
        if (repeatMode == RepeatMode.ALL) {
            for (idx in 0 until activeIndex.coerceAtLeast(0)) {
                val candidate = activeQueue[idx]
                if (candidate.id !in failedTrackIdsInChain) {
                    activeIndex = idx
                    activeAlbumId = candidate.albumId
                    return NavigationCommand.SeekInCurrentQueue(
                        targetIndex = idx,
                        track = candidate,
                        origin = SelectionOrigin.TRACK_AUTO_ADVANCE,
                    )
                }
            }
            return NavigationCommand.StopAtLibraryEnd
        }

        // Try advancing to next album with at least one non-failed track
        return loadNextPlayableAlbum(
            step = +1,
            startAtEnd = false,
            origin = SelectionOrigin.TRACK_AUTO_ADVANCE,
            skipFailedTracks = true,
        ) ?: NavigationCommand.StopAtLibraryEnd
    }

    private fun buildCurrentAlbumRepeatCommand(origin: SelectionOrigin): NavigationCommand {
        if (activeQueue.isEmpty()) return NavigationCommand.BoundaryReached
        val lastTrackId = currentTrack?.id
        playedTrackIdsInCurrentAlbum.clear()

        if (shuffleEnabled && activeQueue.size > 1) {
            var reshuffled = activeQueue.shuffled(random)
            // Avoid repeating the exact track that just finished as track #1 of the new shuffle pass
            if (lastTrackId != null && reshuffled.first().id == lastTrackId) {
                reshuffled = reshuffled.drop(1) + reshuffled.first()
            }
            val albumId = activeAlbumId ?: reshuffled.first().albumId
            activeQueue = reshuffled
            activeIndex = 0
            activeAlbumId = albumId
            recordPlayedTrack(reshuffled.first(), pushToHistory = true)
            return NavigationCommand.LoadAlbumQueue(
                albumId = albumId,
                tracks = reshuffled,
                startIndex = 0,
                origin = origin,
            )
        }

        val first = activeQueue.first()
        activeIndex = 0
        activeAlbumId = first.albumId
        recordPlayedTrack(first, pushToHistory = true)
        return NavigationCommand.SeekInCurrentQueue(
            targetIndex = 0,
            track = first,
            origin = origin,
        )
    }

    private fun resolveFromShuffleHistory(origin: SelectionOrigin): NavigationCommand? {
        if (history.size < 2) return null
        val currentId = currentTrack?.id
        // Pop current entry if it sits at the top of the history stack
        if (history.lastOrNull()?.trackId == currentId) {
            history.removeLast()
        }
        val targetEntry = history.lastOrNull() ?: return null

        // Case A: Target track is inside the currently loaded album/queue
        val idxInCurrent = activeQueue.indexOfFirst { it.id == targetEntry.trackId }
        if (idxInCurrent >= 0) {
            activeIndex = idxInCurrent
            activeAlbumId = activeQueue[idxInCurrent].albumId
            return NavigationCommand.SeekInCurrentQueue(
                targetIndex = idxInCurrent,
                track = activeQueue[idxInCurrent],
                origin = origin,
            )
        }

        // Case B: Target track belongs to a previously played album
        val albumTracks = tracksByAlbumId[targetEntry.albumId].orEmpty()
        if (albumTracks.isEmpty()) return null
        val targetTrack = albumTracks.firstOrNull { it.id == targetEntry.trackId } ?: return null
        val others = albumTracks.filter { it.id != targetTrack.id }.shuffled(random)
        val reordered = listOf(targetTrack) + others
        playedTrackIdsInCurrentAlbum.clear()
        playedTrackIdsInCurrentAlbum.add(targetTrack.id)
        activeQueue = reordered
        activeIndex = 0
        activeAlbumId = targetEntry.albumId
        isSingleAlbumQueue = true

        return NavigationCommand.LoadAlbumQueue(
            albumId = targetEntry.albumId,
            tracks = reordered,
            startIndex = 0,
            origin = origin,
        )
    }

    private fun loadNextPlayableAlbum(
        step: Int,
        startAtEnd: Boolean,
        origin: SelectionOrigin,
        skipFailedTracks: Boolean,
    ): NavigationCommand.LoadAlbumQueue? {
        val currentId = activeAlbumId ?: currentTrack?.albumId ?: return null
        val currentAlbumPos = orderedAlbumIds.indexOf(currentId)
        if (currentAlbumPos < 0) return null

        var candidatePos = currentAlbumPos + step
        while (candidatePos in orderedAlbumIds.indices) {
            val candidateAlbumId = orderedAlbumIds[candidatePos]
            val rawTracks = tracksByAlbumId[candidateAlbumId].orEmpty()
            val usableTracks = if (skipFailedTracks) {
                rawTracks.filter { it.id !in failedTrackIdsInChain }
            } else {
                rawTracks
            }
            if (usableTracks.isNotEmpty()) {
                val ordered = if (shuffleEnabled && usableTracks.size > 1) {
                    usableTracks.shuffled(random)
                } else {
                    usableTracks
                }
                val startIdx = if (startAtEnd && !shuffleEnabled) ordered.lastIndex else 0
                playedTrackIdsInCurrentAlbum.clear()
                activeQueue = ordered
                activeIndex = startIdx
                activeAlbumId = candidateAlbumId
                isSingleAlbumQueue = true
                recordPlayedTrack(ordered[startIdx], pushToHistory = true)
                return NavigationCommand.LoadAlbumQueue(
                    albumId = candidateAlbumId,
                    tracks = ordered,
                    startIndex = startIdx,
                    origin = origin,
                )
            }
            candidatePos += step
        }
        return null
    }

    private fun findAdjacentAlbumId(step: Int): String? {
        val currentId = activeAlbumId ?: currentTrack?.albumId ?: return null
        val pos = orderedAlbumIds.indexOf(currentId)
        if (pos < 0) return null
        var candidatePos = pos + step
        while (candidatePos in orderedAlbumIds.indices) {
            val id = orderedAlbumIds[candidatePos]
            if (tracksByAlbumId[id]?.isNotEmpty() == true) return id
            candidatePos += step
        }
        return null
    }

    private fun hasPreviousHistoryEntry(): Boolean {
        val currentId = currentTrack?.id ?: return false
        return history.any { it.trackId != currentId }
    }

    private fun recordPlayedTrack(track: Track, pushToHistory: Boolean) {
        playedTrackIdsInCurrentAlbum.add(track.id)
        if (pushToHistory) {
            val entry = HistoryEntry(albumId = track.albumId, trackId = track.id)
            if (history.lastOrNull() != entry) {
                history.addLast(entry)
                while (history.size > MAX_HISTORY_SIZE) {
                    history.removeFirst()
                }
            }
        }
    }

    private fun resetErrorChain() {
        consecutiveErrorCount = 0
        failedTrackIdsInChain.clear()
    }

    companion object {
        private const val MAX_HISTORY_SIZE = 200
        private const val MAX_CONSECUTIVE_ERROR_SKIPS = 25

        fun isTrackPlayable(track: Track): Boolean =
            !track.isDemo && track.contentUri.isNotBlank() && track.isAvailable

        /**
         * Canonical album track sorting:
         * 1. Disc number (missing/<=0 normalized to 1)
         * 2. Track number (positive numbers ascending; missing/<=0 placed after numbered tracks)
         * 3. Track title or file name (case-insensitive) when metadata is missing or tied
         */
        fun sortAlbumTracks(tracks: List<Track>): List<Track> {
            return tracks.sortedWith(
                compareBy<Track>(
                    { if (it.discNumber > 0) it.discNumber else 1 },
                    { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                    { it.title.ifBlank { it.fileName }.lowercase() },
                    { it.fileName.lowercase() },
                    { it.id },
                )
            )
        }
    }
}
