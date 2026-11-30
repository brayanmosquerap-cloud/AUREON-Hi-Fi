package com.example

import com.example.model.Album
import com.example.model.RepeatMode
import com.example.model.SelectionOrigin
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.model.Track
import com.example.playback.ContinuousPlaybackEngine
import com.example.playback.ContinuousPlaybackEngine.NavigationCommand
import com.example.viewmodel.AureonViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Comprehensive JVM unit test suite verifying all 12 mandatory continuous playback tests
 * (PRUEBA 1 through PRUEBA 12), canonical disc/track/filename sorting, shuffle history,
 * sort-order synchronization, external/Android Auto origin guards, single-track albums,
 * library boundaries, and bounded error skipping.
 */
class ContinuousPlaybackEngineTest {

    private fun track(
        id: String,
        albumId: String,
        albumTitle: String,
        artist: String = "The Weeknd",
        year: Int = 2020,
        disc: Int = 1,
        trackNum: Int = 1,
        title: String = "Track $id",
        fileName: String = "$id.flac",
        dateAddedSec: Long = 1000L,
    ) = Track(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        albumArtist = artist,
        albumId = albumId,
        albumTitle = albumTitle,
        trackNumber = trackNum,
        discNumber = disc,
        year = year,
        genre = "Electronic",
        durationMs = 210_000L,
        dateAddedSec = dateAddedSec,
        fileName = fileName,
        folderPath = "/Music/$albumTitle",
        artworkUri = null,
    )

    private fun buildLibraryEngine(
        tracks: List<Track>,
        criteria: SortCriteria = SortCriteria.YEAR,
        direction: SortDirection = SortDirection.ASCENDING,
        seed: Int = 42,
    ): Pair<ContinuousPlaybackEngine, List<Album>> {
        val albums = AureonViewModel.sortAlbums(
            AureonViewModel.buildAlbumsFromTracks(tracks, emptyMap(), emptySet()),
            criteria,
            direction,
        )
        val engine = ContinuousPlaybackEngine(random = Random(seed))
        engine.updateLibrary(albums, tracks)
        return engine to albums
    }

    private fun sampleMultiAlbumTracks(): List<Track> = listOf(
        // Album A (2016) - 3 tracks
        track("a1", "alb_a", "Starboy", artist = "The Weeknd", year = 2016, disc = 1, trackNum = 1, title = "Starboy", dateAddedSec = 300),
        track("a2", "alb_a", "Starboy", artist = "The Weeknd", year = 2016, disc = 1, trackNum = 2, title = "Party Monster", dateAddedSec = 300),
        track("a3", "alb_a", "Starboy", artist = "The Weeknd", year = 2016, disc = 1, trackNum = 3, title = "False Alarm", dateAddedSec = 300),
        // Album B (2020) - 2 tracks
        track("b1", "alb_b", "After Hours", artist = "The Weeknd", year = 2020, disc = 1, trackNum = 1, title = "Alone Again", dateAddedSec = 100),
        track("b2", "alb_b", "After Hours", artist = "The Weeknd", year = 2020, disc = 1, trackNum = 2, title = "Blinding Lights", dateAddedSec = 100),
        // Album C (2022) - 2 tracks
        track("c1", "alb_c", "Dawn FM", artist = "Abel", year = 2022, disc = 1, trackNum = 1, title = "Gasoline", dateAddedSec = 200),
        track("c2", "alb_c", "Dawn FM", artist = "Abel", year = 2022, disc = 1, trackNum = 2, title = "Sacrifice", dateAddedSec = 200),
    )

    @Test
    fun prueba01_selectMultiTrackAlbum_nextPlaysSecondTrack() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumATracks, startIndex = 0)

        val cmd = engine.resolveManualNext()
        assertTrue(cmd is NavigationCommand.SeekInCurrentQueue)
        val seek = cmd as NavigationCommand.SeekInCurrentQueue
        assertEquals(1, seek.targetIndex)
        assertEquals("a2", seek.track.id)
        assertEquals("alb_a", engine.currentAlbumId)
    }

    @Test
    fun prueba02_pressPreviousFromSecondTrack_playsFirstTrack() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumATracks, startIndex = 1) // Playing a2

        val cmd = engine.resolveManualPrevious()
        assertTrue(cmd is NavigationCommand.SeekInCurrentQueue)
        val seek = cmd as NavigationCommand.SeekInCurrentQueue
        assertEquals(0, seek.targetIndex)
        assertEquals("a1", seek.track.id)
        assertEquals("alb_a", engine.currentAlbumId)
    }

    @Test
    fun prueba03_pressNextFromLastTrack_loadsFirstTrackOfNextAlbum() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks, SortCriteria.YEAR, SortDirection.ASCENDING)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumATracks, startIndex = 2) // Last track a3 of 2016 album

        val cmd = engine.resolveManualNext()
        assertTrue(cmd is NavigationCommand.LoadAlbumQueue)
        val load = cmd as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_b", load.albumId) // 2020 album
        assertEquals(0, load.startIndex)
        assertEquals("b1", load.tracks[load.startIndex].id)
        assertEquals(listOf("b1", "b2"), load.tracks.map { it.id })
        assertEquals(SelectionOrigin.SKIP_NEXT, load.origin)
    }

    @Test
    fun prueba04_pressPreviousFromFirstTrack_loadsLastTrackOfPreviousAlbum() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks, SortCriteria.YEAR, SortDirection.ASCENDING)
        val albumBTracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_b" })
        engine.loadQueue(albumBTracks, startIndex = 0) // First track b1 of 2020 album

        val cmd = engine.resolveManualPrevious()
        assertTrue(cmd is NavigationCommand.LoadAlbumQueue)
        val load = cmd as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_a", load.albumId) // 2016 album
        assertEquals(2, load.startIndex)
        assertEquals("a3", load.tracks[load.startIndex].id) // Last track of Album A
        assertEquals(SelectionOrigin.SKIP_PREVIOUS, load.origin)
    }

    @Test
    fun prueba05_naturalAlbumEnd_automaticallyContinuesWithNextAlbum() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks, SortCriteria.YEAR, SortDirection.ASCENDING)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumATracks, startIndex = 2) // Last track of Album A
        engine.updateRepeatMode(RepeatMode.OFF)

        val cmd = engine.resolveNaturalAlbumEnd()
        assertTrue(cmd is NavigationCommand.LoadAlbumQueue)
        val load = cmd as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_b", load.albumId)
        assertEquals(0, load.startIndex)
        assertEquals("b1", load.tracks[0].id)
        assertEquals(SelectionOrigin.TRACK_AUTO_ADVANCE, load.origin)
    }

    @Test
    fun prueba06_repeatAlbumMode_returnsToFirstTrackOfCurrentAlbumOnCompletion() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumATracks, startIndex = 2) // Last track of Album A
        engine.updateRepeatMode(RepeatMode.ALL)

        val naturalEndCmd = engine.resolveNaturalAlbumEnd()
        assertTrue(naturalEndCmd is NavigationCommand.SeekInCurrentQueue)
        val seek = naturalEndCmd as NavigationCommand.SeekInCurrentQueue
        assertEquals(0, seek.targetIndex)
        assertEquals("a1", seek.track.id)
        assertEquals("alb_a", engine.currentAlbumId)
    }

    @Test
    fun prueba07_repeatOneMode_repeatsNaturallyWhileManualNextAndPreviousStillWork() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumATracks, startIndex = 0) // a1
        engine.updateRepeatMode(RepeatMode.ONE)

        // Natural end repeats current track a1
        val natural = engine.resolveNaturalAlbumEnd() as NavigationCommand.SeekInCurrentQueue
        assertEquals(0, natural.targetIndex)
        assertEquals("a1", natural.track.id)

        // Manual Next STILL advances to a2
        val manualNext1 = engine.resolveManualNext() as NavigationCommand.SeekInCurrentQueue
        assertEquals("a2", manualNext1.track.id)

        // Manual Previous STILL retreats to a1
        val manualPrev = engine.resolveManualPrevious() as NavigationCommand.SeekInCurrentQueue
        assertEquals("a1", manualPrev.track.id)

        // Manual Next from last track a3 STILL advances to next album b1 while keeping REPEAT_ONE
        engine.loadQueue(albumATracks, startIndex = 2)
        val crossAlbum = engine.resolveManualNext() as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_b", crossAlbum.albumId)
        assertEquals("b1", crossAlbum.tracks[0].id)
        assertEquals(RepeatMode.ONE, engine.repeatMode)
    }

    @Test
    fun prueba08_shuffleMode_noDuplicatesHistoryBackAndNextAlbumContinuation() {
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks, seed = 7)
        val albumATracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })

        engine.updateShuffleEnabled(true)
        val plan = engine.loadQueue(albumATracks, startIndex = 0, keepStartTrackFirstWhenShuffled = false)
        assertEquals(3, plan.tracks.size)
        assertEquals(setOf("a1", "a2", "a3"), plan.tracks.map { it.id }.toSet())

        val firstPlayed = engine.currentTrack!!.id
        val secondCmd = engine.resolveManualNext() as NavigationCommand.SeekInCurrentQueue
        val secondPlayed = secondCmd.track.id
        val thirdCmd = engine.resolveManualNext() as NavigationCommand.SeekInCurrentQueue
        val thirdPlayed = thirdCmd.track.id

        // All 3 tracks played with zero duplicates before finishing the album
        assertEquals(setOf("a1", "a2", "a3"), setOf(firstPlayed, secondPlayed, thirdPlayed))

        // History lets user return step-by-step to previously played tracks
        val backToSecond = engine.resolveManualPrevious() as NavigationCommand.SeekInCurrentQueue
        assertEquals(secondPlayed, backToSecond.track.id)
        val backToFirst = engine.resolveManualPrevious() as NavigationCommand.SeekInCurrentQueue
        assertEquals(firstPlayed, backToFirst.track.id)

        // Advance back to end of album and verify natural continuation into Album B
        engine.resolveManualNext()
        engine.resolveManualNext()
        val nextAlbum = engine.resolveNaturalAlbumEnd() as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_b", nextAlbum.albumId)
        assertEquals(setOf("b1", "b2"), nextAlbum.tracks.map { it.id }.toSet())
    }

    @Test
    fun prueba09_changeSortCriteriaAndDirection_updatesAlbumNavigationOrder() {
        val tracks = sampleMultiAlbumTracks()
        // Start sorted by YEAR ASC: Starboy (2016) -> After Hours (2020) -> Dawn FM (2022)
        val (engine, _) = buildLibraryEngine(tracks, SortCriteria.YEAR, SortDirection.ASCENDING)
        val albumBTracks = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_b" })
        engine.loadQueue(albumBTracks, startIndex = 1) // Last track of After Hours

        // Switch sort to ALBUM_NAME ASC: After Hours -> Dawn FM -> Starboy
        val byNameAsc = AureonViewModel.sortAlbums(
            AureonViewModel.buildAlbumsFromTracks(tracks, emptyMap(), emptySet()),
            SortCriteria.ALBUM_NAME,
            SortDirection.ASCENDING,
        )
        engine.updateLibrary(byNameAsc, tracks)
        val nextByName = engine.resolveManualNext() as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_c", nextByName.albumId) // Dawn FM follows After Hours alphabetically

        // Switch sort to YEAR DESC: Dawn FM (2022) -> After Hours (2020) -> Starboy (2016)
        val byYearDesc = AureonViewModel.sortAlbums(
            AureonViewModel.buildAlbumsFromTracks(tracks, emptyMap(), emptySet()),
            SortCriteria.YEAR,
            SortDirection.DESCENDING,
        )
        engine.updateLibrary(byYearDesc, tracks)
        // Currently at Dawn FM track 0 -> Next from last track (index 1) should go to After Hours (2020)
        engine.onActiveTrackChanged(1, "c2")
        val nextByYearDesc = engine.resolveManualNext() as NavigationCommand.LoadAlbumQueue
        assertEquals("alb_b", nextByYearDesc.albumId)
    }

    @Test
    fun prueba10_externalAndAndroidAutoOrigins_neverTriggerDuplicateAutoPlayLoop() {
        val nonUserOrigins = listOf(
            SelectionOrigin.SKIP_NEXT,
            SelectionOrigin.SKIP_PREVIOUS,
            SelectionOrigin.TRACK_AUTO_ADVANCE,
            SelectionOrigin.ANDROID_AUTO,
            SelectionOrigin.EXTERNAL_MEDIA_CONTROL,
            SelectionOrigin.STATE_RESTORATION,
            SelectionOrigin.ORIENTATION_OR_MODE_CHANGE,
        )
        nonUserOrigins.forEach { origin ->
            assertFalse(
                "Origin $origin must never trigger duplicate auto-play",
                AureonViewModel.shouldAutoPlayOnConfirmedSelection(
                    confirmedAlbumId = "alb_b",
                    currentlyPlayingAlbumId = "alb_a",
                    autoPlayEnabled = true,
                    lastTriggeredAlbumId = null,
                    origin = origin,
                ),
            )
        }
        // Only intentional user gesture/tap triggers auto-play for a different album
        assertTrue(
            AureonViewModel.shouldAutoPlayOnConfirmedSelection(
                confirmedAlbumId = "alb_b",
                currentlyPlayingAlbumId = "alb_a",
                autoPlayEnabled = true,
                lastTriggeredAlbumId = null,
                origin = SelectionOrigin.USER_GESTURE,
            )
        )
    }

    @Test
    fun prueba11_singleTrackAlbums_allowNextAndPreviousAcrossAlbums() {
        val singleTracks = listOf(
            track("s1", "single_1", "Single One", year = 2018, trackNum = 1),
            track("s2", "single_2", "Single Two", year = 2019, trackNum = 1),
            track("s3", "single_3", "Single Three", year = 2020, trackNum = 1),
        )
        val (engine, _) = buildLibraryEngine(singleTracks, SortCriteria.YEAR, SortDirection.ASCENDING)
        engine.loadQueue(listOf(singleTracks[1]), startIndex = 0) // Single Two

        assertTrue(engine.canSkipNext())
        assertTrue(engine.canSkipPrevious())

        val next = engine.resolveManualNext() as NavigationCommand.LoadAlbumQueue
        assertEquals("single_3", next.albumId)
        assertEquals("s3", next.tracks[0].id)

        val prev = engine.resolveManualPrevious() as NavigationCommand.LoadAlbumQueue
        assertEquals("single_2", prev.albumId)
        assertEquals("s2", prev.tracks[0].id)

        val prevAgain = engine.resolveManualPrevious() as NavigationCommand.LoadAlbumQueue
        assertEquals("single_1", prevAgain.albumId)
        assertEquals("s1", prevAgain.tracks[0].id)
    }

    @Test
    fun prueba12_libraryBoundariesAndCorruptedTracks_handledSafelyWithoutErrorsOrLoops() {
        // 1. Empty library
        val emptyEngine = ContinuousPlaybackEngine()
        assertEquals(NavigationCommand.BoundaryReached, emptyEngine.resolveManualNext())
        assertEquals(NavigationCommand.BoundaryReached, emptyEngine.resolveManualPrevious())
        assertEquals(NavigationCommand.StopAtLibraryEnd, emptyEngine.resolveNaturalAlbumEnd())

        // 2. First track of first album -> Previous stays safely at boundary
        val tracks = sampleMultiAlbumTracks()
        val (engine, _) = buildLibraryEngine(tracks, SortCriteria.YEAR, SortDirection.ASCENDING)
        val albumA = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_a" })
        engine.loadQueue(albumA, startIndex = 0)
        assertFalse(engine.canSkipPrevious())
        assertEquals(NavigationCommand.BoundaryReached, engine.resolveManualPrevious())

        // 3. Last track of last album -> Next stays safely at boundary; natural end stops cleanly
        val albumC = ContinuousPlaybackEngine.sortAlbumTracks(tracks.filter { it.albumId == "alb_c" })
        engine.loadQueue(albumC, startIndex = 1)
        assertFalse(engine.canSkipNext())
        assertEquals(NavigationCommand.BoundaryReached, engine.resolveManualNext())
        assertEquals(NavigationCommand.StopAtLibraryEnd, engine.resolveNaturalAlbumEnd())

        // 4. Corrupted / deleted files skip safely and NEVER loop infinitely
        engine.loadQueue(albumA, startIndex = 0)
        var steps = 0
        var lastCmd: NavigationCommand = NavigationCommand.BoundaryReached
        while (steps < 50) {
            lastCmd = engine.resolvePlaybackError(engine.currentTrack?.id)
            steps++
            if (lastCmd is NavigationCommand.StopAtLibraryEnd) break
        }
        assertEquals(NavigationCommand.StopAtLibraryEnd, lastCmd)
        assertTrue("Error skip chain must terminate cleanly without infinite loop", steps <= 10)
    }

    @Test
    fun trackSorting_ordersByDiscThenTrackThenTitleAndFileNameFallback() {
        val unsorted = listOf(
            track("t_d2_1", "alb", "Double Disc", disc = 2, trackNum = 1, title = "Disc 2 Opening", fileName = "01.flac"),
            track("t_no_meta_b", "alb", "Double Disc", disc = 1, trackNum = 0, title = "", fileName = "beta.flac"),
            track("t_no_meta_a", "alb", "Double Disc", disc = 1, trackNum = 0, title = "", fileName = "alpha.flac"),
            track("t_d1_2", "alb", "Double Disc", disc = 1, trackNum = 2, title = "Second", fileName = "02.flac"),
            track("t_d1_1", "alb", "Double Disc", disc = 1, trackNum = 1, title = "First", fileName = "01.flac"),
        )
        val sorted = ContinuousPlaybackEngine.sortAlbumTracks(unsorted)
        assertEquals(
            listOf("t_d1_1", "t_d1_2", "t_no_meta_a", "t_no_meta_b", "t_d2_1"),
            sorted.map { it.id },
        )
    }
}
