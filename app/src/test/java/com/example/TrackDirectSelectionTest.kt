package com.example

import com.example.model.Album
import com.example.model.LibraryCategory
import com.example.model.SelectionOrigin
import com.example.model.Track
import com.example.model.TrackSelectionContext
import com.example.playback.ContinuousPlaybackEngine
import com.example.viewmodel.AureonViewModel
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackDirectSelectionTest {

    private fun track(
        id: String,
        albumId: String,
        albumTitle: String,
        title: String,
        trackNumber: Int,
        discNumber: Int = 1,
        artist: String = "Audioslave",
        folderPath: String = "/Music/Audioslave",
        isFavorite: Boolean = false,
    ) = Track(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        albumArtist = artist,
        albumId = albumId,
        albumTitle = albumTitle,
        trackNumber = trackNumber,
        discNumber = discNumber,
        year = 2002,
        genre = "Rock",
        durationMs = 240_000L,
        dateAddedSec = 1_700_000_000L,
        fileName = "$trackNumber - $title.flac",
        folderPath = folderPath,
        artworkUri = "content://media/external/audio/albumart/$albumId",
        isFavorite = isFavorite,
    )

    private fun album(id: String, title: String, artist: String = "Artist", trackCount: Int = 6) = Album(
        id = id,
        title = title,
        artist = artist,
        year = 2002,
        genre = "Rock",
        dateAddedSec = 1_700_000_000L,
        artworkUri = "content://media/external/audio/albumart/$id",
        trackCount = trackCount,
        totalDurationMs = trackCount * 240_000L,
    )

    private fun buildSampleLibrary(): Pair<List<Album>, List<Track>> {
        val albumA = album("alb_alpha", "Alpha", "Band A", 2)
        val albumAudioslave = album("alb_audioslave", "Audioslave", "Audioslave", 6)
        val albumZ = album("alb_zeta", "Zeta", "Band Z", 2)

        val tracks = listOf(
            track("a1", "alb_alpha", "Alpha", "Intro", 1, artist = "Band A", folderPath = "/Music/Alpha"),
            track("a2", "alb_alpha", "Alpha", "Second", 2, artist = "Band A", folderPath = "/Music/Alpha"),
            // Intentionally scrambled order in general list to verify canonical sorting
            track("as5", "alb_audioslave", "Audioslave", "Like a Stone", 5, isFavorite = true),
            track("as1", "alb_audioslave", "Audioslave", "Cochise", 1),
            track("as6", "alb_audioslave", "Audioslave", "Set It Off", 6),
            track("as2", "alb_audioslave", "Audioslave", "Show Me How to Live", 2),
            track("as4", "alb_audioslave", "Audioslave", "Gasoline", 4),
            track("as3", "alb_audioslave", "Audioslave", "What You Are", 3),
            track("z1", "alb_zeta", "Zeta", "Finale One", 1, artist = "Band Z", folderPath = "/Music/Zeta", isFavorite = true),
            track("z2", "alb_zeta", "Zeta", "Finale Two", 2, artist = "Band Z", folderPath = "/Music/Zeta"),
        )
        return listOf(albumA, albumAudioslave, albumZ) to tracks
    }

    @Test
    fun selectingLikeAStoneFromGeneralSongs_playsExactTrack5_focusesAudioslave_andContinuesProperly() {
        val (albums, allTracks) = buildSampleLibrary()
        val likeAStone = allTracks.first { it.title == "Like a Stone" }

        val plan = AureonViewModel.resolveDirectTrackPlaybackPlan(
            selectedTrack = likeAStone,
            contextTracks = allTracks,
            context = TrackSelectionContext.GENERAL_SONGS,
            allLibraryTracks = allTracks,
            orderedAlbums = albums,
        )

        // 1. Must navigate to Álbumes and target Audioslave (index 1)
        assertEquals(LibraryCategory.ALBUMS, plan.targetCategory)
        assertEquals("alb_audioslave", plan.targetAlbumId)
        assertEquals(1, plan.targetAlbumIndex)
        assertEquals(SelectionOrigin.TRACK_DIRECT_SELECTION, plan.selectionOrigin)

        // 2. Must load canonical sorted album tracks (1..6) and start at exact index 4 ("Like a Stone")
        assertEquals(6, plan.queueTracks.size)
        assertEquals(listOf("as1", "as2", "as3", "as4", "as5", "as6"), plan.queueTracks.map { it.id })
        assertEquals(4, plan.startIndex)
        assertEquals("Like a Stone", plan.queueTracks[plan.startIndex].title)

        // 3. Anti-loop guard: centering carousel with TRACK_DIRECT_SELECTION must NOT trigger album auto-play
        assertFalse(
            AureonViewModel.shouldAutoPlayOnConfirmedSelection(
                confirmedAlbumId = "alb_audioslave",
                currentlyPlayingAlbumId = null,
                autoPlayEnabled = true,
                lastTriggeredAlbumId = null,
                origin = SelectionOrigin.TRACK_DIRECT_SELECTION,
            )
        )

        // 4. End-to-end continuity with ContinuousPlaybackEngine
        val engine = ContinuousPlaybackEngine(Random(7))
        engine.updateLibrary(albums, allTracks)
        val loaded = engine.loadQueue(
            tracks = plan.queueTracks,
            startIndex = plan.startIndex,
            origin = plan.selectionOrigin,
            keepStartTrackFirstWhenShuffled = true,
        )
        assertEquals("as5", loaded.tracks[loaded.startIndex].id)
        assertEquals("Like a Stone", engine.currentTrack?.title)

        // Next -> track #6 ("Set It Off")
        val nextCmd = engine.resolveManualNext()
        assertTrue(nextCmd is ContinuousPlaybackEngine.NavigationCommand.SeekInCurrentQueue)
        assertEquals("as6", (nextCmd as ContinuousPlaybackEngine.NavigationCommand.SeekInCurrentQueue).track.id)

        // Next after track #6 -> advances automatically to next album ("Zeta")
        val nextAlbumCmd = engine.resolveManualNext()
        assertTrue(nextAlbumCmd is ContinuousPlaybackEngine.NavigationCommand.LoadAlbumQueue)
        assertEquals("alb_zeta", (nextAlbumCmd as ContinuousPlaybackEngine.NavigationCommand.LoadAlbumQueue).albumId)
    }

    @Test
    fun selectingFromSearchArtistFolderAndAlbumDetail_allLoadOwningAlbumQueueAtExactTrack() {
        val (albums, allTracks) = buildSampleLibrary()
        val likeAStone = allTracks.first { it.id == "as5" }

        val albumScopedContexts = listOf(
            TrackSelectionContext.SEARCH,
            TrackSelectionContext.ARTIST,
            TrackSelectionContext.FOLDER,
            TrackSelectionContext.ALBUM_DETAIL,
        )

        for (ctx in albumScopedContexts) {
            val plan = AureonViewModel.resolveDirectTrackPlaybackPlan(
                selectedTrack = likeAStone,
                contextTracks = listOf(likeAStone),
                context = ctx,
                allLibraryTracks = allTracks,
                orderedAlbums = albums,
            )
            assertEquals("Failed for $ctx", "alb_audioslave", plan.targetAlbumId)
            assertEquals("Failed for $ctx", 1, plan.targetAlbumIndex)
            assertEquals("Failed for $ctx", LibraryCategory.ALBUMS, plan.targetCategory)
            assertEquals("Failed for $ctx", 6, plan.queueTracks.size)
            assertEquals("Failed for $ctx", 4, plan.startIndex)
            assertEquals("Failed for $ctx", "as5", plan.queueTracks[plan.startIndex].id)
        }
    }

    @Test
    fun selectingFromFavoritesAndPlaylists_preservesContextQueueWhileFocusingOwningAlbum() {
        val (albums, allTracks) = buildSampleLibrary()
        val favList = listOf(
            allTracks.first { it.id == "z1" }, // Zeta
            allTracks.first { it.id == "as5" }, // Audioslave
        )

        val favPlan = AureonViewModel.resolveDirectTrackPlaybackPlan(
            selectedTrack = favList[1],
            contextTracks = favList,
            context = TrackSelectionContext.FAVORITES,
            allLibraryTracks = allTracks,
            orderedAlbums = albums,
        )
        assertEquals(listOf("z1", "as5"), favPlan.queueTracks.map { it.id })
        assertEquals(1, favPlan.startIndex)
        assertEquals("alb_audioslave", favPlan.targetAlbumId)
        assertEquals(1, favPlan.targetAlbumIndex)
        assertEquals(LibraryCategory.ALBUMS, favPlan.targetCategory)

        val playlistTracks = listOf(
            allTracks.first { it.id == "a2" },
            allTracks.first { it.id == "as5" },
            allTracks.first { it.id == "z1" },
        )
        val plPlan = AureonViewModel.resolveDirectTrackPlaybackPlan(
            selectedTrack = playlistTracks[2],
            contextTracks = playlistTracks,
            context = TrackSelectionContext.PLAYLIST,
            allLibraryTracks = allTracks,
            orderedAlbums = albums,
        )
        assertEquals(listOf("a2", "as5", "z1"), plPlan.queueTracks.map { it.id })
        assertEquals(2, plPlan.startIndex)
        assertEquals("alb_zeta", plPlan.targetAlbumId)
        assertEquals(2, plPlan.targetAlbumIndex)
    }

    @Test
    fun unknownAlbumTrack_fallsBackSafelyToUnknownAlbumGroup() {
        val albums = listOf(
            album("alb_1", "Known Album", "Artist 1"),
            album("unknown_album", "Álbum desconocido", "Desconocido"),
        )
        val orphanTrack = track(
            id = "orphan_1",
            albumId = "missing_id",
            albumTitle = "",
            title = "Loose Demo Recording",
            trackNumber = 1,
        )

        val plan = AureonViewModel.resolveDirectTrackPlaybackPlan(
            selectedTrack = orphanTrack,
            contextTracks = listOf(orphanTrack),
            context = TrackSelectionContext.GENERAL_SONGS,
            allLibraryTracks = listOf(orphanTrack),
            orderedAlbums = albums,
        )

        assertEquals("unknown_album", plan.targetAlbumId)
        assertEquals(1, plan.targetAlbumIndex)
        assertEquals(0, plan.startIndex)
        assertEquals(listOf("orphan_1"), plan.queueTracks.map { it.id })
    }

    @Test
    fun smartCarouselApproach_optimizesFarJumpsAndKeepsShortTransitionsDirect() {
        // Short move (<= 2.5): animate directly without snapping
        assertNull(
            AureonViewModel.computeSmartCarouselApproachStart(
                currentPosition = 3f,
                targetPosition = 5f,
                maxIndex = 50,
            )
        )

        // Far forward move (0 -> 200): snap to 198.5f then glide smoothly to 200f
        val forwardApproach = AureonViewModel.computeSmartCarouselApproachStart(
            currentPosition = 0f,
            targetPosition = 200f,
            maxIndex = 250,
        )
        assertNotNull(forwardApproach)
        assertEquals(198.5f, forwardApproach!!, 0.001f)

        // Far backward move (200 -> 2): snap to 3.5f then glide smoothly to 2f
        val backwardApproach = AureonViewModel.computeSmartCarouselApproachStart(
            currentPosition = 200f,
            targetPosition = 2f,
            maxIndex = 250,
        )
        assertNotNull(backwardApproach)
        assertEquals(3.5f, backwardApproach!!, 0.001f)
    }

    @Test
    fun directTrackSelectionWithShuffleOn_stillStartsOnExactTappedTrackIncludingTrack1() {
        val (albums, allTracks) = buildSampleLibrary()
        val audioslaveTracks = ContinuousPlaybackEngine.sortAlbumTracks(
            allTracks.filter { it.albumId == "alb_audioslave" }
        )

        val engine = ContinuousPlaybackEngine(Random(42))
        engine.updateLibrary(albums, allTracks)
        engine.updateShuffleEnabled(true)

        // Tap track #1 (index 0) directly while shuffle is ON -> must keep track #1 first!
        val plan = engine.loadQueue(
            tracks = audioslaveTracks,
            startIndex = 0,
            origin = SelectionOrigin.TRACK_DIRECT_SELECTION,
            keepStartTrackFirstWhenShuffled = true,
        )

        assertEquals(0, plan.startIndex)
        assertEquals("as1", plan.tracks[0].id)
        assertEquals(audioslaveTracks.size, plan.tracks.map { it.id }.distinct().size)
    }
}
