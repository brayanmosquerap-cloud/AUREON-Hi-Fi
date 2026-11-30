package com.example

import com.example.model.Playlist
import com.example.model.Track
import com.example.playback.AureonMediaLibraryTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests validating AureonMediaLibraryTree browse hierarchy logic,
 * voice/keyboard search ranking, context-aware album queue resolution, and pagination
 * used by Android Auto (USB & Wireless) MediaLibraryService.
 */
class AureonMediaLibraryTreeTest {

    private fun sampleTrack(
        id: String,
        title: String,
        albumId: String,
        albumTitle: String,
        artist: String,
        trackNumber: Int,
        discNumber: Int = 1,
        year: Int = 2020,
        isFavorite: Boolean = false,
        isDemo: Boolean = false,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        albumArtist = artist,
        albumId = albumId,
        albumTitle = albumTitle,
        genre = "Electronic",
        year = year,
        trackNumber = trackNumber,
        discNumber = discNumber,
        durationMs = 210_000L,
        contentUri = "content://media/external/audio/media/$id",
        artworkUri = null,
        fileName = "$title.flac",
        folderPath = "/Music/$albumTitle",
        dateAddedSec = 1_700_000_000L,
        isFavorite = isFavorite,
        isDemo = isDemo,
        isAvailable = true,
    )

    private fun sampleSnapshot(): AureonMediaLibraryTree.LibrarySnapshot {
        val tracks = listOf(
            sampleTrack("t2", "Starboy", "alb_starboy", "Starboy", "The Weeknd", trackNumber = 1, year = 2016, isFavorite = true),
            sampleTrack("t3", "Party Monster", "alb_starboy", "Starboy", "The Weeknd", trackNumber = 2, year = 2016),
            sampleTrack("t1", "Gasoline", "alb_dawn", "Dawn FM", "The Weeknd", trackNumber = 2, year = 2022),
            sampleTrack("t0", "Dawn FM", "alb_dawn", "Dawn FM", "The Weeknd", trackNumber = 1, year = 2022),
            sampleTrack("t4", "Instant Crush", "alb_ram", "Random Access Memories", "Daft Punk", trackNumber = 5, year = 2013, isFavorite = true),
            // Demo track should automatically be filtered out from Android Auto playable catalog
            sampleTrack("demo_1", "Preview Only", "alb_demo", "Demo Album", "Demo", trackNumber = 1, isDemo = true),
        )
        val playlists = listOf(
            Playlist(
                id = 7L,
                name = "Viaje Nocturno",
                createdAtMs = 1000L,
                trackIds = listOf("t2", "t4"),
            )
        )
        return AureonMediaLibraryTree.LibrarySnapshot.fromRaw(
            tracks = tracks,
            playlists = playlists,
            favoriteAlbumIds = setOf("alb_dawn"),
        )
    }

    @Test
    fun snapshotExcludesDemoTracksAndBuildsAlbumsAndArtists() {
        val snap = sampleSnapshot()
        assertEquals(5, snap.playableTracks.size)
        assertEquals(3, snap.albums.size)
        assertEquals(2, snap.artists.size)
        assertTrue(snap.playableTracks.none { it.isDemo })
    }

    @Test
    fun resolveAlbumOrdersTracksByDiscAndTrackNumber() {
        val snap = sampleSnapshot()
        val (tracks, startIdx) = AureonMediaLibraryTree.resolveTracksForMediaId(
            snapshot = snap,
            mediaId = AureonMediaLibraryTree.albumNodeId("alb_dawn"),
        )
        assertEquals(0, startIdx)
        assertEquals(listOf("t0", "t1"), tracks.map { it.id })
    }

    @Test
    fun resolveDirectTrackQueuesWholeAlbumStartingAtSelectedTrack() {
        val snap = sampleSnapshot()
        val (tracks, startIdx) = AureonMediaLibraryTree.resolveTracksForMediaId(
            snapshot = snap,
            mediaId = "t1", // Track #2 of Dawn FM
        )
        assertEquals(listOf("t0", "t1"), tracks.map { it.id })
        assertEquals(1, startIdx)
    }

    @Test
    fun resolvePlaylistAndFavoritesReturnExpectedTracks() {
        val snap = sampleSnapshot()
        val (playlistTracks, plStart) = AureonMediaLibraryTree.resolveTracksForMediaId(
            snapshot = snap,
            mediaId = AureonMediaLibraryTree.playlistNodeId(7L),
        )
        assertEquals(0, plStart)
        assertEquals(listOf("t2", "t4"), playlistTracks.map { it.id })

        val (favTracks, _) = AureonMediaLibraryTree.resolveTracksForMediaId(
            snapshot = snap,
            mediaId = AureonMediaLibraryTree.FAVORITES_ID,
        )
        // t2 & t4 are favorite tracks; t0 & t1 belong to favorite album alb_dawn
        assertEquals(setOf("t0", "t1", "t2", "t4"), favTracks.map { it.id }.toSet())
    }

    @Test
    fun voiceAndKeyboardSearchRanksExactMatchesAndFindsArtistsAlbumsAndPlaylists() {
        val snap = sampleSnapshot()

        val exactTitle = AureonMediaLibraryTree.searchPlayableTracks(snap, "Starboy")
        assertEquals("t2", exactTitle.first().id)

        val artistSearch = AureonMediaLibraryTree.searchPlayableTracks(snap, "Daft Punk")
        assertEquals(listOf("t4"), artistSearch.map { it.id })

        val playlistSearch = AureonMediaLibraryTree.searchPlayableTracks(snap, "Nocturno")
        assertEquals(listOf("t2", "t4"), playlistSearch.map { it.id })
    }

    @Test
    fun paginationHandlesBoundariesSafely() {
        val items = (0 until 10).toList()
        assertEquals(listOf(0, 1, 2, 3), AureonMediaLibraryTree.paginate(items, page = 0, pageSize = 4))
        assertEquals(listOf(4, 5, 6, 7), AureonMediaLibraryTree.paginate(items, page = 1, pageSize = 4))
        assertEquals(listOf(8, 9), AureonMediaLibraryTree.paginate(items, page = 2, pageSize = 4))
        assertEquals(emptyList<Int>(), AureonMediaLibraryTree.paginate(items, page = 3, pageSize = 4))
    }
}
