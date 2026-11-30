package com.example

import com.example.animations.CarouselEngine
import com.example.library.DemoCatalogProvider
import com.example.metadata.LyricsLoader
import com.example.model.AudioMetadata
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.viewmodel.AureonViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AureonCarouselEngineTest {

    @Test
    fun `expansion factor sums to 1 across continuous transition`() {
        val positions = listOf(0f, 1.0f, 3.0f, 3.25f, 3.5f, 3.75f, 4.0f, 9.0f)
        for (pos in positions) {
            val sum = (0 until 10).sumOf { idx ->
                CarouselEngine.expansionFactor(idx, pos).toDouble()
            }
            assertEquals("Total expansion at $pos must stay balanced at 1.0", 1.0, sum, 0.0001)
        }
    }

    @Test
    fun `selected album at integer position is mathematically centered`() {
        val viewportWidth = 1280f
        val viewportHeight = 520f
        val visibleRange = CarouselEngine.computeVisibleIndexRange(
            carouselPosition = 4.0f,
            albumCount = 10,
            viewportWidthPx = viewportWidth,
            collapsedWidthPx = 56f,
            gapPx = 6f,
        )
        val metrics = CarouselEngine.computeVisibleMetrics(
            carouselPosition = 4.0f,
            albumCount = 10,
            viewportWidthPx = viewportWidth,
            viewportHeightPx = viewportHeight,
            collapsedWidthPx = 56f,
            expandedWidthPx = 360f,
            gapPx = 6f,
            visibleRange = visibleRange,
        )
        val centerAlbum = metrics.first { it.index == 4 }
        val albumCenterX = centerAlbum.leftPx + centerAlbum.widthPx / 2f
        assertEquals(viewportWidth / 2f, albumCenterX, 0.5f)
        assertEquals(360f, centerAlbum.widthPx, 0.5f)
    }

    @Test
    fun `boundary clamping prevents invalid indices at first and last album`() {
        val firstTarget = CarouselEngine.computeInertialTargetIndex(
            currentPosition = 0f,
            velocityPxPerSec = 5000f, // rapid fling right toward negative indices
            dragStepPx = 220f,
            albumCount = 10,
            inertiaIntensity = 1.5f,
        )
        assertEquals(0, firstTarget)

        val lastTarget = CarouselEngine.computeInertialTargetIndex(
            currentPosition = 9f,
            velocityPxPerSec = -5000f, // rapid fling left past last index
            dragStepPx = 220f,
            albumCount = 10,
            inertiaIntensity = 1.5f,
        )
        assertEquals(9, lastTarget)
    }

    @Test
    fun `slow drag snaps to nearest album while fast fling travels multiple albums`() {
        val slowSnap = CarouselEngine.computeInertialTargetIndex(
            currentPosition = 3.4f,
            velocityPxPerSec = -100f,
            dragStepPx = 220f,
            albumCount = 50,
            inertiaIntensity = 1.0f,
        )
        assertEquals(3, slowSnap)

        val fastFling = CarouselEngine.computeInertialTargetIndex(
            currentPosition = 3.4f,
            velocityPxPerSec = -3200f,
            dragStepPx = 220f,
            albumCount = 50,
            inertiaIntensity = 1.0f,
        )
        assertTrue("Fast fling should advance multiple albums, got $fastFling", fastFling >= 6)
    }

    @Test
    fun `visible window virtualization bounds rendered items for 5000 albums`() {
        val range = CarouselEngine.computeVisibleIndexRange(
            carouselPosition = 2500.3f,
            albumCount = 5000,
            viewportWidthPx = 2560f,
            collapsedWidthPx = 104f,
            gapPx = 12f,
        )
        val count = range.last - range.first + 1
        assertTrue("Expected bounded visible window for 5000 albums, got $count", count in 10..35)
        assertTrue(2500 in range)
    }

    @Test
    fun `sorting albums preserves valid selection and respects ascending or descending order`() {
        val catalog = DemoCatalogProvider.createPreviewCatalog()
        val byYearAsc = AureonViewModel.sortAlbums(catalog.albums, SortCriteria.YEAR, SortDirection.ASCENDING)
        assertTrue(byYearAsc.first().year <= byYearAsc.last().year)

        val byYearDesc = AureonViewModel.sortAlbums(catalog.albums, SortCriteria.YEAR, SortDirection.DESCENDING)
        assertTrue(byYearDesc.first().year >= byYearDesc.last().year)

        val byTitleAsc = AureonViewModel.sortAlbums(catalog.albums, SortCriteria.ALBUM_NAME, SortDirection.ASCENDING)
        assertTrue(byTitleAsc.first().title.compareTo(byTitleAsc.last().title, ignoreCase = true) <= 0)
    }

    @Test
    fun `audio metadata badge only reports real fields and never fabricates values`() {
        val empty = AudioMetadata()
        assertNull(empty.buildTechnicalBadge())

        val flac24 = AudioMetadata(formatLabel = "FLAC", bitDepth = 24, sampleRateHz = 44100)
        assertEquals("FLAC · 24 bit", flac24.buildTechnicalBadge())

        val wav96 = AudioMetadata(formatLabel = "WAV", sampleRateHz = 96000)
        assertEquals("WAV · 96 kHz", wav96.buildTechnicalBadge())

        val mp3 = AudioMetadata(formatLabel = "MP3", bitrateBps = 320000)
        assertEquals("MP3 · 320 kbps", mp3.buildTechnicalBadge())
    }

    @Test
    fun `auto play triggers on confirmed different album when preference is enabled`() {
        val shouldPlay = AureonViewModel.shouldAutoPlayOnConfirmedSelection(
            confirmedAlbumId = "album_dawn_fm",
            currentlyPlayingAlbumId = "album_starboy",
            autoPlayEnabled = true,
            lastTriggeredAlbumId = null,
        )
        assertTrue(shouldPlay)
    }

    @Test
    fun `continuity preserves playback when confirmed album is already playing`() {
        val shouldPlay = AureonViewModel.shouldAutoPlayOnConfirmedSelection(
            confirmedAlbumId = "album_starboy",
            currentlyPlayingAlbumId = "album_starboy",
            autoPlayEnabled = true,
            lastTriggeredAlbumId = null,
        )
        assertEquals(false, shouldPlay)
    }

    @Test
    fun `auto play respects disabled preference for exploration mode`() {
        val shouldPlay = AureonViewModel.shouldAutoPlayOnConfirmedSelection(
            confirmedAlbumId = "album_dawn_fm",
            currentlyPlayingAlbumId = "album_starboy",
            autoPlayEnabled = false,
            lastTriggeredAlbumId = null,
        )
        assertEquals(false, shouldPlay)
    }

    @Test
    fun `deduplication prevents duplicate playback calls during the same transition`() {
        val shouldPlay = AureonViewModel.shouldAutoPlayOnConfirmedSelection(
            confirmedAlbumId = "album_dawn_fm",
            currentlyPlayingAlbumId = "album_starboy",
            autoPlayEnabled = true,
            lastTriggeredAlbumId = "album_dawn_fm",
        )
        assertEquals(false, shouldPlay)
    }
}
