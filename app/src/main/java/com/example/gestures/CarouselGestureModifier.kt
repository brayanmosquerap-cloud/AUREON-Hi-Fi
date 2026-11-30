package com.example.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs

/**
 * Simplified horizontal-only gesture recognizer for AUREON Hi-Fi's 3D album carousel:
 * - Supports EXCLUSIVELY horizontal drag (left/right, slow/fast) and inertial fling release.
 * - Immediately cancels any running centering animation as soon as horizontal drag begins.
 * - ZERO tap actions on lateral or central covers, ZERO long-press, ZERO pinch/zoom, ZERO vertical swipes.
 * - Stationary taps execute nothing (no state changes, no animations, no haptics).
 */
fun Modifier.carouselPointerGestures(
    key: Any?,
    touchSlopPx: Float,
    onHorizontalDragStart: () -> Unit,
    onHorizontalDragDelta: (deltaPx: Float) -> Unit,
    onHorizontalDragEnd: (velocityPxPerSec: Float) -> Unit,
): Modifier = this.pointerInput(key) {
    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        val primaryPointerId = firstDown.id

        val velocityTracker = VelocityTracker()
        velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)

        var isHorizontalDragging = false
        var multiTouchIgnored = false
        var totalDragX = 0f
        var totalDragY = 0f

        while (true) {
            val event = awaitPointerEvent(pass = PointerEventPass.Main)
            val pressedChanges = event.changes.filter { it.pressed }

            // All fingers lifted
            if (pressedChanges.isEmpty()) {
                if (isHorizontalDragging) {
                    val velocityX = velocityTracker.calculateVelocity().x
                    onHorizontalDragEnd(velocityX)
                }
                break
            }

            // Multi-touch (pinch/spread) is completely disabled: do nothing and finish cleanly if dragging
            if (pressedChanges.size >= 2) {
                if (isHorizontalDragging) {
                    isHorizontalDragging = false
                    onHorizontalDragEnd(0f)
                }
                multiTouchIgnored = true
                continue
            }

            if (multiTouchIgnored) {
                continue
            }

            val primary = pressedChanges.firstOrNull { it.id == primaryPointerId } ?: pressedChanges.first()
            val change = primary.positionChange()
            totalDragX += change.x
            totalDragY += change.y

            if (!isHorizontalDragging) {
                val absX = abs(totalDragX)
                val absY = abs(totalDragY)
                if (absX > touchSlopPx && absX > absY * 1.15f) {
                    isHorizontalDragging = true
                    onHorizontalDragStart()
                    onHorizontalDragDelta(totalDragX)
                    velocityTracker.addPosition(primary.uptimeMillis, primary.position)
                    primary.consume()
                }
            } else {
                if (change.x != 0f) {
                    onHorizontalDragDelta(change.x)
                    velocityTracker.addPosition(primary.uptimeMillis, primary.position)
                }
                primary.consume()
            }
        }
    }
}
