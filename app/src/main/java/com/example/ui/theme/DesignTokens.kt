package com.example.ui.theme

import android.content.Context
import android.provider.Settings

/**
 * Single source of truth for locked visual proportions and design constants in AUREON Hi-Fi.
 * Not editable from app Settings; adapts dynamically to viewport size and Android system accessibility.
 */
object DesignTokens {
    const val AMBIENT_GLOW_INTENSITY: Float = 0.65f
    const val COVER_SIZE_SCALE: Float = 1.0f
    const val COLLAPSED_SPINE_WIDTH_DP: Float = 52f
    const val CAROUSEL_DENSITY: Float = 1.0f
    const val ALBUM_GAP_DP: Float = 6f
    const val TEXT_SCALE: Float = 1.0f
}

/**
 * Single source of truth for locked carousel gesture physics and navigation constants.
 * Always active; respects Android system accessibility / reduce-motion preference automatically.
 */
object GestureDefaults {
    const val DRAG_SENSITIVITY: Float = 1.0f
    const val INERTIA_INTENSITY: Float = 1.0f
    const val ANIMATION_SPEED: Float = 1.0f
    const val HAPTIC_FEEDBACK_ENABLED: Boolean = true
    const val PINCH_ZOOM_ENABLED: Boolean = true

    fun isSystemReduceMotionEnabled(context: Context): Boolean {
        return try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}
