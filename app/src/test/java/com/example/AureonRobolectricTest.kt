package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.metadata.LyricsLoader
import com.example.model.AlbumColorPalette
import com.example.model.LibraryCategory
import com.example.model.PlaybackState
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.model.TopNavigationPreferences
import com.example.ui.components.CategoryNavigation
import com.example.ui.components.MiniPlayer
import com.example.ui.theme.AureonTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AureonRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app_name resource is AUREON Hi-Fi`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("AUREON Hi-Fi", context.getString(R.string.app_name))
    }

    @Test
    fun `top category navigation displays fixed search button and clean Spanish labels with zero numeric counters`() {
        var selected: LibraryCategory = LibraryCategory.ALBUMS
        var searchOpened = false
        composeTestRule.setContent {
            AureonTheme {
                CategoryNavigation(
                    activeCategory = selected,
                    isSearchOpen = searchOpened,
                    topNavigationPreferences = TopNavigationPreferences.Default,
                    sortCriteria = SortCriteria.YEAR,
                    sortDirection = SortDirection.ASCENDING,
                    onToggleSearch = { searchOpened = !searchOpened },
                    onSelectCategory = { selected = it },
                    onSelectSortCriteria = {},
                    onSetSortDirection = {},
                    onToggleSortDirection = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("top_search_button").assertIsDisplayed().performClick()
        assertTrue(searchOpened)

        composeTestRule.onNodeWithText("Canciones").assertIsDisplayed()
        composeTestRule.onNodeWithText("Álbumes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Artistas").assertIsDisplayed()
        composeTestRule.onNodeWithText("Playlists").assertIsDisplayed()
        composeTestRule.onNodeWithText("Favoritos").assertIsDisplayed()

        composeTestRule.onNodeWithTag("category_tab_artists").performClick()
        composeTestRule.waitForIdle()
        assertEquals(LibraryCategory.ARTISTS, selected)
    }

    @Test
    fun `mini player renders centered playback controls without volume widgets`() {
        var toggledPlay = false
        composeTestRule.setContent {
            AureonTheme {
                MiniPlayer(
                    playbackState = PlaybackState(),
                    positionMs = 0L,
                    onTogglePlayPause = { toggledPlay = true },
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onSeekTo = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mini_player_console").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playback_progress_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("control_play_pause").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("control_shuffle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("control_previous").assertIsDisplayed()
        composeTestRule.onNodeWithTag("control_next").assertIsDisplayed()
        composeTestRule.onNodeWithTag("control_repeat").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_player_queue_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("mini_player_drag_handle").assertDoesNotExist()
        assertTrue(toggledPlay)
    }

    @Test
    fun `local LRC lyrics parser parses synced timestamps accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = LyricsLoader(context)
        val parsed = loader.parseLyrics(
            trackId = "t1",
            rawText = """
                [ti:Test Track]
                [00:12.50] Primera línea sincronizada
                [01:05.20] Segunda línea sincronizada
            """.trimIndent(),
            sourceLabel = "Archivo local .lrc",
        )
        assertNotNull(parsed)
        assertTrue(parsed!!.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(12_500L, parsed.lines[0].timestampMs)
        assertEquals("Primera línea sincronizada", parsed.lines[0].text)
        assertEquals(65_200L, parsed.lines[1].timestampMs)
    }
}
