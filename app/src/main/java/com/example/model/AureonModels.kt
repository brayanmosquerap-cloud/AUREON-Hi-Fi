package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class AudioMetadata(
    val formatLabel: String? = null,      // e.g. "FLAC", "WAV", "MP3", "OPUS", "AAC", "ALAC"
    val codec: String? = null,            // e.g. "audio/flac", "audio/mpeg"
    val sampleRateHz: Int? = null,        // e.g. 44100, 96000
    val bitDepth: Int? = null,            // e.g. 16, 24, 32 (only when verifiable)
    val bitrateBps: Int? = null,          // e.g. 320000
    val channelCount: Int? = null,        // e.g. 2
    val fileSizeBytes: Long? = null,
    val mimeType: String? = null,
) {
    /**
     * Builds a truthful audiophile badge strictly from verified properties.
     * Returns null if no technical metadata is available.
     */
    fun buildTechnicalBadge(): String? {
        val fmt = formatLabel?.takeIf { it.isNotBlank() } ?: return null
        val detail = when {
            bitDepth != null && sampleRateHz != null && sampleRateHz >= 48_000 ->
                "${bitDepth} bit · ${formatSampleRate(sampleRateHz)}"
            bitDepth != null ->
                "$bitDepth bit"
            sampleRateHz != null && (fmt == "WAV" || fmt == "FLAC" || fmt == "ALAC") ->
                formatSampleRate(sampleRateHz)
            bitrateBps != null && bitrateBps > 0 ->
                "${bitrateBps / 1000} kbps"
            sampleRateHz != null ->
                formatSampleRate(sampleRateHz)
            else -> null
        }
        return if (detail != null) "$fmt · $detail" else fmt
    }

    private fun formatSampleRate(hz: Int): String {
        val khz = hz / 1000.0
        return if (hz % 1000 == 0) {
            "${hz / 1000} kHz"
        } else {
            String.format(java.util.Locale.US, "%.1f kHz", khz)
        }
    }
}

@Immutable
data class Track(
    val id: String,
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
    val audioMetadata: AudioMetadata = AudioMetadata(),
    val isFavorite: Boolean = false,
    val isAvailable: Boolean = true,
    val isDemo: Boolean = false,
)

@Immutable
data class AlbumColorPalette(
    val dominantArgb: Int,
    val secondaryArgb: Int,
    val darkArgb: Int,
    val vibrantArgb: Int,
    val onCardTextArgb: Int,
    val onCardSecondaryTextArgb: Int,
    val spineBackgroundArgb: Int,
    val onSpineTextArgb: Int,
) {
    companion object {
        val Default = AlbumColorPalette(
            dominantArgb = 0xFF1C2333.toInt(),
            secondaryArgb = 0xFF2B354D.toInt(),
            darkArgb = 0xFF121620.toInt(),
            vibrantArgb = 0xFF5D4BE0.toInt(),
            onCardTextArgb = 0xFFF5F5F5.toInt(),
            onCardSecondaryTextArgb = 0xFFB8BCC6.toInt(),
            spineBackgroundArgb = 0xFF22242C.toInt(),
            onSpineTextArgb = 0xFFF2F2F5.toInt(),
        )
    }
}

@Immutable
data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val genre: String,
    val dateAddedSec: Long,
    val artworkUri: String?,
    val trackCount: Int,
    val totalDurationMs: Long,
    val palette: AlbumColorPalette = AlbumColorPalette.Default,
    val isFavorite: Boolean = false,
    val isDemo: Boolean = false,
    val demoSeed: Int = 0,
)

@Immutable
data class Artist(
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
    val artworkUri: String?,
    val albums: List<Album>,
)

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val trackIds: List<String>,
    val artworkUri: String? = null,
)

@Immutable
data class AudioFolder(
    val path: String,
    val displayName: String,
    val trackCount: Int,
    val isExcluded: Boolean,
    val isSafTree: Boolean = false,
    val treeUri: String? = null,
)

enum class RepeatMode {
    OFF,
    ONE,
    ALL
}

@Immutable
data class PlaybackState(
    val playingAlbumId: String? = null,
    val currentTrackId: String? = null,
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val activeAudioFormat: AudioMetadata? = null,
    val audioSessionId: Int = 0,
    val playbackError: String? = null,
)

enum class SortCriteria(val label: String) {
    ALBUM_NAME("Álbum"),
    ARTIST_NAME("Artista"),
    YEAR("Año"),
    DATE_ADDED("Fecha")
}

enum class SortDirection(val label: String) {
    ASCENDING("Ascendente"),
    DESCENDING("Descendente")
}

enum class LibraryCategory(
    val stableId: String,
    val label: String,
    val isAlwaysVisible: Boolean,
) {
    SONGS(
        stableId = "top_songs",
        label = "Canciones",
        isAlwaysVisible = false,
    ),
    ALBUMS(
        stableId = "top_albums",
        label = "Álbumes",
        isAlwaysVisible = true,
    ),
    ARTISTS(
        stableId = "top_artists",
        label = "Artistas",
        isAlwaysVisible = false,
    ),
    PLAYLISTS(
        stableId = "top_playlists",
        label = "Playlists",
        isAlwaysVisible = false,
    ),
    FAVORITES(
        stableId = "top_favorites",
        label = "Favoritos",
        isAlwaysVisible = false,
    ),
    FOLDERS(
        stableId = "top_folders",
        label = "Carpetas",
        isAlwaysVisible = false,
    ),
    SETTINGS(
        stableId = "top_settings",
        label = "Configuración",
        isAlwaysVisible = true,
    );

    companion object {
        fun fromStableId(id: String): LibraryCategory? = entries.firstOrNull { it.stableId == id }
    }
}

/**
 * Persisted visibility preferences for AUREON Hi-Fi's unified customizable top navigation bar.
 * ALBUMS and SETTINGS are permanently visible; SONGS, ARTISTS, PLAYLISTS, FAVORITES, and FOLDERS
 * can be toggled by the user. Search remains an independent fixed top-left button.
 */
@Immutable
data class TopNavigationPreferences(
    val hiddenCategoryIds: Set<String> = emptySet(),
) {
    fun isVisible(category: LibraryCategory): Boolean {
        if (category.isAlwaysVisible) return true
        return category.stableId !in hiddenCategoryIds
    }

    fun visibleCategories(): List<LibraryCategory> =
        LibraryCategory.entries.filter { isVisible(it) }

    fun withVisibility(category: LibraryCategory, visible: Boolean): TopNavigationPreferences {
        if (category.isAlwaysVisible) return this
        val nextHidden = if (visible) {
            hiddenCategoryIds - category.stableId
        } else {
            hiddenCategoryIds + category.stableId
        }
        return copy(hiddenCategoryIds = nextHidden)
    }

    companion object {
        val Default = TopNavigationPreferences(hiddenCategoryIds = emptySet())

        fun sanitizeHiddenIds(rawIds: Set<String>): Set<String> {
            val customizableIds = LibraryCategory.entries
                .filter { !it.isAlwaysVisible }
                .map { it.stableId }
                .toSet()
            return rawIds.intersect(customizableIds)
        }

        /**
         * Migrates legacy sidebar visibility keys ("sidebar_favorites", "sidebar_folders")
         * to the unified top navigation keys while discarding obsolete sidebar-only keys.
         */
        fun migrateFromLegacySidebarHiddenIds(legacySidebarHiddenIds: Set<String>): Set<String> {
            val mapped = buildSet {
                if ("sidebar_favorites" in legacySidebarHiddenIds) {
                    add(LibraryCategory.FAVORITES.stableId)
                }
                if ("sidebar_folders" in legacySidebarHiddenIds) {
                    add(LibraryCategory.FOLDERS.stableId)
                }
            }
            return sanitizeHiddenIds(mapped)
        }
    }
}

sealed interface LibraryStatus {
    data object Loading : LibraryStatus
    data object Scanning : LibraryStatus
    data object PermissionRequired : LibraryStatus
    data object Empty : LibraryStatus
    data class Ready(val isDemoMode: Boolean = false) : LibraryStatus
    data class Error(val message: String) : LibraryStatus
}

@Immutable
data class LyricLine(
    val timestampMs: Long?,
    val text: String,
)

@Immutable
data class LyricsData(
    val trackId: String,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val sourceLabel: String,
)

@Immutable
data class EqualizerBand(
    val index: Short,
    val centerFreqMilliHz: Int,
    val minLevelMb: Short,
    val maxLevelMb: Short,
    val currentLevelMb: Short,
) {
    val freqLabel: String
        get() {
            val hz = centerFreqMilliHz / 1000
            return if (hz >= 1000) {
                val khz = hz / 1000.0
                if (hz % 1000 == 0) "${hz / 1000} kHz"
                else String.format(java.util.Locale.US, "%.1f kHz", khz)
            } else {
                "$hz Hz"
            }
        }
}

enum class EqualizerPreset(val label: String) {
    FLAT("Plano"),
    ROCK("Rock"),
    POP("Pop"),
    JAZZ("Jazz"),
    ELECTRONIC("Electrónica"),
    CLASSICAL("Clásica"),
    BASS("Graves"),
    VOCAL("Vocal"),
    CUSTOM("Personalizado")
}

@Immutable
data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val audioSessionId: Int = 0,
    val bands: List<EqualizerBand> = emptyList(),
    val activePreset: EqualizerPreset = EqualizerPreset.FLAT,
    val statusMessage: String? = null,
)

@Immutable
data class OutputDeviceInfo(
    val name: String,
    val typeLabel: String,
    val isUsbDac: Boolean = false,
    val isBluetooth: Boolean = false,
    val isWiredHeadset: Boolean = false,
    val sampleRatesHz: List<Int> = emptyList(),
)

sealed interface AlbumSelectionPhase {
    data object Idle : AlbumSelectionPhase
    data object Exploring : AlbumSelectionPhase
    data class Transitioning(val targetAlbumId: String) : AlbumSelectionPhase
    data class Confirmed(val albumId: String) : AlbumSelectionPhase
}

/**
 * User-selectable interface layout mode persisted in DataStore.
 * Android Auto is deliberately excluded because its presentation is controlled externally by the system.
 */
enum class InterfaceModePreference(
    val label: String,
    val description: String,
) {
    AUTO(
        label = "Automático",
        description = "Adapta la interfaz al tamaño, orientación y características del dispositivo.",
    ),
    PHONE(
        label = "Celular",
        description = "Utiliza la distribución optimizada para teléfonos.",
    ),
    TABLET(
        label = "Tablet",
        description = "Utiliza la distribución tipo vinilos para pantallas amplias.",
    ),
    CAR(
        label = "Automóvil",
        description = "Utiliza la interfaz panorámica adaptada para radios Android nativas.",
    ),
}

/**
 * Distinguishes the origin of album/track selection updates so only intentional
 * user selections trigger auto-play and external/Android Auto changes never loop.
 */
enum class SelectionOrigin {
    USER_GESTURE,
    USER_TAP,
    TRACK_DIRECT_SELECTION,
    SKIP_NEXT,
    SKIP_PREVIOUS,
    TRACK_AUTO_ADVANCE,
    EXTERNAL_MEDIA_CONTROL,
    ANDROID_AUTO,
    STATE_RESTORATION,
    ORIENTATION_OR_MODE_CHANGE,
}

/**
 * Identifies the UI section from which a user explicitly tapped a track to play,
 * governing queue preservation (album sequence vs. playlist/favorites sequence).
 */
enum class TrackSelectionContext {
    GENERAL_SONGS,
    ALBUM_DETAIL,
    SEARCH,
    ARTIST,
    FOLDER,
    FAVORITES,
    PLAYLIST,
}

@Immutable
data class AppearancePreferences(
    val amoledMode: Boolean = true,
    val dynamicColorsEnabled: Boolean = true,
    val manualAccentArgb: Int = DEFAULT_MANUAL_ACCENT_ARGB,
    val lastCustomAccentArgb: Int = DEFAULT_MANUAL_ACCENT_ARGB,
    val topNavigationPreferences: TopNavigationPreferences = TopNavigationPreferences.Default,
    val interfaceMode: InterfaceModePreference = InterfaceModePreference.AUTO,
) {
    companion object {
        const val DEFAULT_MANUAL_ACCENT_ARGB: Int = 0xFF7955DC.toInt() // Violeta
        val Default = AppearancePreferences()
    }
}

@Immutable
data class UserPreferences(
    // Apariencia, interfaz adaptativa, personalización cromática y navegación superior
    val appearance: AppearancePreferences = AppearancePreferences.Default,
    // Ordenamiento persistido
    val sortCriteria: SortCriteria = SortCriteria.YEAR,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    // Audio y reproducción
    val equalizerEnabled: Boolean = false,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.FLAT,
    val customEqLevelsMb: List<Short> = emptyList(),
    val gaplessEnabled: Boolean = true,
    val autoPlayOnAlbumSelect: Boolean = true,
) {
    val amoledMode: Boolean get() = appearance.amoledMode
    val dynamicColorsEnabled: Boolean get() = appearance.dynamicColorsEnabled
    val topNavigationPreferences: TopNavigationPreferences get() = appearance.topNavigationPreferences
    val interfaceMode: InterfaceModePreference get() = appearance.interfaceMode
}
