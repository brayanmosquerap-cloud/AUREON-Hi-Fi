package com.example.adaptive

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.example.model.InterfaceModePreference
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.GestureDefaults
import kotlin.math.max
import kotlin.math.min

/**
 * Presentation modes supported by AUREON Hi-Fi's single multi-device architecture.
 *
 * Note: ANDROID_AUTO represents an external projected media surface served by
 * AureonPlaybackService (MediaLibraryService) and rendered by Android Auto itself.
 * It must NEVER replace the local Jetpack Compose UI on the connected phone.
 */
enum class PresentationMode(val displayLabel: String) {
    PHONE_PORTRAIT("Teléfono vertical"),
    PHONE_LANDSCAPE("Teléfono horizontal"),
    TABLET_PORTRAIT("Tablet vertical"),
    TABLET_LANDSCAPE("Tablet horizontal"),
    NATIVE_CAR("Automóvil nativo"),
    ANDROID_AUTO("Android Auto (externo)"),
}

/**
 * Official Material 3 / Jetpack Window Size Class width buckets.
 */
enum class WindowWidthClass {
    COMPACT,   // < 600dp
    MEDIUM,    // 600dp ..< 840dp
    EXPANDED,  // 840dp ..< 1200dp
    LARGE,     // >= 1200dp
}

/**
 * Official Material 3 / Jetpack Window Size Class height buckets.
 */
enum class WindowHeightClass {
    COMPACT,   // < 480dp
    MEDIUM,    // 480dp ..< 900dp
    EXPANDED,  // >= 900dp
}

@Immutable
data class DeviceEnvironmentInfo(
    val isAutomotiveOs: Boolean = false,
    val isUiModeCar: Boolean = false,
    val isAndroidAutoConnected: Boolean = false,
    val isSystemReduceMotion: Boolean = false,
    val fontScale: Float = 1.0f,
    val densityDpi: Int = 320,
)

/**
 * Resolved adaptive layout specification consumed across AppShell, AccordionAlbumCarousel,
 * MiniPlayer, CategoryNavigation, NativeCarLayout, and SettingsScreen.
 */
@Immutable
data class AdaptiveLayoutSpec(
    val mode: PresentationMode,
    val widthDp: Float,
    val heightDp: Float,
    val aspectRatio: Float,
    val widthClass: WindowWidthClass,
    val heightClass: WindowHeightClass,
    val isLandscape: Boolean,
    val useLeftSidebar: Boolean,
    val useCompactRail: Boolean,
    val showTimeline: Boolean,
    val collapsedSpineWidthDp: Float,
    val albumGapDp: Float,
    val maxSideSpinesEachSide: Int,
    val isCompactHeight: Boolean,
    val isWidePanoramic: Boolean,
    val isAutomotiveOs: Boolean,
    val isAndroidAutoProjected: Boolean,
    val isSystemReduceMotion: Boolean,
    val fontScale: Float,
) {
    val isPhoneMode: Boolean
        get() = mode == PresentationMode.PHONE_PORTRAIT || mode == PresentationMode.PHONE_LANDSCAPE

    val isTabletMode: Boolean
        get() = mode == PresentationMode.TABLET_PORTRAIT || mode == PresentationMode.TABLET_LANDSCAPE

    val isNativeCarMode: Boolean
        get() = mode == PresentationMode.NATIVE_CAR

    companion object {
        val DefaultTabletLandscape = AdaptiveLayoutManager.resolve(
            widthDp = 1280f,
            heightDp = 800f,
            preference = InterfaceModePreference.AUTO,
            environment = DeviceEnvironmentInfo(),
        )
    }
}

val LocalAdaptiveLayoutSpec = staticCompositionLocalOf {
    AdaptiveLayoutSpec.DefaultTabletLandscape
}

/**
 * Centralized adaptive layout engine evaluating real window constraints (dp),
 * Material 3 window size classes, aspect ratio, orientation, accessibility scale,
 * device environment, and user InterfaceModePreference.
 */
object AdaptiveLayoutManager {

    fun classifyWidth(widthDp: Float): WindowWidthClass = when {
        widthDp < 600f -> WindowWidthClass.COMPACT
        widthDp < 840f -> WindowWidthClass.MEDIUM
        widthDp < 1200f -> WindowWidthClass.EXPANDED
        else -> WindowWidthClass.LARGE
    }

    fun classifyHeight(heightDp: Float): WindowHeightClass = when {
        heightDp < 480f -> WindowHeightClass.COMPACT
        heightDp < 900f -> WindowHeightClass.MEDIUM
        else -> WindowHeightClass.EXPANDED
    }

    fun inspectEnvironment(
        context: Context,
        configuration: Configuration,
        isAndroidAutoConnected: Boolean,
    ): DeviceEnvironmentInfo {
        val pm = context.packageManager
        val isAutomotiveOs = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        }.getOrDefault(false)

        val uiModeType = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        val uiManagerCar = runCatching {
            val mgr = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            mgr?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        }.getOrDefault(false)

        // Note: When a phone connects to Android Auto, UI_MODE_TYPE_CAR may become true on the phone.
        // We distinguish native car units from projected Android Auto sessions so we NEVER force
        // the phone's local UI into NativeCarLayout merely because Android Auto is projecting.
        val isNativeUiModeCar = (uiModeType == Configuration.UI_MODE_TYPE_CAR || uiManagerCar) &&
            !isAndroidAutoConnected

        return DeviceEnvironmentInfo(
            isAutomotiveOs = isAutomotiveOs,
            isUiModeCar = isNativeUiModeCar,
            isAndroidAutoConnected = isAndroidAutoConnected,
            isSystemReduceMotion = GestureDefaults.isSystemReduceMotionEnabled(context),
            fontScale = configuration.fontScale.coerceIn(0.85f, 2.0f),
            densityDpi = configuration.densityDpi,
        )
    }

    /**
     * Pure deterministic resolution function testable across phones, tablets, foldables,
     * and Android automotive/head-unit resolutions (1024x600, 1280x480, 1920x720, etc.).
     */
    fun resolve(
        widthDp: Float,
        heightDp: Float,
        preference: InterfaceModePreference,
        environment: DeviceEnvironmentInfo = DeviceEnvironmentInfo(),
    ): AdaptiveLayoutSpec {
        val safeW = widthDp.coerceAtLeast(240f)
        val safeH = heightDp.coerceAtLeast(240f)
        val aspectRatio = safeW / safeH
        val isLandscape = safeW >= safeH
        val widthClass = classifyWidth(safeW)
        val heightClass = classifyHeight(safeH)
        val isCompactHeight = safeH < 480f
        val isWidePanoramic = isLandscape && aspectRatio >= 2.0f

        val resolvedMode: PresentationMode = when (preference) {
            InterfaceModePreference.PHONE -> {
                if (isLandscape) PresentationMode.PHONE_LANDSCAPE else PresentationMode.PHONE_PORTRAIT
            }
            InterfaceModePreference.TABLET -> {
                if (isLandscape) PresentationMode.TABLET_LANDSCAPE else PresentationMode.TABLET_PORTRAIT
            }
            InterfaceModePreference.CAR -> {
                PresentationMode.NATIVE_CAR
            }
            InterfaceModePreference.AUTO -> {
                resolveAutomaticMode(
                    widthDp = safeW,
                    heightDp = safeH,
                    aspectRatio = aspectRatio,
                    isLandscape = isLandscape,
                    widthClass = widthClass,
                    heightClass = heightClass,
                    environment = environment,
                )
            }
        }

        // Guard rails so manual modes NEVER produce broken or cramped layouts on small windows
        val useLeftSidebar = when (resolvedMode) {
            PresentationMode.TABLET_LANDSCAPE -> safeW >= 620f
            PresentationMode.TABLET_PORTRAIT -> safeW >= 720f
            PresentationMode.PHONE_PORTRAIT -> false
            PresentationMode.PHONE_LANDSCAPE -> safeW >= 600f
            PresentationMode.NATIVE_CAR -> safeW >= 680f
            PresentationMode.ANDROID_AUTO -> false
        }

        val useCompactRail = useLeftSidebar && (
            resolvedMode == PresentationMode.PHONE_LANDSCAPE ||
                (resolvedMode == PresentationMode.NATIVE_CAR && safeH < 520f) ||
                safeW < 760f
            )

        val showTimeline = when (resolvedMode) {
            PresentationMode.TABLET_LANDSCAPE -> safeH >= 440f
            PresentationMode.TABLET_PORTRAIT -> safeH >= 560f
            PresentationMode.PHONE_PORTRAIT -> safeH >= 560f
            PresentationMode.PHONE_LANDSCAPE -> safeH >= 430f
            PresentationMode.NATIVE_CAR -> safeH >= 520f
            PresentationMode.ANDROID_AUTO -> false
        }

        // Preserve exact DesignTokens on TABLET_LANDSCAPE while adapting proportionally to other form factors
        val collapsedSpineWidthDp = when (resolvedMode) {
            PresentationMode.TABLET_LANDSCAPE -> DesignTokens.COLLAPSED_SPINE_WIDTH_DP // exact 52f preserved
            PresentationMode.TABLET_PORTRAIT -> 48f
            PresentationMode.PHONE_PORTRAIT -> if (safeW < 390f) 38f else 42f
            PresentationMode.PHONE_LANDSCAPE -> if (safeH < 400f) 40f else 44f
            PresentationMode.NATIVE_CAR -> if (safeH < 500f) 46f else 54f
            PresentationMode.ANDROID_AUTO -> DesignTokens.COLLAPSED_SPINE_WIDTH_DP
        }

        val albumGapDp = when (resolvedMode) {
            PresentationMode.TABLET_LANDSCAPE -> DesignTokens.ALBUM_GAP_DP // exact 6f preserved
            PresentationMode.TABLET_PORTRAIT -> 6f
            PresentationMode.PHONE_PORTRAIT -> 5f
            PresentationMode.PHONE_LANDSCAPE -> 5f
            PresentationMode.NATIVE_CAR -> if (safeH < 500f) 6f else 8f
            PresentationMode.ANDROID_AUTO -> DesignTokens.ALBUM_GAP_DP
        }

        val maxSideSpinesEachSide = when (resolvedMode) {
            PresentationMode.PHONE_PORTRAIT -> when {
                safeW < 380f -> 1
                safeW < 450f -> 2
                else -> 3
            }
            PresentationMode.PHONE_LANDSCAPE -> if (safeW >= 780f) 4 else 3
            PresentationMode.TABLET_PORTRAIT -> if (safeW >= 760f) 4 else 3
            PresentationMode.TABLET_LANDSCAPE -> when {
                safeW >= 1200f -> 8
                safeW >= 960f -> 6
                else -> 5
            }
            PresentationMode.NATIVE_CAR -> if (aspectRatio >= 2.2f) 6 else 4
            PresentationMode.ANDROID_AUTO -> 0
        }

        return AdaptiveLayoutSpec(
            mode = resolvedMode,
            widthDp = safeW,
            heightDp = safeH,
            aspectRatio = aspectRatio,
            widthClass = widthClass,
            heightClass = heightClass,
            isLandscape = isLandscape,
            useLeftSidebar = useLeftSidebar,
            useCompactRail = useCompactRail,
            showTimeline = showTimeline,
            collapsedSpineWidthDp = collapsedSpineWidthDp,
            albumGapDp = albumGapDp,
            maxSideSpinesEachSide = maxSideSpinesEachSide,
            isCompactHeight = isCompactHeight,
            isWidePanoramic = isWidePanoramic,
            isAutomotiveOs = environment.isAutomotiveOs,
            isAndroidAutoProjected = environment.isAndroidAutoConnected,
            isSystemReduceMotion = environment.isSystemReduceMotion,
            fontScale = environment.fontScale,
        )
    }

    private fun resolveAutomaticMode(
        widthDp: Float,
        heightDp: Float,
        aspectRatio: Float,
        isLandscape: Boolean,
        widthClass: WindowWidthClass,
        heightClass: WindowHeightClass,
        environment: DeviceEnvironmentInfo,
    ): PresentationMode {
        // Native automotive OS or genuine head-unit car UI mode (never projected Android Auto on phone)
        if (environment.isAutomotiveOs || environment.isUiModeCar) {
            return PresentationMode.NATIVE_CAR
        }

        val smallestWidthDp = min(widthDp, heightDp)
        val largestWidthDp = max(widthDp, heightDp)

        // Ultra-wide panoramic head units (e.g. 1280x480 at mdpi -> 1280x480dp, 1920x720 at hdpi -> 1280x480dp)
        if (isLandscape && aspectRatio >= 2.35f && widthDp >= 960f && heightDp <= 540f) {
            return PresentationMode.NATIVE_CAR
        }

        return if (isLandscape) {
            // Tablets & large displays in landscape (preserve original AUREON reference layout)
            if (widthClass >= WindowWidthClass.MEDIUM && heightClass >= WindowHeightClass.MEDIUM) {
                PresentationMode.TABLET_LANDSCAPE
            } else if (smallestWidthDp >= 500f && largestWidthDp >= 800f) {
                PresentationMode.TABLET_LANDSCAPE
            } else {
                // Phones in landscape (typically medium/expanded width but compact height < 480dp)
                PresentationMode.PHONE_LANDSCAPE
            }
        } else {
            // Portrait: tablets have width >= 600dp (Medium+), phones have Compact width < 600dp
            if (widthClass >= WindowWidthClass.MEDIUM) {
                PresentationMode.TABLET_PORTRAIT
            } else {
                PresentationMode.PHONE_PORTRAIT
            }
        }
    }
}

@Composable
fun rememberAdaptiveLayoutSpec(
    maxWidth: Dp,
    maxHeight: Dp,
    preference: InterfaceModePreference,
    isAndroidAutoConnected: Boolean,
): AdaptiveLayoutSpec {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val env = remember(
        configuration.uiMode,
        configuration.fontScale,
        configuration.densityDpi,
        isAndroidAutoConnected,
    ) {
        AdaptiveLayoutManager.inspectEnvironment(
            context = context,
            configuration = configuration,
            isAndroidAutoConnected = isAndroidAutoConnected,
        )
    }

    val widthDp = maxWidth.value
    val heightDp = maxHeight.value

    return remember(widthDp, heightDp, preference, env, density.density) {
        AdaptiveLayoutManager.resolve(
            widthDp = widthDp,
            heightDp = heightDp,
            preference = preference,
            environment = env,
        )
    }
}
