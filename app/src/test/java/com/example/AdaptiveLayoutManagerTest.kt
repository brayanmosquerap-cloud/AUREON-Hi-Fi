package com.example

import com.example.adaptive.AdaptiveLayoutManager
import com.example.adaptive.DeviceEnvironmentInfo
import com.example.adaptive.PresentationMode
import com.example.adaptive.WindowHeightClass
import com.example.adaptive.WindowWidthClass
import com.example.model.InterfaceModePreference
import com.example.model.SelectionOrigin
import com.example.ui.theme.DesignTokens
import com.example.viewmodel.AureonViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests validating AUREON Hi-Fi's centralized adaptive layout manager
 * across compact phones, large phones, tablets (8"-14"), panoramic Android car head units,
 * manual interface overrides, Android Auto non-interference, and SelectionOrigin guards.
 */
class AdaptiveLayoutManagerTest {

    @Test
    fun compactAndLargePhonesPortrait_resolveToPhonePortraitWithoutLeftSidebar() {
        val compactPhone = AdaptiveLayoutManager.resolve(
            widthDp = 360f,
            heightDp = 780f,
            preference = InterfaceModePreference.AUTO,
        )
        assertEquals(PresentationMode.PHONE_PORTRAIT, compactPhone.mode)
        assertEquals(WindowWidthClass.COMPACT, compactPhone.widthClass)
        assertFalse(compactPhone.useLeftSidebar)
        assertTrue(compactPhone.showTimeline)
        assertEquals(1, compactPhone.maxSideSpinesEachSide)

        val largePhone = AdaptiveLayoutManager.resolve(
            widthDp = 412f,
            heightDp = 915f,
            preference = InterfaceModePreference.AUTO,
        )
        assertEquals(PresentationMode.PHONE_PORTRAIT, largePhone.mode)
        assertEquals(WindowWidthClass.COMPACT, largePhone.widthClass)
        assertEquals(WindowHeightClass.EXPANDED, largePhone.heightClass)
        assertFalse(largePhone.useLeftSidebar)
        assertEquals(2, largePhone.maxSideSpinesEachSide)
    }

    @Test
    fun phonesInLandscape_resolveToPhoneLandscapeWithCompactRail() {
        val phoneLandscape = AdaptiveLayoutManager.resolve(
            widthDp = 844f,
            heightDp = 390f,
            preference = InterfaceModePreference.AUTO,
        )
        assertEquals(PresentationMode.PHONE_LANDSCAPE, phoneLandscape.mode)
        assertEquals(WindowHeightClass.COMPACT, phoneLandscape.heightClass)
        assertTrue(phoneLandscape.useLeftSidebar)
        assertTrue(phoneLandscape.useCompactRail)
        assertFalse(phoneLandscape.showTimeline) // < 430dp height hides timeline to preserve cover height

        val tallPhoneLandscape = AdaptiveLayoutManager.resolve(
            widthDp = 915f,
            heightDp = 440f,
            preference = InterfaceModePreference.AUTO,
        )
        assertEquals(PresentationMode.PHONE_LANDSCAPE, tallPhoneLandscape.mode)
        assertTrue(tallPhoneLandscape.showTimeline)
    }

    @Test
    fun tabletsInPortraitAndLandscape_preserveReferenceDesignTokens() {
        // 8" tablet portrait
        val tablet8Portrait = AdaptiveLayoutManager.resolve(
            widthDp = 600f,
            heightDp = 960f,
            preference = InterfaceModePreference.AUTO,
        )
        assertEquals(PresentationMode.TABLET_PORTRAIT, tablet8Portrait.mode)
        assertFalse(tablet8Portrait.useLeftSidebar) // < 720dp uses compact bottom nav

        // 11" tablet portrait
        val tablet11Portrait = AdaptiveLayoutManager.resolve(
            widthDp = 800f,
            heightDp = 1280f,
            preference = InterfaceModePreference.AUTO,
        )
        assertEquals(PresentationMode.TABLET_PORTRAIT, tablet11Portrait.mode)
        assertTrue(tablet11Portrait.useLeftSidebar)

        // 10"-14" tablets landscape -> exact reference TABLET_LANDSCAPE preserved
        listOf(960f to 600f, 1280f to 800f, 1480f to 920f).forEach { (w, h) ->
            val spec = AdaptiveLayoutManager.resolve(w, h, InterfaceModePreference.AUTO)
            assertEquals(PresentationMode.TABLET_LANDSCAPE, spec.mode)
            assertTrue(spec.useLeftSidebar)
            assertFalse(spec.useCompactRail)
            assertTrue(spec.showTimeline)
            assertEquals(DesignTokens.COLLAPSED_SPINE_WIDTH_DP, spec.collapsedSpineWidthDp, 0.001f)
            assertEquals(DesignTokens.ALBUM_GAP_DP, spec.albumGapDp, 0.001f)
        }
    }

    @Test
    fun nativeAndroidCarHeadUnits_resolveToNativeCarAcrossStandardAndPanoramicResolutions() {
        val carEnv = DeviceEnvironmentInfo(isUiModeCar = true)
        val resolutions = listOf(
            1024f to 600f,
            1280f to 720f,
            1280f to 480f,
            1920f to 720f,
            1920f to 1080f,
        )
        resolutions.forEach { (w, h) ->
            val spec = AdaptiveLayoutManager.resolve(
                widthDp = w,
                heightDp = h,
                preference = InterfaceModePreference.AUTO,
                environment = carEnv,
            )
            assertEquals("Expected NATIVE_CAR for ${w}x${h}", PresentationMode.NATIVE_CAR, spec.mode)
        }

        // Ultra-wide panoramic head unit without car UI flag still auto-detects NATIVE_CAR
        val ultraWideHeadUnit = AdaptiveLayoutManager.resolve(
            widthDp = 1280f,
            heightDp = 480f,
            preference = InterfaceModePreference.AUTO,
            environment = DeviceEnvironmentInfo(),
        )
        assertEquals(PresentationMode.NATIVE_CAR, ultraWideHeadUnit.mode)
        assertTrue(ultraWideHeadUnit.isWidePanoramic)
        assertFalse(ultraWideHeadUnit.showTimeline) // < 520dp height omits timeline
    }

    @Test
    fun androidAutoConnectionOnPhone_neverReplacesLocalPhoneComposeInterface() {
        // When connected to Android Auto, isAndroidAutoConnected is true and isUiModeCar is kept false
        val phoneConnectedToAuto = AdaptiveLayoutManager.resolve(
            widthDp = 412f,
            heightDp = 915f,
            preference = InterfaceModePreference.AUTO,
            environment = DeviceEnvironmentInfo(
                isAutomotiveOs = false,
                isUiModeCar = false,
                isAndroidAutoConnected = true,
            ),
        )
        assertEquals(PresentationMode.PHONE_PORTRAIT, phoneConnectedToAuto.mode)
        assertTrue(phoneConnectedToAuto.isAndroidAutoProjected)
        assertFalse(phoneConnectedToAuto.isNativeCarMode)
    }

    @Test
    fun manualInterfaceModePreference_appliesSafelyWithoutCrushingNarrowScreens() {
        // Forcing Tablet on a 360x780 phone selects TABLET_PORTRAIT but keeps left sidebar off so UI never crushes
        val forcedTabletOnPhone = AdaptiveLayoutManager.resolve(
            widthDp = 360f,
            heightDp = 780f,
            preference = InterfaceModePreference.TABLET,
        )
        assertEquals(PresentationMode.TABLET_PORTRAIT, forcedTabletOnPhone.mode)
        assertFalse(forcedTabletOnPhone.useLeftSidebar)

        // Forcing Car mode on any screen activates NATIVE_CAR immediately
        val forcedCar = AdaptiveLayoutManager.resolve(
            widthDp = 1024f,
            heightDp = 600f,
            preference = InterfaceModePreference.CAR,
        )
        assertEquals(PresentationMode.NATIVE_CAR, forcedCar.mode)

        // Android Auto is NEVER offered in manual InterfaceModePreference
        assertEquals(
            setOf(
                InterfaceModePreference.AUTO,
                InterfaceModePreference.PHONE,
                InterfaceModePreference.TABLET,
                InterfaceModePreference.CAR,
            ),
            InterfaceModePreference.entries.toSet(),
        )
    }

    @Test
    fun selectionOriginGuard_preventsAutoPlayLoopsOnAndroidAutoAndRotationChanges() {
        assertTrue(
            AureonViewModel.shouldAutoPlayOnConfirmedSelection(
                confirmedAlbumId = "album_2",
                currentlyPlayingAlbumId = "album_1",
                autoPlayEnabled = true,
                lastTriggeredAlbumId = null,
                origin = SelectionOrigin.USER_GESTURE,
            )
        )
        assertTrue(
            AureonViewModel.shouldAutoPlayOnConfirmedSelection(
                confirmedAlbumId = "album_2",
                currentlyPlayingAlbumId = "album_1",
                autoPlayEnabled = true,
                lastTriggeredAlbumId = null,
                origin = SelectionOrigin.USER_TAP,
            )
        )
        // Non-user origins MUST NEVER trigger duplicate auto-play
        listOf(
            SelectionOrigin.ANDROID_AUTO,
            SelectionOrigin.EXTERNAL_MEDIA_CONTROL,
            SelectionOrigin.STATE_RESTORATION,
            SelectionOrigin.ORIENTATION_OR_MODE_CHANGE,
        ).forEach { nonUserOrigin ->
            assertFalse(
                "Origin $nonUserOrigin must not trigger auto-play",
                AureonViewModel.shouldAutoPlayOnConfirmedSelection(
                    confirmedAlbumId = "album_2",
                    currentlyPlayingAlbumId = "album_1",
                    autoPlayEnabled = true,
                    lastTriggeredAlbumId = null,
                    origin = nonUserOrigin,
                ),
            )
        }
    }
}
