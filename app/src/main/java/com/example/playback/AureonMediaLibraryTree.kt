package com.example.playback

import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import com.example.model.Album
import com.example.model.Artist
import com.example.model.Playlist
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.model.Track
import com.example.viewmodel.AureonViewModel

/**
 * Pure hierarchical Media3 browse & search tree for Android Auto and external MediaBrowser clients.
 * Exposes all 5 local library categories:
 * - Álbumes (grid)
 * - Canciones (list)
 * - Artistas (list)
 * - Playlists (list)
 * - Favoritos (list)
 * Uses stable IDs matching the phone/tablet catalog so playback state stays 100% synchronized.
 */
object AureonMediaLibraryTree {

    const val ROOT_ID = "aureon://root"
    const val ALBUMS_ID = "aureon://albums"
    const val SONGS_ID = "aureon://songs"
    const val ARTISTS_ID = "aureon://artists"
    const val PLAYLISTS_ID = "aureon://playlists"
    const val FAVORITES_ID = "aureon://favorites"

    const val ALBUM_PREFIX = "aureon://album/"
    const val ARTIST_PREFIX = "aureon://artist/"
    const val PLAYLIST_PREFIX = "aureon://playlist/"
    const val EXTRA_ALBUM_ID = "aureon_album_id"

    data class LibrarySnapshot(
        val tracks: List<Track>,
        val albums: List<Album>,
        val artists: List<Artist>,
        val playlists: List<Playlist>,
        val favoriteAlbumIds: Set<String>,
    ) {
        val playableTracks: List<Track> = tracks.filter { !it.isDemo && it.contentUri.isNotBlank() && it.isAvailable }
        val tracksById: Map<String, Track> = playableTracks.associateBy { it.id }

        companion object {
            fun fromRaw(
                tracks: List<Track>,
                playlists: List<Playlist>,
                favoriteAlbumIds: Set<String>,
                sortCriteria: SortCriteria = SortCriteria.YEAR,
                sortDirection: SortDirection = SortDirection.ASCENDING,
            ): LibrarySnapshot {
                val playable = tracks.filter { !it.isDemo && it.contentUri.isNotBlank() && it.isAvailable }
                val unsortedAlbums = AureonViewModel.buildAlbumsFromTracks(
                    tracks = playable,
                    palettes = emptyMap(),
                    favAlbumIds = favoriteAlbumIds,
                )
                val albums = AureonViewModel.sortAlbums(unsortedAlbums, sortCriteria, sortDirection)

                val trackCountByArtist = playable.groupingBy { it.albumArtist.ifBlank { it.artist } }.eachCount()
                val artists = albums.groupBy { it.artist }.map { (name, artistAlbums) ->
                    Artist(
                        name = name,
                        albumCount = artistAlbums.size,
                        trackCount = trackCountByArtist[name] ?: artistAlbums.sumOf { it.trackCount },
                        artworkUri = artistAlbums.firstNotNullOfOrNull { it.artworkUri },
                        albums = artistAlbums.sortedBy { it.year },
                    )
                }.sortedBy { it.name.lowercase() }

                return LibrarySnapshot(
                    tracks = playable,
                    albums = albums,
                    artists = artists,
                    playlists = playlists,
                    favoriteAlbumIds = favoriteAlbumIds,
                )
            }
        }
    }

    fun albumNodeId(albumId: String): String = "$ALBUM_PREFIX$albumId"
    fun artistNodeId(artistName: String): String = "$ARTIST_PREFIX$artistName"
    fun playlistNodeId(playlistId: Long): String = "$PLAYLIST_PREFIX$playlistId"

    fun <T> paginate(items: List<T>, page: Int, pageSize: Int): List<T> {
        if (items.isEmpty()) return emptyList()
        if (page < 0 || pageSize <= 0) return items
        val start = page.toLong() * pageSize.toLong()
        if (start >= items.size) return emptyList()
        val end = (start + pageSize.toLong()).coerceAtMost(items.size.toLong()).toInt()
        return items.subList(start.toInt(), end)
    }

    /**
     * Pure query matcher used for both Android Auto keyboard search and Google Assistant voice commands.
     */
    fun searchPlayableTracks(snapshot: LibrarySnapshot, rawQuery: String): List<Track> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return snapshot.playableTracks.take(50)

        val exactTitleMatches = snapshot.playableTracks.filter {
            it.title.equals(q, ignoreCase = true)
        }
        val titleMatches = snapshot.playableTracks.filter {
            it.title.contains(q, ignoreCase = true)
        }
        val albumMatches = snapshot.playableTracks.filter {
            it.albumTitle.contains(q, ignoreCase = true)
        }.sortedWith(compareBy({ it.albumTitle.lowercase() }, { it.discNumber }, { it.trackNumber }))

        val artistMatches = snapshot.playableTracks.filter {
            it.artist.contains(q, ignoreCase = true) || it.albumArtist.contains(q, ignoreCase = true)
        }
        val playlistMatches = snapshot.playlists
            .filter { it.name.contains(q, ignoreCase = true) }
            .flatMap { pl -> pl.trackIds.mapNotNull { snapshot.tracksById[it] } }

        return (exactTitleMatches + titleMatches + albumMatches + artistMatches + playlistMatches)
            .distinctBy { it.id }
            .take(80)
    }

    /**
     * Resolves a browsable or playable node ID into ordered playable tracks and start index.
     * Used when Android Auto or voice playback requests an album, playlist, artist, favorite, or track.
     */
    fun resolveTracksForMediaId(
        snapshot: LibrarySnapshot,
        mediaId: String,
    ): Pair<List<Track>, Int> {
        return when {
            mediaId == SONGS_ID -> snapshot.playableTracks to 0
            mediaId == FAVORITES_ID -> {
                val favTracks = snapshot.playableTracks.filter {
                    it.isFavorite || it.albumId in snapshot.favoriteAlbumIds
                }
                favTracks to 0
            }
            mediaId.startsWith(ALBUM_PREFIX) -> {
                val albumId = mediaId.removePrefix(ALBUM_PREFIX)
                val albumTracks = ContinuousPlaybackEngine.sortAlbumTracks(
                    snapshot.playableTracks.filter { it.albumId == albumId }
                )
                albumTracks to 0
            }
            mediaId.startsWith(ARTIST_PREFIX) -> {
                val artistName = mediaId.removePrefix(ARTIST_PREFIX)
                val artistTracks = snapshot.playableTracks
                    .filter { it.albumArtist.ifBlank { it.artist }.equals(artistName, ignoreCase = true) }
                    .sortedWith(
                        compareBy(
                            { it.year },
                            { it.albumTitle.lowercase() },
                            { if (it.discNumber > 0) it.discNumber else 1 },
                            { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE },
                            { it.title.ifBlank { it.fileName }.lowercase() },
                        )
                    )
                artistTracks to 0
            }
            mediaId.startsWith(PLAYLIST_PREFIX) -> {
                val plId = mediaId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()
                val pl = snapshot.playlists.firstOrNull { it.id == plId }
                val tracks = pl?.trackIds?.mapNotNull { snapshot.tracksById[it] }.orEmpty()
                tracks to 0
            }
            else -> {
                // Direct track ID: build its album queue starting at the requested track so
                // steering-wheel Next/Previous controls advance seamlessly through the album.
                val track = snapshot.tracksById[mediaId] ?: return emptyList<Track>() to 0
                val albumTracks = ContinuousPlaybackEngine.sortAlbumTracks(
                    snapshot.playableTracks.filter { it.albumId == track.albumId }
                )
                val idx = albumTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                if (albumTracks.isNotEmpty()) albumTracks to idx else listOf(track) to 0
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun buildRootMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
        }
        return MediaItem.Builder()
            .setMediaId(ROOT_ID)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("AUREON Hi-Fi")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    @OptIn(UnstableApi::class)
    fun buildRootParamsExtras(): Bundle = Bundle().apply {
        putBoolean("android.media.browse.SEARCH_SUPPORTED", true)
        putInt(
            MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
        )
        putInt(
            MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
        )
    }

    @OptIn(UnstableApi::class)
    fun getChildren(snapshot: LibrarySnapshot, parentId: String): List<MediaItem> {
        return when {
            parentId == ROOT_ID -> listOf(
                buildCategoryItem(
                    id = ALBUMS_ID,
                    title = "Álbumes",
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                    browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                ),
                buildCategoryItem(
                    id = SONGS_ID,
                    title = "Canciones",
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                    browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                ),
                buildCategoryItem(
                    id = ARTISTS_ID,
                    title = "Artistas",
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                    browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                ),
                buildCategoryItem(
                    id = PLAYLISTS_ID,
                    title = "Playlists",
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                    browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                ),
                buildCategoryItem(
                    id = FAVORITES_ID,
                    title = "Favoritos",
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                    browsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                ),
            )

            parentId == ALBUMS_ID -> snapshot.albums.map { buildAlbumItem(it) }

            parentId == SONGS_ID -> snapshot.playableTracks.map { buildTrackItem(it) }

            parentId == ARTISTS_ID -> snapshot.artists.map { buildArtistItem(it) }

            parentId == PLAYLISTS_ID -> snapshot.playlists.map { buildPlaylistItem(it) }

            parentId == FAVORITES_ID -> {
                val favTracks = snapshot.playableTracks.filter { it.isFavorite }
                val favAlbums = snapshot.albums.filter { it.isFavorite }
                favAlbums.map { buildAlbumItem(it) } + favTracks.map { buildTrackItem(it) }
            }

            parentId.startsWith(ALBUM_PREFIX) -> {
                val albumId = parentId.removePrefix(ALBUM_PREFIX)
                ContinuousPlaybackEngine.sortAlbumTracks(
                    snapshot.playableTracks.filter { it.albumId == albumId }
                ).map { buildTrackItem(it) }
            }

            parentId.startsWith(ARTIST_PREFIX) -> {
                val artistName = parentId.removePrefix(ARTIST_PREFIX)
                snapshot.albums
                    .filter { it.artist.equals(artistName, ignoreCase = true) }
                    .sortedBy { it.year }
                    .map { buildAlbumItem(it) }
            }

            parentId.startsWith(PLAYLIST_PREFIX) -> {
                val plId = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()
                val pl = snapshot.playlists.firstOrNull { it.id == plId }
                pl?.trackIds?.mapNotNull { snapshot.tracksById[it] }?.map { buildTrackItem(it) }.orEmpty()
            }

            else -> emptyList()
        }
    }

    @OptIn(UnstableApi::class)
    fun getItem(snapshot: LibrarySnapshot, mediaId: String): MediaItem? {
        return when {
            mediaId == ROOT_ID -> buildRootMediaItem()
            mediaId == ALBUMS_ID -> buildCategoryItem(
                ALBUMS_ID,
                "Álbumes",
                MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            )
            mediaId == SONGS_ID -> buildCategoryItem(
                SONGS_ID,
                "Canciones",
                MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            mediaId == ARTISTS_ID -> buildCategoryItem(
                ARTISTS_ID,
                "Artistas",
                MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            mediaId == PLAYLISTS_ID -> buildCategoryItem(
                PLAYLISTS_ID,
                "Playlists",
                MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            mediaId == FAVORITES_ID -> buildCategoryItem(
                FAVORITES_ID,
                "Favoritos",
                MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            mediaId.startsWith(ALBUM_PREFIX) -> {
                val albumId = mediaId.removePrefix(ALBUM_PREFIX)
                snapshot.albums.firstOrNull { it.id == albumId }?.let { buildAlbumItem(it) }
            }
            mediaId.startsWith(ARTIST_PREFIX) -> {
                val artistName = mediaId.removePrefix(ARTIST_PREFIX)
                snapshot.artists.firstOrNull { it.name.equals(artistName, ignoreCase = true) }
                    ?.let { buildArtistItem(it) }
            }
            mediaId.startsWith(PLAYLIST_PREFIX) -> {
                val plId = mediaId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()
                snapshot.playlists.firstOrNull { it.id == plId }?.let { buildPlaylistItem(it) }
            }
            else -> snapshot.tracksById[mediaId]?.let { buildTrackItem(it) }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildCategoryItem(
        id: String,
        title: String,
        mediaType: Int,
        browsableStyle: Int,
    ): MediaItem {
        val extras = Bundle().apply {
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, browsableStyle)
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun buildAlbumItem(album: Album): MediaItem {
        val subtitle = if (album.year > 0) "${album.artist} • ${album.year}" else album.artist
        val builder = MediaMetadata.Builder()
            .setTitle(album.title)
            .setArtist(album.artist)
            .setSubtitle(subtitle)
            .setAlbumTitle(album.title)
            .setIsBrowsable(true)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_ALBUM)
        if (album.year > 0) builder.setRecordingYear(album.year)
        album.artworkUri?.takeIf { it.isNotBlank() }?.let { builder.setArtworkUri(Uri.parse(it)) }

        return MediaItem.Builder()
            .setMediaId(albumNodeId(album.id))
            .setMediaMetadata(builder.build())
            .build()
    }

    private fun buildArtistItem(artist: Artist): MediaItem {
        val builder = MediaMetadata.Builder()
            .setTitle(artist.name)
            .setArtist(artist.name)
            .setIsBrowsable(true)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_ARTIST)
        artist.artworkUri?.takeIf { it.isNotBlank() }?.let { builder.setArtworkUri(Uri.parse(it)) }

        return MediaItem.Builder()
            .setMediaId(artistNodeId(artist.name))
            .setMediaMetadata(builder.build())
            .build()
    }

    private fun buildPlaylistItem(playlist: Playlist): MediaItem {
        val builder = MediaMetadata.Builder()
            .setTitle(playlist.name)
            .setIsBrowsable(true)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
        playlist.artworkUri?.takeIf { it.isNotBlank() }?.let { builder.setArtworkUri(Uri.parse(it)) }

        return MediaItem.Builder()
            .setMediaId(playlistNodeId(playlist.id))
            .setMediaMetadata(builder.build())
            .build()
    }

    fun buildTrackItem(track: Track): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_ALBUM_ID, track.albumId)
        }
        val builder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.albumTitle)
            .setAlbumArtist(track.albumArtist)
            .setGenre(track.genre)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setExtras(extras)
        if (track.trackNumber > 0) builder.setTrackNumber(track.trackNumber)
        if (track.discNumber > 0) builder.setDiscNumber(track.discNumber)
        if (track.year > 0) builder.setRecordingYear(track.year)
        track.artworkUri?.takeIf { it.isNotBlank() }?.let { builder.setArtworkUri(Uri.parse(it)) }

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(track.contentUri))
            .setMediaMetadata(builder.build())
            .build()
    }
}
