package com.example

import com.example.model.LibraryCategory
import com.example.model.TopNavigationPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopNavigationPreferencesTest {

    @Test
    fun defaultsShowAllSevenCategoriesInCanonicalOrder() {
        val prefs = TopNavigationPreferences.Default
        assertEquals(
            listOf(
                LibraryCategory.SONGS,
                LibraryCategory.ALBUMS,
                LibraryCategory.ARTISTS,
                LibraryCategory.PLAYLISTS,
                LibraryCategory.FAVORITES,
                LibraryCategory.FOLDERS,
                LibraryCategory.SETTINGS,
            ),
            prefs.visibleCategories(),
        )
        assertEquals(
            listOf("Canciones", "Álbumes", "Artistas", "Playlists", "Favoritos", "Carpetas", "Configuración"),
            prefs.visibleCategories().map { it.label },
        )
        LibraryCategory.entries.forEach { category ->
            assertTrue(prefs.isVisible(category))
        }
    }

    @Test
    fun customizableCategoriesCanBeHiddenAndRestoredInCanonicalPosition() {
        val hiddenSome = TopNavigationPreferences.Default
            .withVisibility(LibraryCategory.SONGS, false)
            .withVisibility(LibraryCategory.FAVORITES, false)
            .withVisibility(LibraryCategory.FOLDERS, false)

        assertFalse(hiddenSome.isVisible(LibraryCategory.SONGS))
        assertFalse(hiddenSome.isVisible(LibraryCategory.FAVORITES))
        assertFalse(hiddenSome.isVisible(LibraryCategory.FOLDERS))
        assertEquals(
            listOf(
                LibraryCategory.ALBUMS,
                LibraryCategory.ARTISTS,
                LibraryCategory.PLAYLISTS,
                LibraryCategory.SETTINGS,
            ),
            hiddenSome.visibleCategories(),
        )

        // Re-enabling SONGS restores it at index 0 (its canonical position)
        val restoredSongs = hiddenSome.withVisibility(LibraryCategory.SONGS, true)
        assertEquals(
            listOf(
                LibraryCategory.SONGS,
                LibraryCategory.ALBUMS,
                LibraryCategory.ARTISTS,
                LibraryCategory.PLAYLISTS,
                LibraryCategory.SETTINGS,
            ),
            restoredSongs.visibleCategories(),
        )
    }

    @Test
    fun albumsAndSettingsRemainAlwaysVisible() {
        val attempted = TopNavigationPreferences.Default
            .withVisibility(LibraryCategory.ALBUMS, false)
            .withVisibility(LibraryCategory.SETTINGS, false)

        assertTrue(attempted.isVisible(LibraryCategory.ALBUMS))
        assertTrue(attempted.isVisible(LibraryCategory.SETTINGS))
        assertTrue(attempted.hiddenCategoryIds.isEmpty())

        val forced = TopNavigationPreferences(
            hiddenCategoryIds = setOf(
                LibraryCategory.ALBUMS.stableId,
                LibraryCategory.SETTINGS.stableId,
                LibraryCategory.PLAYLISTS.stableId,
            )
        )
        assertTrue(forced.isVisible(LibraryCategory.ALBUMS))
        assertTrue(forced.isVisible(LibraryCategory.SETTINGS))
        assertFalse(forced.isVisible(LibraryCategory.PLAYLISTS))
    }

    @Test
    fun sanitizeHiddenIdsFiltersAlwaysVisibleAndObsoleteIds() {
        val sanitized = TopNavigationPreferences.sanitizeHiddenIds(
            setOf(
                LibraryCategory.ALBUMS.stableId,
                LibraryCategory.SETTINGS.stableId,
                LibraryCategory.ARTISTS.stableId,
                LibraryCategory.FOLDERS.stableId,
                "sidebar_home",
                "sidebar_search",
                "unknown_tab",
            )
        )
        assertEquals(
            setOf(LibraryCategory.ARTISTS.stableId, LibraryCategory.FOLDERS.stableId),
            sanitized,
        )
    }

    @Test
    fun legacySidebarHiddenIdsMigrateCleanlyToTopNavigationKeys() {
        val migrated = TopNavigationPreferences.migrateFromLegacySidebarHiddenIds(
            setOf(
                "sidebar_favorites",
                "sidebar_folders",
                "sidebar_search",   // Search is now independent fixed top-left button
                "sidebar_library",
                "sidebar_settings",
            )
        )
        assertEquals(
            setOf(
                LibraryCategory.FAVORITES.stableId,
                LibraryCategory.FOLDERS.stableId,
            ),
            migrated,
        )
        val prefs = TopNavigationPreferences(migrated)
        assertFalse(prefs.isVisible(LibraryCategory.FAVORITES))
        assertFalse(prefs.isVisible(LibraryCategory.FOLDERS))
        assertTrue(prefs.isVisible(LibraryCategory.ALBUMS))
        assertTrue(prefs.isVisible(LibraryCategory.SETTINGS))
        assertTrue(prefs.isVisible(LibraryCategory.SONGS))
    }
}
