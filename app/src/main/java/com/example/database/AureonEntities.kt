package com.example.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val albumId: String,
    val albumTitle: String,
    val trackNumber: Int,
    val discNumber: Int,
    val year: Int,
    val genre: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val fileName: String,
    val folderPath: String,
    val artworkUri: String?,
    val formatLabel: String?,
    val codec: String?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val bitrateBps: Int?,
    val channelCount: Int?,
    val fileSizeBytes: Long?,
    val mimeType: String?,
    val isAvailable: Boolean = true,
)

@Entity(tableName = "album_palettes")
data class AlbumPaletteEntity(
    @PrimaryKey val albumId: String,
    val dominantArgb: Int,
    val secondaryArgb: Int,
    val darkArgb: Int,
    val vibrantArgb: Int,
    val onCardTextArgb: Int,
    val onCardSecondaryTextArgb: Int,
    val spineBackgroundArgb: Int,
    val onSpineTextArgb: Int,
    val extractedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val trackId: String,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "favorite_albums")
data class FavoriteAlbumEntity(
    @PrimaryKey val albumId: String,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
)

@Entity(tableName = "folder_configs")
data class FolderConfigEntity(
    @PrimaryKey val pathOrUri: String,
    val displayName: String,
    val isExcluded: Boolean = false,
    val isSafTree: Boolean = false,
)

@Entity(tableName = "saved_queue")
data class SavedQueueItemEntity(
    @PrimaryKey val position: Int,
    val trackId: String,
)
