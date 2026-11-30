package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AureonDao {

    // Tracks
    @Query("SELECT * FROM tracks WHERE isAvailable = 1")
    fun observeAvailableTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isAvailable = 0 WHERE id NOT IN (:presentIds)")
    suspend fun markMissingTracksUnavailable(presentIds: List<String>)

    @Query("UPDATE tracks SET isAvailable = 0")
    suspend fun markAllTracksUnavailable()

    @Query("DELETE FROM tracks WHERE isAvailable = 0")
    suspend fun purgeUnavailableTracks()

    @Query("DELETE FROM tracks")
    suspend fun clearAllTracks()

    // Palettes
    @Query("SELECT * FROM album_palettes")
    fun observeAllPalettes(): Flow<List<AlbumPaletteEntity>>

    @Query("SELECT * FROM album_palettes WHERE albumId = :albumId LIMIT 1")
    suspend fun getPalette(albumId: String): AlbumPaletteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPalette(palette: AlbumPaletteEntity)

    @Query("DELETE FROM album_palettes")
    suspend fun clearPalettes()

    // Favorite tracks
    @Query("SELECT trackId FROM favorite_tracks")
    fun observeFavoriteTrackIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteTrack(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun removeFavoriteTrack(trackId: String)

    // Favorite albums
    @Query("SELECT albumId FROM favorite_albums")
    fun observeFavoriteAlbumIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteAlbum(entity: FavoriteAlbumEntity)

    @Query("DELETE FROM favorite_albums WHERE albumId = :albumId")
    suspend fun removeFavoriteAlbum(albumId: String)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistTracksOnce(playlistId: Long): List<PlaylistTrackCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(refs: List<PlaylistTrackCrossRef>)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<String>) {
        clearPlaylistTracks(playlistId)
        val refs = trackIds.mapIndexed { index, trackId ->
            PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = index)
        }
        if (refs.isNotEmpty()) {
            insertPlaylistTracks(refs)
        }
    }

    @Transaction
    suspend fun deletePlaylistWithTracks(playlistId: Long) {
        clearPlaylistTracks(playlistId)
        deletePlaylist(playlistId)
    }

    // Folders & SAF trees
    @Query("SELECT * FROM folder_configs")
    fun observeFolderConfigs(): Flow<List<FolderConfigEntity>>

    @Query("SELECT * FROM folder_configs")
    suspend fun getFolderConfigsOnce(): List<FolderConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolderConfig(config: FolderConfigEntity)

    @Query("DELETE FROM folder_configs WHERE pathOrUri = :pathOrUri")
    suspend fun deleteFolderConfig(pathOrUri: String)

    // Saved Queue
    @Query("SELECT * FROM saved_queue ORDER BY position ASC")
    suspend fun getSavedQueueOnce(): List<SavedQueueItemEntity>

    @Query("DELETE FROM saved_queue")
    suspend fun clearSavedQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedQueue(items: List<SavedQueueItemEntity>)

    @Transaction
    suspend fun replaceSavedQueue(trackIds: List<String>) {
        clearSavedQueue()
        if (trackIds.isNotEmpty()) {
            insertSavedQueue(
                trackIds.mapIndexed { index, id -> SavedQueueItemEntity(position = index, trackId = id) }
            )
        }
    }
}
