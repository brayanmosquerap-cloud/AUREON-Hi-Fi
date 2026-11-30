package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.audio.AudioOutputInspector
import com.example.audio.AureonEqualizerController
import com.example.database.AureonDatabase
import com.example.library.LocalMusicScanner
import com.example.metadata.AudioMetadataExtractor
import com.example.metadata.LyricsLoader
import com.example.metadata.PaletteExtractor
import com.example.playback.PlaybackController
import com.example.repository.MusicLibraryRepository
import com.example.settings.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AureonAppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AureonDatabase = AureonDatabase.getInstance(application)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)
    val metadataExtractor: AudioMetadataExtractor = AudioMetadataExtractor(application)
    val paletteExtractor: PaletteExtractor = PaletteExtractor(application)
    val lyricsLoader: LyricsLoader = LyricsLoader(application)
    val scanner: LocalMusicScanner = LocalMusicScanner(application, metadataExtractor)

    val libraryRepository: MusicLibraryRepository = MusicLibraryRepository(
        context = application,
        dao = database.aureonDao(),
        scanner = scanner,
        paletteExtractor = paletteExtractor,
        metadataExtractor = metadataExtractor,
        lyricsLoader = lyricsLoader,
    )

    val playbackController: PlaybackController = PlaybackController(
        context = application,
        onQueuePersisted = { ids ->
            appScope.launch { libraryRepository.savePlaybackQueue(ids) }
        },
    )

    val equalizerController: AureonEqualizerController = AureonEqualizerController()
    val audioOutputInspector: AudioOutputInspector = AudioOutputInspector(application)
}

class AureonApplication : Application(), ImageLoaderFactory {

    lateinit var container: AureonAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AureonAppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_album_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
