package com.example

import com.example.model.SidebarPreferences
import com.example.model.SidebarSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SidebarPreferencesTest {

    @Test
    fun defaultsShowAllExpectedSectionsWithoutHome() {
        val prefs = SidebarPreferences.Default
        assertEquals(
            listOf(
                SidebarSection.LIBRARY,
                SidebarSection.SEARCH,
                SidebarSection.FAVORITES,
                SidebarSection.FOLDERS,
                SidebarSection.SETTINGS,
            ),
            prefs.visibleSections(),
        )
        SidebarSection.entries.forEach { section ->
            assertTrue(prefs.isVisible(section))
        }
    }

    @Test
    fun customizableSectionsCanBeHiddenAndRestoredInCanonicalOrder() {
        val hiddenTwo = SidebarPreferences.Default
            .withVisibility(SidebarSection.FAVORITES, false)
            .withVisibility(SidebarSection.SEARCH, false)

        assertFalse(hiddenTwo.isVisible(SidebarSection.SEARCH))
        assertFalse(hiddenTwo.isVisible(SidebarSection.FAVORITES))
        assertTrue(hiddenTwo.isVisible(SidebarSection.FOLDERS))
        assertEquals(
            listOf(
                SidebarSection.LIBRARY,
                SidebarSection.FOLDERS,
                SidebarSection.SETTINGS,
            ),
            hiddenTwo.visibleSections(),
        )

        val restoredSearch = hiddenTwo.withVisibility(SidebarSection.SEARCH, true)
        assertEquals(
            listOf(
                SidebarSection.LIBRARY,
                SidebarSection.SEARCH,
                SidebarSection.FOLDERS,
                SidebarSection.SETTINGS,
            ),
            restoredSearch.visibleSections(),
        )
    }

    @Test
    fun libraryAndSettingsCannotBeHidden() {
        val attempted = SidebarPreferences.Default
            .withVisibility(SidebarSection.LIBRARY, false)
            .withVisibility(SidebarSection.SETTINGS, false)

        assertTrue(attempted.isVisible(SidebarSection.LIBRARY))
        assertTrue(attempted.isVisible(SidebarSection.SETTINGS))
        assertTrue(attempted.hiddenSectionIds.isEmpty())

        val forced = SidebarPreferences(
            hiddenSectionIds = setOf(
                SidebarSection.LIBRARY.stableId,
                SidebarSection.SETTINGS.stableId,
                SidebarSection.FOLDERS.stableId,
            )
        )
        assertTrue(forced.isVisible(SidebarSection.LIBRARY))
        assertTrue(forced.isVisible(SidebarSection.SETTINGS))
        assertFalse(forced.isVisible(SidebarSection.FOLDERS))
    }

    @Test
    fun sanitizeHiddenIdsFiltersPermanentAndUnknownIds() {
        val sanitized = SidebarPreferences.sanitizeHiddenIds(
            setOf(
                SidebarSection.LIBRARY.stableId,
                SidebarSection.SETTINGS.stableId,
                SidebarSection.FAVORITES.stableId,
                "sidebar_home",
                "unknown_section",
            )
        )
        assertEquals(setOf(SidebarSection.FAVORITES.stableId), sanitized)
    }
}
