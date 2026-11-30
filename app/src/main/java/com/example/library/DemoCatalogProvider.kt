package com.example.library

import com.example.model.Album
import com.example.model.AlbumColorPalette
import com.example.model.AudioMetadata
import com.example.model.Track

/**
 * Strictly opt-in visual preview catalog used ONLY when the user explicitly activates
 * "Modo de demostración visual" on an empty library. Never mixed with real device music
 * and never uses fake playback timers.
 */
object DemoCatalogProvider {

    data class DemoCatalog(
        val albums: List<Album>,
        val tracks: List<Track>,
    )

    fun createPreviewCatalog(): DemoCatalog {
        data class Spec(
            val id: String,
            val title: String,
            val artist: String,
            val year: Int,
            val genre: String,
            val trackTitles: List<String>,
            val palette: AlbumColorPalette,
            val seed: Int,
        )

        val specs = listOf(
            Spec(
                id = "demo_nocturne_2012",
                title = "Nocturne Tape",
                artist = "Sora Valen",
                year = 2012,
                genre = "Ambient / Neo-Soul",
                trackTitles = listOf("Ivory Static", "Warm Tape Drift", "Quiet Meridian", "Velvet Dusk", "Afterglow Study"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF7B6752.toInt(),
                    secondaryArgb = 0xFF5A4A3A.toInt(),
                    darkArgb = 0xFF282018.toInt(),
                    vibrantArgb = 0xFFD4B596.toInt(),
                    onCardTextArgb = 0xFFF7F5F2.toInt(),
                    onCardSecondaryTextArgb = 0xFFD9CFC5.toInt(),
                    spineBackgroundArgb = 0xFFCDB499.toInt(),
                    onSpineTextArgb = 0xFF191614.toInt(),
                ),
                seed = 1,
            ),
            Spec(
                id = "demo_analog_2013",
                title = "Analog Horizon",
                artist = "Daft Monolith",
                year = 2013,
                genre = "Electronic",
                trackTitles = listOf("Chrome Overture", "Pulse 88", "Mirror Circuit", "Glass Touch", "Midnight Signal", "Final Relay"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF2C2D33.toInt(),
                    secondaryArgb = 0xFF3E404A.toInt(),
                    darkArgb = 0xFF141519.toInt(),
                    vibrantArgb = 0xFF9EA4B8.toInt(),
                    onCardTextArgb = 0xFFF5F5F7.toInt(),
                    onCardSecondaryTextArgb = 0xFFB8BCC6.toInt(),
                    spineBackgroundArgb = 0xFF383A40.toInt(),
                    onSpineTextArgb = 0xFFF5F5F7.toInt(),
                ),
                seed = 2,
            ),
            Spec(
                id = "demo_crimson_2015",
                title = "Afterglow Sessions",
                artist = "Kaelen Noir",
                year = 2015,
                genre = "Synthwave",
                trackTitles = listOf("Red Neon Echo", "City Rain 3AM", "Velvet Highway", "Heartline", "Crimson Fade"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF641522.toInt(),
                    secondaryArgb = 0xFF841C2E.toInt(),
                    darkArgb = 0xFF2B070E.toInt(),
                    vibrantArgb = 0xFFE63956.toInt(),
                    onCardTextArgb = 0xFFF7F5F5.toInt(),
                    onCardSecondaryTextArgb = 0xFFD8B8BE.toInt(),
                    spineBackgroundArgb = 0xFF7B1626.toInt(),
                    onSpineTextArgb = 0xFFF7F5F5.toInt(),
                ),
                seed = 3,
            ),
            Spec(
                id = "demo_crimson_star_2016",
                title = "Starlight Drive",
                artist = "Kaelen Noir",
                year = 2016,
                genre = "R&B / Electronic",
                trackTitles = listOf("Starlight Prelude", "Cobalt Night", "Ruby Haze", "Electric Silence", "False Horizon", "Sidewalk Gold"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF560E1C.toInt(),
                    secondaryArgb = 0xFF781529.toInt(),
                    darkArgb = 0xFF26050C.toInt(),
                    vibrantArgb = 0xFFE32B4F.toInt(),
                    onCardTextArgb = 0xFFF7F5F5.toInt(),
                    onCardSecondaryTextArgb = 0xFFDFC1C7.toInt(),
                    spineBackgroundArgb = 0xFF6B1222.toInt(),
                    onSpineTextArgb = 0xFFF7F5F5.toInt(),
                ),
                seed = 4,
            ),
            Spec(
                id = "demo_midnight_fm_2022",
                title = "Midnight FM",
                artist = "Kaelen Noir",
                year = 2022,
                genre = "Synth-Pop",
                trackTitles = listOf("103.5 Prelude", "Blue Static", "Out of Phase", "Phantom Radio", "Less Than Zero Gravity", "Sign Off"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF153E66.toInt(),
                    secondaryArgb = 0xFF1D5285.toInt(),
                    darkArgb = 0xFF0A1F34.toInt(),
                    vibrantArgb = 0xFF4BA3F5.toInt(),
                    onCardTextArgb = 0xFFF5F7FA.toInt(),
                    onCardSecondaryTextArgb = 0xFFBED2E6.toInt(),
                    spineBackgroundArgb = 0xFF184572.toInt(),
                    onSpineTextArgb = 0xFFF5F7FA.toInt(),
                ),
                seed = 5,
            ),
            Spec(
                id = "demo_velvet_deluxe_2023",
                title = "Violet Shadows",
                artist = "Mira Solis",
                year = 2023,
                genre = "Dream Pop",
                trackTitles = listOf("Ultraviolet", "Distant Room", "Silk Reverie", "Lunar Tide", "Prism"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF3E1C54.toInt(),
                    secondaryArgb = 0xFF572875.toInt(),
                    darkArgb = 0xFF1B0A26.toInt(),
                    vibrantArgb = 0xFFA66DF0.toInt(),
                    onCardTextArgb = 0xFFF6F2FA.toInt(),
                    onCardSecondaryTextArgb = 0xFFD2C3DF.toInt(),
                    spineBackgroundArgb = 0xFF471F61.toInt(),
                    onSpineTextArgb = 0xFFF6F2FA.toInt(),
                ),
                seed = 6,
            ),
            Spec(
                id = "demo_emerald_2024",
                title = "Emerald Coast",
                artist = "Nadia K.",
                year = 2024,
                genre = "Jazz Fusion",
                trackTitles = listOf("Cedar Mist", "Green Lamp", "Harbor Brass", "Rain on Vinyl", "Late Ferry"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF134B3D.toInt(),
                    secondaryArgb = 0xFF1C6653.toInt(),
                    darkArgb = 0xFF09241D.toInt(),
                    vibrantArgb = 0xFF47C7A3.toInt(),
                    onCardTextArgb = 0xFFF3FAF8.toInt(),
                    onCardSecondaryTextArgb = 0xFFB8D8CF.toInt(),
                    spineBackgroundArgb = 0xFF155243.toInt(),
                    onSpineTextArgb = 0xFFF3FAF8.toInt(),
                ),
                seed = 7,
            ),
            Spec(
                id = "demo_monochrome_2025",
                title = "House of Glass",
                artist = "Elias Vane",
                year = 2025,
                genre = "Minimal Piano",
                trackTitles = listOf("Silver Prelude", "White Room", "Paper Echoes", "Quiet Stairs"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF585A60.toInt(),
                    secondaryArgb = 0xFF70737A.toInt(),
                    darkArgb = 0xFF232428.toInt(),
                    vibrantArgb = 0xFFC4C8D0.toInt(),
                    onCardTextArgb = 0xFFF5F5F7.toInt(),
                    onCardSecondaryTextArgb = 0xFFD2D4D9.toInt(),
                    spineBackgroundArgb = 0xFFB6B8BE.toInt(),
                    onSpineTextArgb = 0xFF151618.toInt(),
                ),
                seed = 8,
            ),
            Spec(
                id = "demo_obsidian_2025",
                title = "Trilogy Archive",
                artist = "Elias Vane",
                year = 2025,
                genre = "Downtempo",
                trackTitles = listOf("Chapter I", "Chapter II", "Chapter III", "Coda"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF28282D.toInt(),
                    secondaryArgb = 0xFF3A3A42.toInt(),
                    darkArgb = 0xFF121215.toInt(),
                    vibrantArgb = 0xFF8E909E.toInt(),
                    onCardTextArgb = 0xFFF5F5F7.toInt(),
                    onCardSecondaryTextArgb = 0xFFB4B6C0.toInt(),
                    spineBackgroundArgb = 0xFF313137.toInt(),
                    onSpineTextArgb = 0xFFF5F5F7.toInt(),
                ),
                seed = 9,
            ),
            Spec(
                id = "demo_amber_2026",
                title = "Copper Melancholy",
                artist = "Ronan Vega",
                year = 2026,
                genre = "Acoustic / Folk",
                trackTitles = listOf("Rust & Ember", "Autumn Porch", "Warm Strings", "Last Light"),
                palette = AlbumColorPalette(
                    dominantArgb = 0xFF5F2815.toInt(),
                    secondaryArgb = 0xFF7D361D.toInt(),
                    darkArgb = 0xFF291108.toInt(),
                    vibrantArgb = 0xFFE67E4D.toInt(),
                    onCardTextArgb = 0xFFFAF5F2.toInt(),
                    onCardSecondaryTextArgb = 0xFFDFC7BC.toInt(),
                    spineBackgroundArgb = 0xFF6C2D18.toInt(),
                    onSpineTextArgb = 0xFFFAF5F2.toInt(),
                ),
                seed = 10,
            ),
        )

        val albums = mutableListOf<Album>()
        val tracks = mutableListOf<Track>()

        specs.forEachIndexed { specIdx, spec ->
            val albumTracks = spec.trackTitles.mapIndexed { idx, title ->
                val dur = (195_000L + idx * 23_000L)
                Track(
                    id = "${spec.id}_t$idx",
                    contentUri = "",
                    title = title,
                    artist = spec.artist,
                    albumArtist = spec.artist,
                    albumId = spec.id,
                    albumTitle = spec.title,
                    trackNumber = idx + 1,
                    discNumber = 1,
                    year = spec.year,
                    genre = spec.genre,
                    durationMs = dur,
                    dateAddedSec = 1_700_000_000L + specIdx * 86_400L,
                    fileName = "$title (Vista previa)",
                    folderPath = "Vista previa",
                    artworkUri = null,
                    audioMetadata = AudioMetadata(),
                    isFavorite = false,
                    isAvailable = false,
                    isDemo = true,
                )
            }
            tracks += albumTracks
            albums += Album(
                id = spec.id,
                title = spec.title,
                artist = spec.artist,
                year = spec.year,
                genre = spec.genre,
                dateAddedSec = 1_700_000_000L + specIdx * 86_400L,
                artworkUri = null,
                trackCount = albumTracks.size,
                totalDurationMs = albumTracks.sumOf { it.durationMs },
                palette = spec.palette,
                isFavorite = false,
                isDemo = true,
                demoSeed = spec.seed,
            )
        }
        return DemoCatalog(albums = albums, tracks = tracks)
    }
}
