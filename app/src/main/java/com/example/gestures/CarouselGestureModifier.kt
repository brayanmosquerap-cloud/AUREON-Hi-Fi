package com.example.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Conflict-resolving multi-touch gesture recognizer for AccordionAlbumCarousel:
 * - Immediate animation cancellation on first touch down
 * - Distinguishes tap, long-press, horizontal drag, inertial fling, and 2-finger pinch zoom
 * - Prevents accidental tap after drag and prevents horizontal drift during 2-finger pinch zoom
 */
fun Modifier.carouselPointerGestures(
    key: Any?,
    scope: CoroutineScope,
    pinchZoomEnabled: Boolean,
    touchSlopPx: Float,
    onTouchDownCancelAnimation: () -> Unit,
    onHorizontalDragDelta: (deltaPx: Float) -> Unit,
    onHorizontalDragEnd: (velocityPxPerSec: Float) -> Unit,
    onTapAt: (offset: Offset) -> Unit,
    onLongPressAt: (offset: Offset) -> Unit,
    onPinchZoomChanged: (zoomRatio: Float) -> Unit,
    onPinchZoomEnded: () -> Unit,
): Modifier = this.pointerInput(key, pinchZoomEnabled) {
    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        val downPos = firstDown.position
        onTouchDownCancelAnimation()

        val velocityTracker = VelocityTracker()
        velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)

        var isHorizontalDragging = false
        var isPinching = false
        var longPressTriggered = false
        var totalDragX = 0f
        var totalDragY = 0f

        val longPressJob: Job = scope.launch {
            delay(480L)
            if (!isHorizontalDragging && !isPinching) {
                longPressTriggered = true
                onLongPressAt(downPos)
            }
        }

        try {
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Main)
                val pressedChanges = event.changes.filter { it.pressed }

                // All fingers lifted
                if (pressedChanges.isEmpty()) {
                    longPressJob.cancel()
                    if (isPinching) {
                        onPinchZoomEnded()
                    } else if (isHorizontalDragging) {
                        val velocityX = velocityTracker.calculateVelocity().x
                        onHorizontalDragEnd(velocityX)
                    } else if (!longPressTriggered) {
                        // Only fire tap if no child (like Play button or More button) already consumed it
                        val anyConsumed = event.changes.any { it.isConsumed }
                        if (!anyConsumed && abs(totalDragX) < touchSlopPx && abs(totalDragY) < touchSlopPx) {
                            onTapAt(downPos)
                        }
                    }
                    break
                }

                // Multi-touch pinch detection: strictly lock out horizontal drag
                if (pressedChanges.size >= 2 && pinchZoomEnabled) {
                    longPressJob.cancel()
                    if (isHorizontalDragging) {
                        isHorizontalDragging = false
                        onHorizontalDragEnd(0f)
                    }
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        isPinching = true
                        onPinchZoomChanged(zoom)
                        event.changes.forEach { it.consume() }
                    }
                    continue
                }

                if (isPinching) {
                    // Wait until all fingers release after a pinch so no stray horizontal drift occurs
                    event.changes.forEach { it.consume() }
                    continue
                }

                val primary = pressedChanges.first()
                val change = primary.positionChange()
                totalDragX += change.x
                totalDragY += change.y

                if (!isHorizontalDragging && !longPressTriggered) {
                    val absX = abs(totalDragX)
                    val absY = abs(totalDragY)
                    if (absX > touchSlopPx && absX > absY * 1.15f) {
                        isHorizontalDragging = true
                        longPressJob.cancel()
                        onHorizontalDragDelta(totalDragX)
                        velocityTracker.addPosition(primary.uptimeMillis, primary.position)
                        primary.consume()
                    } else if (absY > touchSlopPx * 1.5f) {
                        longPressJob.cancel()
                    }
                } else if (isHorizontalDragging) {
                    if (change.x != 0f) {
                        onHorizontalDragDelta(change.x)
                        velocityTracker.addPosition(primary.uptimeMillis, primary.position)
                    }
                    primary.consume()
                }
            }
        } finally {
            longPressJob.cancel()
        }
    }
}
