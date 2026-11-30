package com.example.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.database.AlbumPaletteEntity
import com.example.database.AureonDao
import com.example.database.FavoriteAlbumEntity
import com.example.database.FavoriteTrackEntity
import com.example.database.FolderConfigEntity
import com.example.database.PlaylistEntity
import com.example.database.TrackEntity
import com.example.library.LocalMusicScanner
import com.example.metadata.AudioMetadataExtractor
import com.example.metadata.LyricsLoader
import com.example.metadata.PaletteExtractor
import com.example.model.Album
import com.example.model.AlbumColorPalette
import com.example.model.AudioFolder
import com.example.model.AudioMetadata
import com.example.model.LyricsData
import com.example.model.Playlist
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MusicLibraryRepository(
    private val context: Context,
    private val dao: AureonDao,
    private val scanner: LocalMusicScanner,
    private val paletteExtractor: PaletteExtractor,
    private val metadataExtractor: AudioMetadataExtractor,
    private val lyricsLoader: LyricsLoader,
) {

    val favoriteTrackIds: Flow<Set<String>> = dao.observeFavoriteTrackIds().map { it.toSet() }
    val favoriteAlbumIds: Flow<Set<String>> = dao.observeFavoriteAlbumIds().map { it.toSet() }
    val folderConfigs: Flow<List<FolderConfigEntity>> = dao.observeFolderConfigs()

    val palettesMap: Flow<Map<String, AlbumColorPalette>> = dao.observeAllPalettes().map { list ->
        list.associate { it.albumId to it.toDomain() }
    }

    val tracksFlow: Flow<List<Track>> = combine(
        dao.observeAvailableTracks(),
        favoriteTrackIds,
        folderConfigs,
    ) { entities, favTracks, configs ->
        val excludedPaths = configs.filter { it.isExcluded }.map { it.pathOrUri }.toSet()
        entities
            .filterNot { it.folderPath in excludedPaths }
            .map { it.toDomain(isFavorite = it.id in favTracks) }
    }

    val foldersFlow: Flow<List<AudioFolder>> = combine(
        dao.observeAvailableTracks(),
        folderConfigs,
    ) { entities, configs ->
        val configByPath = configs.associateBy { it.pathOrUri }
        val grouped = entities.groupBy { it.folderPath }
        val folders = grouped.map { (path, list) ->
            val cfg = configByPath[path]
            AudioFolder(
                path = path,
                displayName = cfg?.displayName ?: path.substringAfterLast('/').ifBlank { path },
                trackCount = list.size,
                isExcluded = cfg?.isExcluded == true,
                isSafTree = cfg?.isSafTree == true,
                treeUri = if (cfg?.isSafTree == true) cfg.pathOrUri else null,
            )
        }.toMutableList()

        // Also include registered SAF trees even if currently empty
        configs.filter { it.isSafTree }.forEach { cfg ->
            if (folders.none { it.treeUri == cfg.pathOrUri || it.displayName == cfg.displayName }) {
                folders += AudioFolder(
                    path = cfg.pathOrUri,
                    displayName = cfg.displayName,
                    trackCount = 0,
                    isExcluded = cfg.isExcluded,
                    isSafTree = true,
                    treeUri = cfg.pathOrUri,
                )
            }
        }
        folders.sortedBy { it.displayName.lowercase() }
    }

    val playlistsFlow: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks(),
        dao.observeAvailableTracks(),
    ) { playlists, refs, tracks ->
        val refsByPlaylist = refs.groupBy { it.playlistId }
        val artByTrackId = tracks.associate { it.id to it.artworkUri }
        playlists.map { pl ->
            val trackIds = refsByPlaylist[pl.id]?.sortedBy { it.position }?.map { it.trackId }.orEmpty()
            val art = trackIds.firstNotNullOfOrNull { artByTrackId[it] }
            Playlist(
                id = pl.id,
                name = pl.name,
                createdAtMs = pl.createdAtMs,
                trackIds = trackIds,
                artworkUri = art,
            )
        }
    }

    /**
     * Full local scan combining MediaStore and persisted SAF folder trees.
     * Detects new files and marks deleted files unavailable without breaking playlists.
     */
    suspend fun scanFullLocalLibrary(): Int = withContext(Dispatchers.IO) {
        val mediaStoreTracks = scanner.scanMediaStore()
        val safTrees = dao.getFolderConfigsOnce().filter { it.isSafTree && !it.isExcluded }
        val safTracks = safTrees.flatMap { tree ->
            runCatching { scanner.scanSafTree(tree.pathOrUri) }.getOrDefault(emptyList())
        }

        val combined = (mediaStoreTracks + safTracks).distinctBy { it.id }
        if (combined.isNotEmpty()) {
            dao.upsertTracks(combined)
            // Chunk SQL IN clauses to avoid SQLite bind limits on very large libraries
            val presentSet = combined.map { it.id }.toSet()
            val existing = dao.getAllTracksOnce()
            val removedIds = existing.map { it.id }.filterNot { it in presentSet }
            if (removedIds.isNotEmpty()) {
                val updatedRemoved = existing.filter { it.id in removedIds }.map { it.copy(isAvailable = false) }
                dao.upsertTracks(updatedRemoved)
            }
            extractMissingPalettes(combined)
        } else {
            dao.markAllTracksUnavailable()
        }
        combined.size
    }

    suspend fun importSafFolder(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val doc = DocumentFile.fromTreeUri(context, treeUri)
        val displayName = doc?.name ?: "Carpeta musical"
        dao.upsertFolderConfig(
            FolderConfigEntity(
                pathOrUri = treeUri.toString(),
                displayName = displayName,
                isExcluded = false,
                isSafTree = true,
            )
        )
        val scanned = scanner.scanSafTree(treeUri.toString())
        if (scanned.isNotEmpty()) {
            dao.upsertTracks(scanned)
            extractMissingPalettes(scanned)
        }
        scanned.size
    }

    suspend fun importIndividualFiles(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        val scanned = scanner.scanImportedUris(uris)
        if (scanned.isNotEmpty()) {
            dao.upsertTracks(scanned)
            extractMissingPalettes(scanned)
        }
        scanned.size
    }

    suspend fun toggleFolderExcluded(folder: AudioFolder) = withContext(Dispatchers.IO) {
        dao.upsertFolderConfig(
            FolderConfigEntity(
                pathOrUri = folder.path,
                displayName = folder.displayName,
                isExcluded = !folder.isExcluded,
                isSafTree = folder.isSafTree,
            )
        )
    }

    suspend fun enrichTrackMetadataIfNeeded(track: Track): AudioMetadata = withContext(Dispatchers.IO) {
        if (track.isDemo || track.contentUri.isBlank()) return@withContext track.audioMetadata
        if (track.audioMetadata.sampleRateHz != null && track.audioMetadata.bitrateBps != null) {
            return@withContext track.audioMetadata
        }
        val extracted = metadataExtractor.extractMetadata(
            contentUri = Uri.parse(track.contentUri),
            fallbackMime = track.audioMetadata.mimeType,
            fallbackFileName = track.fileName,
            fallbackSizeBytes = track.audioMetadata.fileSizeBytes,
        )
        // Persist back to Room so future reads are instant
        val existing = dao.getAllTracksOnce().firstOrNull { it.id == track.id }
        if (existing != null) {
            dao.upsertTracks(
                listOf(
                    existing.copy(
                        formatLabel = extracted.formatLabel ?: existing.formatLabel,
                        codec = extracted.codec ?: existing.codec,
                        sampleRateHz = extracted.sampleRateHz ?: existing.sampleRateHz,
                        bitDepth = extracted.bitDepth ?: existing.bitDepth,
                        bitrateBps = extracted.bitrateBps ?: existing.bitrateBps,
                        channelCount = extracted.channelCount ?: existing.channelCount,
                        mimeType = extracted.mimeType ?: existing.mimeType,
                    )
                )
            )
        }
        extracted
    }

    suspend fun loadLyrics(track: Track): LyricsData? = lyricsLoader.loadLyricsForTrack(track)

    suspend fun toggleTrackFavorite(trackId: String, currentlyFavorite: Boolean) = withContext(Dispatchers.IO) {
        if (currentlyFavorite) {
            dao.removeFavoriteTrack(trackId)
        } else {
            dao.addFavoriteTrack(FavoriteTrackEntity(trackId = trackId))
        }
    }

    suspend fun toggleAlbumFavorite(albumId: String, currentlyFavorite: Boolean) = withContext(Dispatchers.IO) {
        if (currentlyFavorite) {
            dao.removeFavoriteAlbum(albumId)
        } else {
            dao.addFavoriteAlbum(FavoriteAlbumEntity(albumId = albumId))
        }
    }

    suspend fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()): Long =
        withContext(Dispatchers.IO) {
            val id = dao.insertPlaylist(PlaylistEntity(name = name.trim()))
            if (initialTrackIds.isNotEmpty()) {
                dao.replacePlaylistTracks(id, initialTrackIds)
            }
            id
        }

    suspend fun renamePlaylist(playlistId: Long, newName: String) = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deletePlaylistWithTracks(playlistId)
    }

    suspend fun addTracksToPlaylist(playlistId: Long, newTrackIds: List<String>) = withContext(Dispatchers.IO) {
        val current = dao.getPlaylistTracksOnce(playlistId).map { it.trackId }.toMutableList()
        newTrackIds.forEach { id ->
            if (id !in current) current.add(id)
        }
        dao.replacePlaylistTracks(playlistId, current)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, position: Int) = withContext(Dispatchers.IO) {
        val current = dao.getPlaylistTracksOnce(playlistId).map { it.trackId }.toMutableList()
        if (position in current.indices) {
            current.removeAt(position)
            dao.replacePlaylistTracks(playlistId, current)
        }
    }

    suspend fun reorderPlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val current = dao.getPlaylistTracksOnce(playlistId).map { it.trackId }.toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices && fromIndex != toIndex) {
            val moved = current.removeAt(fromIndex)
            current.add(toIndex, moved)
            dao.replacePlaylistTracks(playlistId, current)
        }
    }

    suspend fun savePlaybackQueue(trackIds: List<String>) = withContext(Dispatchers.IO) {
        dao.replaceSavedQueue(trackIds)
    }

    suspend fun getSavedQueueTrackIds(): List<String> = withContext(Dispatchers.IO) {
        dao.getSavedQueueOnce().map { it.trackId }
    }

    suspend fun clearCaches() = withContext(Dispatchers.IO) {
        scanner.clearArtworkCache()
        dao.clearPalettes()
    }

    fun getCacheSizeBytes(): Long = scanner.getArtworkCacheSizeBytes()

    private suspend fun extractMissingPalettes(tracks: List<TrackEntity>) {
        val distinctAlbums = tracks.groupBy { it.albumId }
        for ((albumId, albumTracks) in distinctAlbums) {
            if (dao.getPalette(albumId) != null) continue
            val sample = albumTracks.firstOrNull() ?: continue
            val palette = paletteExtractor.extractFromUri(
                artworkUri = sample.artworkUri,
                fallbackTrackUri = sample.contentUri,
            )
            dao.upsertPalette(palette.toEntity(albumId))
        }
    }

    private fun TrackEntity.toDomain(isFavorite: Boolean): Track = Track(
        id = id,
        contentUri = contentUri,
        title = title,
        artist = artist,
        albumArtist = albumArtist,
        albumId = albumId,
        albumTitle = albumTitle,
        trackNumber = trackNumber,
        discNumber = discNumber,
        year = year,
        genre = genre,
        durationMs = durationMs,
        dateAddedSec = dateAddedSec,
        fileName = fileName,
        folderPath = folderPath,
        artworkUri = artworkUri,
        audioMetadata = AudioMetadata(
            formatLabel = formatLabel,
            codec = codec,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateBps = bitrateBps,
            channelCount = channelCount,
            fileSizeBytes = fileSizeBytes,
            mimeType = mimeType,
        ),
        isFavorite = isFavorite,
        isAvailable = isAvailable,
        isDemo = false,
    )

    private fun AlbumPaletteEntity.toDomain(): AlbumColorPalette = AlbumColorPalette(
        dominantArgb = dominantArgb,
        secondaryArgb = secondaryArgb,
        darkArgb = darkArgb,
        vibrantArgb = vibrantArgb,
        onCardTextArgb = onCardTextArgb,
        onCardSecondaryTextArgb = onCardSecondaryTextArgb,
        spineBackgroundArgb = spineBackgroundArgb,
        onSpineTextArgb = onSpineTextArgb,
    )

    private fun AlbumColorPalette.toEntity(albumId: String): AlbumPaletteEntity = AlbumPaletteEntity(
        albumId = albumId,
        dominantArgb = dominantArgb,
        secondaryArgb = secondaryArgb,
        darkArgb = darkArgb,
        vibrantArgb = vibrantArgb,
        onCardTextArgb = onCardTextArgb,
        onCardSecondaryTextArgb = onCardSecondaryTextArgb,
        spineBackgroundArgb = spineBackgroundArgb,
        onSpineTextArgb = onSpineTextArgb,
    )
}
