package com.example.animations

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure, allocation-light layout & physics engine for AccordionAlbumCarousel.
 * Guarantees O(visibleWindow) computation for libraries with 5,000+ albums,
 * constant total expansion width during transitions, and mathematically centered focal alignment.
 */
object CarouselEngine {

    data class AlbumLayoutMetric(
        val index: Int,
        val expansionFactor: Float,
        val widthPx: Float,
        val heightPx: Float,
        val leftPx: Float,
        val topPx: Float,
        val zIndex: Float,
        val cardContentAlpha: Float,
        val spineContentAlpha: Float,
    )

    /**
     * Core continuous expansion function:
     * 1.0 when albumIndex == carouselPosition, linearly tapering to 0.0 at distance >= 1.0.
     * Note: sum of expansionFactor across all indices equals 1.0 for every continuous position.
     */
    fun expansionFactor(albumIndex: Int, carouselPosition: Float): Float {
        return (1f - abs(albumIndex - carouselPosition)).coerceIn(0f, 1f)
    }

    /**
     * Computes the exact range of album indices to compose and measure.
     * Limits rendered items to ~15-21 even when the library contains thousands of albums.
     */
    fun computeVisibleIndexRange(
        carouselPosition: Float,
        albumCount: Int,
        viewportWidthPx: Float,
        collapsedWidthPx: Float,
        gapPx: Float,
    ): IntRange {
        if (albumCount <= 0) return IntRange.EMPTY
        val stride = (collapsedWidthPx + gapPx).coerceAtLeast(1f)
        val halfViewportSpines = ceil((viewportWidthPx / 2f) / stride).toInt() + 2
        val center = carouselPosition.roundToInt().coerceIn(0, albumCount - 1)
        val start = (center - halfViewportSpines).coerceAtLeast(0)
        val end = (center + halfViewportSpines).coerceAtMost(albumCount - 1)
        return start..end
    }

    /**
     * Computes exact pixel bounds, widths, heights, z-ordering, and cross-fade opacities
     * for every album in the visible window.
     */
    fun computeVisibleMetrics(
        carouselPosition: Float,
        albumCount: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        collapsedWidthPx: Float,
        expandedWidthPx: Float,
        gapPx: Float,
        visibleRange: IntRange,
    ): List<AlbumLayoutMetric> {
        if (albumCount <= 0 || visibleRange.isEmpty()) return emptyList()

        val clampedPos = carouselPosition.coerceIn(0f, (albumCount - 1).toFloat())
        val floorIdx = floor(clampedPos).toInt().coerceIn(0, albumCount - 1)
        val ceilIdx = ceil(clampedPos).toInt().coerceIn(0, albumCount - 1)
        val frac = clampedPos - floorIdx
        val stride = collapsedWidthPx + gapPx

        // Compute raw left edge for visibleRange.first in O(1) since every album before floorIdx is collapsed
        val startIdx = visibleRange.first
        var cursorRawX = if (startIdx <= floorIdx) {
            startIdx * stride
        } else {
            // Albums strictly after ceilIdx have accumulated one extra (expandedWidth - collapsedWidth)
            startIdx * stride + (expandedWidthPx - collapsedWidthPx)
        }

        val expandedHeight = viewportHeightPx * 0.96f
        val collapsedHeight = viewportHeightPx * 0.86f

        val rawLefts = HashMap<Int, Float>(visibleRange.last - visibleRange.first + 2)
        val widths = HashMap<Int, Float>(visibleRange.last - visibleRange.first + 2)
        val expansions = HashMap<Int, Float>(visibleRange.last - visibleRange.first + 2)

        for (i in visibleRange) {
            val exp = expansionFactor(i, clampedPos)
            val width = collapsedWidthPx + (expandedWidthPx - collapsedWidthPx) * exp
            rawLefts[i] = cursorRawX
            widths[i] = width
            expansions[i] = exp
            cursorRawX += width + gapPx
        }

        // Exact focal point interpolated smoothly between floorIdx center and ceilIdx center
        val floorCenter = (rawLefts[floorIdx] ?: (floorIdx * stride)) +
            (widths[floorIdx] ?: expandedWidthPx) / 2f
        val ceilCenter = (rawLefts[ceilIdx] ?: (ceilIdx * stride)) +
            (widths[ceilIdx] ?: expandedWidthPx) / 2f
        val focalRawX = floorCenter * (1f - frac) + ceilCenter * frac
        val viewportCenterX = viewportWidthPx / 2f

        val metrics = ArrayList<AlbumLayoutMetric>(visibleRange.last - visibleRange.first + 1)
        for (i in visibleRange) {
            val exp = expansions[i] ?: 0f
            val width = widths[i] ?: collapsedWidthPx
            val height = collapsedHeight + (expandedHeight - collapsedHeight) * exp
            val rawLeft = rawLefts[i] ?: (i * stride)
            val leftPx = viewportCenterX + (rawLeft - focalRawX)
            val topPx = (viewportHeightPx - height) / 2f

            // Smooth non-overlapping crossfade between spine typography and expanded album card
            val cardAlpha = ((exp - 0.35f) / 0.55f).coerceIn(0f, 1f)
            val spineAlpha = ((0.42f - exp) / 0.38f).coerceIn(0f, 1f)

            metrics.add(
                AlbumLayoutMetric(
                    index = i,
                    expansionFactor = exp,
                    widthPx = width,
                    heightPx = height,
                    leftPx = leftPx,
                    topPx = topPx,
                    zIndex = exp * 10f,
                    cardContentAlpha = cardAlpha,
                    spineContentAlpha = spineAlpha,
                )
            )
        }
        return metrics
    }

    /**
     * Estimates destination album index upon finger release, using drag velocity
     * and user-configurable inertia intensity without overshooting on gentle drags.
     */
    fun computeInertialTargetIndex(
        currentPosition: Float,
        velocityPxPerSec: Float,
        dragStepPx: Float,
        albumCount: Int,
        inertiaIntensity: Float,
    ): Int {
        if (albumCount <= 1) return 0
        val maxIdx = albumCount - 1
        val safeStep = dragStepPx.coerceAtLeast(80f)
        val absVel = abs(velocityPxPerSec)

        // Slow release: snap deterministically to the closest album
        if (absVel < 260f) {
            return currentPosition.roundToInt().coerceIn(0, maxIdx)
        }

        // Convert horizontal velocity (positive = dragging right = decreasing index) into album delta
        val rawAlbumDelta = -(velocityPxPerSec / safeStep) * 0.24f * inertiaIntensity.coerceIn(0.4f, 2.0f)
        val cappedDelta = rawAlbumDelta.coerceIn(-12f, 12f)
        val projected = currentPosition + cappedDelta

        // Ensure a deliberate flick of moderate speed always advances at least 1 album in its direction
        val rounded = projected.roundToInt()
        val finalIdx = if (rounded == currentPosition.roundToInt() && absVel > 550f) {
            if (velocityPxPerSec < 0f) rounded + 1 else rounded - 1
        } else {
            rounded
        }
        return finalIdx.coerceIn(0, maxIdx)
    }

    /**
     * Computes adaptive snap animation duration in ms (target range 250–400 ms scaled by distance and speed preference).
     */
    fun computeSnapDurationMs(
        currentPosition: Float,
        targetIndex: Int,
        animationSpeed: Float,
        reduceMotion: Boolean,
    ): Int {
        if (reduceMotion) return 90
        val distance = abs(targetIndex - currentPosition)
        val baseMs = (250f + (distance.coerceAtMost(6f) * 25f)).coerceIn(250f, 400f)
        return (baseMs / animationSpeed.coerceIn(0.5f, 1.8f)).roundToInt().coerceIn(140, 520)
    }

    /**
     * Finds which album index was tapped at a given x coordinate in the viewport.
     */
    fun hitTestAlbumIndex(metrics: List<AlbumLayoutMetric>, xPx: Float): Int? {
        // Test highest zIndex first (expanded card takes precedence)
        val sorted = metrics.sortedByDescending { it.zIndex }
        return sorted.firstOrNull { m -> xPx >= m.leftPx && xPx <= (m.leftPx + m.widthPx) }?.index
    }
}
