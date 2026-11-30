package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        AlbumPaletteEntity::class,
        FavoriteTrackEntity::class,
        FavoriteAlbumEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        FolderConfigEntity::class,
        SavedQueueItemEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AureonDatabase : RoomDatabase() {
    abstract fun aureonDao(): AureonDao

    companion object {
        @Volatile
        private var INSTANCE: AureonDatabase? = null

        fun getInstance(context: Context): AureonDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AureonDatabase::class.java,
                    "aureon_hifi.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
