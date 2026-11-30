package com.example.animations

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Pure, allocation-light layout & physics engine for AUREON Hi-Fi's 3D Perspective Cover Flow Carousel.
 *
 * Visual & behavioral guarantees:
 * - O(visibleWindow) computation for libraries with 5,000+ albums.
 * - Real 3D Y-axis perspective geometry (~68–70° lateral tilt, calibrated depth scaling, C1-continuous spacing).
 * - Strictly ONE active playing album may open flat (rotationY = 0°, scale = 1.0, highest zIndex) at center.
 * - All inactive/lateral albums remain compressed and tilted in 3D perspective, showing partial original artwork.
 * - Tapping any lateral album is strictly ignored (never expands or opens side albums on tap).
 */
object CarouselEngine {

    /** Canonical lateral Y-axis tilt angle (~70°) matching the 3D perspective reference. */
    const val DEFAULT_SIDE_TILT_DEGREES: Float = 68f

    /** Horizontal offset from viewport center to immediate left/right neighbors as a fraction of cover size. */
    const val FIRST_NEIGHBOR_OFFSET_FACTOR: Float = 0.57f

    /** Horizontal stride between consecutive tilted sleeves in each wing as a fraction of cover size. */
    const val WING_STEP_FACTOR: Float = 0.23f

    /** Base scale for immediate side sleeves; gently attenuates further into the wings for depth. */
    const val SIDE_BASE_SCALE: Float = 0.90f
    const val SIDE_MIN_SCALE: Float = 0.78f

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

    data class CoverFlowAlbumMetric(
        val index: Int,
        val signedDistance: Float,
        val openFactor: Float,
        val coverSizePx: Float,
        val centerXPx: Float,
        val centerYPx: Float,
        val leftPx: Float,
        val topPx: Float,
        val rotationYDegrees: Float,
        val scale: Float,
        val zIndex: Float,
        val innerShadeAlpha: Float,
        val outerDimAlpha: Float,
        val spineEdgeAlpha: Float,
        val visualLeftPx: Float,
        val visualRightPx: Float,
    )

    /**
     * Core continuous proximity function:
     * 1.0 when albumIndex == carouselPosition, linearly tapering to 0.0 at distance >= 1.0.
     * Note: sum of expansionFactor across all indices equals 1.0 for every continuous position.
     */
    fun expansionFactor(albumIndex: Int, carouselPosition: Float): Float {
        return (1f - abs(albumIndex - carouselPosition)).coerceIn(0f, 1f)
    }

    /**
     * Smooth Hermite easing (smoothstep) for silky 3D fold/unfold interpolation without harsh inflection points.
     */
    fun smoothstep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    /**
     * Computes the exact range of album indices to compose and render for the 3D perspective carousel.
     * Guarantees O(visibleWindow) bounded composition even for 5,000+ albums.
     */
    fun computeCoverFlowVisibleRange(
        carouselPosition: Float,
        albumCount: Int,
        viewportWidthPx: Float,
        coverSizePx: Float,
        maxEachSide: Int = 9,
    ): IntRange {
        if (albumCount <= 0) return IntRange.EMPTY
        val safeCover = coverSizePx.coerceAtLeast(64f)
        val wingStepPx = (safeCover * WING_STEP_FACTOR).coerceAtLeast(16f)
        val firstOffsetPx = safeCover * FIRST_NEIGHBOR_OFFSET_FACTOR
        val halfViewport = viewportWidthPx / 2f
        val remainingWingPx = (halfViewport - firstOffsetPx + safeCover * 0.35f).coerceAtLeast(0f)
        val neededEachSide = (ceil(remainingWingPx / wingStepPx).toInt() + 2).coerceIn(2, maxEachSide)

        val center = carouselPosition.roundToInt().coerceIn(0, albumCount - 1)
        val start = (center - neededEachSide).coerceAtLeast(0)
        val end = (center + neededEachSide).coerceAtMost(albumCount - 1)
        return start..end
    }

    /**
     * C1-continuous odd offset curve placing:
     * - d = 0 at exact viewport center (0)
     * - |d| = 1 at ±(FIRST_NEIGHBOR_OFFSET_FACTOR * coverSizePx)
     * - |d| > 1 linearly spaced by ±(WING_STEP_FACTOR * coverSizePx)
     * Smooth quadratic transition inside [0, 1] matches wing slope at |d| = 1 with zero velocity kink.
     */
    fun computeCoverFlowCenterOffsetPx(
        signedDistance: Float,
        coverSizePx: Float,
        firstNeighborOffsetFactor: Float = FIRST_NEIGHBOR_OFFSET_FACTOR,
        wingStepFactor: Float = WING_STEP_FACTOR,
    ): Float {
        val absD = abs(signedDistance)
        if (absD < 0.0001f) return 0f
        val a = coverSizePx * firstNeighborOffsetFactor
        val b = coverSizePx * wingStepFactor
        val magnitude = if (absD <= 1f) {
            (2f * a - b) * absD + (b - a) * absD * absD
        } else {
            a + (absD - 1f) * b
        }
        return if (signedDistance >= 0f) magnitude else -magnitude
    }

    /**
     * Computes full 3D perspective metrics for every visible album in the Cover Flow gallery.
     *
     * Key invariants:
     * - Only indices with openWeight > 0 (the single active playing album, or transitioning active album)
     *   can reach openFactor > 0 and unfold to rotationY = 0° & scale = 1.0f.
     * - Left-wing albums (signedDistance < 0) tilt with POSITIVE rotationY (+68°) so their outer left edge
     *   stands taller/closer and their inner right edge recedes behind the active center cover.
     * - Right-wing albums (signedDistance > 0) tilt with NEGATIVE rotationY (-68°) so their outer right edge
     *   stands taller/closer and their inner left edge recedes behind the active center cover.
     * - zIndex strictly peaks at the open center album and decreases monotonically outward from center,
     *   creating physical sequential overlapping sleeves.
     */
    fun computeCoverFlowMetrics(
        carouselPosition: Float,
        albumCount: Int,
        viewportWidthPx: Float,
        stageHeightPx: Float,
        coverSizePx: Float,
        visibleRange: IntRange,
        activeOpenIndex: Int,
        openWeightProvider: (index: Int) -> Float = { idx -> if (idx == activeOpenIndex) 1f else 0f },
        isUserDragging: Boolean = false,
        sideTiltDegrees: Float = DEFAULT_SIDE_TILT_DEGREES,
    ): List<CoverFlowAlbumMetric> {
        if (albumCount <= 0 || visibleRange.isEmpty()) return emptyList()

        val clampedPos = carouselPosition.coerceIn(0f, (albumCount - 1).toFloat())
        val viewportCenterX = viewportWidthPx / 2f
        val stageCenterY = stageHeightPx / 2f
        val metrics = ArrayList<CoverFlowAlbumMetric>(visibleRange.last - visibleRange.first + 1)

        for (i in visibleRange) {
            val signedDist = i - clampedPos
            val absDist = abs(signedDist)

            // Center proximity smoothstep: 1.0 at center, 0.0 once 1 full slot away
            val centerProx = smoothstep(1f - absDist)
            val activeWeight = openWeightProvider(i).coerceIn(0f, 1f)
            val openFactor = (activeWeight * centerProx).coerceIn(0f, 1f)

            // Determine 3D Y-axis rotation:
            // Left of center (signedDist < 0) => +sideTiltDegrees (left edge closer, right edge receding)
            // Right of center (signedDist > 0) => -sideTiltDegrees (right edge closer, left edge receding)
            // Center active open album (openFactor == 1) => 0° frontal
            val rotationY = computeAlbumRotationY(
                index = i,
                signedDistance = signedDist,
                openFactor = openFactor,
                activeOpenIndex = activeOpenIndex,
                isUserDragging = isUserDragging,
                sideTiltDegrees = sideTiltDegrees,
            )

            // Depth-attenuated scale: active open cover = 1.0f, side covers recede gently with distance
            val sideDepthScale = (SIDE_BASE_SCALE - ((absDist - 1f).coerceAtLeast(0f) * 0.018f))
                .coerceIn(SIDE_MIN_SCALE, SIDE_BASE_SCALE)
            val scale = sideDepthScale + (1f - sideDepthScale) * openFactor

            val offsetX = computeCoverFlowCenterOffsetPx(
                signedDistance = signedDist,
                coverSizePx = coverSizePx,
            )
            val centerX = viewportCenterX + offsetX
            val leftPx = centerX - coverSizePx / 2f
            val topPx = stageCenterY - coverSizePx / 2f

            // Strictly peak at active open album and decrease outward for physical sleeve stacking
            val zIndex = 100f - (absDist * 2.0f) + (openFactor * 6.0f)

            // Directional shading & outer depth dimming (zero on fully open front cover)
            val closedFactor = 1f - openFactor
            val depthStep = (absDist - 1f).coerceAtLeast(0f)
            val outerDimAlpha = ((0.06f + depthStep * 0.065f).coerceIn(0.06f, 0.36f)) * closedFactor
            val innerShadeAlpha = ((0.50f + depthStep * 0.045f).coerceIn(0.50f, 0.68f)) * closedFactor
            val spineEdgeAlpha = ((abs(rotationY) / sideTiltDegrees).coerceIn(0f, 1f)) * closedFactor

            // Projected horizontal screen bounds for accurate 3D hit-testing
            val cosTheta = cos(Math.toRadians(abs(rotationY).toDouble())).toFloat().coerceAtLeast(0.26f)
            val visualHalfW = (coverSizePx * scale * cosTheta) / 2f

            metrics.add(
                CoverFlowAlbumMetric(
                    index = i,
                    signedDistance = signedDist,
                    openFactor = openFactor,
                    coverSizePx = coverSizePx,
                    centerXPx = centerX,
                    centerYPx = stageCenterY,
                    leftPx = leftPx,
                    topPx = topPx,
                    rotationYDegrees = rotationY,
                    scale = scale,
                    zIndex = zIndex,
                    innerShadeAlpha = innerShadeAlpha,
                    outerDimAlpha = outerDimAlpha,
                    spineEdgeAlpha = spineEdgeAlpha,
                    visualLeftPx = centerX - visualHalfW,
                    visualRightPx = centerX + visualHalfW,
                )
            )
        }
        return metrics
    }

    private fun computeAlbumRotationY(
        index: Int,
        signedDistance: Float,
        openFactor: Float,
        activeOpenIndex: Int,
        isUserDragging: Boolean,
        sideTiltDegrees: Float,
    ): Float {
        if (openFactor >= 0.999f) return 0f

        val absDist = abs(signedDistance)
        // Wing sign: left of center -> +1 (tilts right edge back), right of center -> -1 (tilts left edge back)
        val wingSign = when {
            signedDistance < -0.001f -> 1f
            signedDistance > 0.001f -> -1f
            activeOpenIndex >= 0 && index < activeOpenIndex -> 1f
            else -> -1f
        }

        if (openFactor > 0.001f) {
            // Smoothly unfold/fold between 0° and ±sideTiltDegrees as the active album enters/leaves center
            return wingSign * sideTiltDegrees * (1f - openFactor)
        }

        // Inactive album:
        // Always fully tilted in the wings (|d| >= 0.45)
        if (absDist >= 0.45f) {
            return wingSign * sideTiltDegrees
        }

        // While actively dragging past center, allow smooth continuous flip across 0° so records
        // never snap direction abruptly while crossing the midpoint; once resting, NEVER sit flat!
        return if (isUserDragging) {
            (-signedDistance / 0.45f).coerceIn(-1f, 1f) * sideTiltDegrees
        } else {
            wingSign * sideTiltDegrees
        }
    }

    /**
     * Calibrates Compose graphicsLayer cameraDistance proportionally to the cover size in pixels
     * so 3D perspective trapezoid taper looks consistent across every screen size and DPI.
     */
    fun computeCameraDistance(coverSizePx: Float, density: Float): Float {
        // Compose cameraDistance units correspond to 72px increments; targeting D ≈ 4.1 * coverSizePx
        // yields a natural ~1.25 outer-to-inner edge perspective ratio at 68–70° without extreme distortion.
        val calibrated = (coverSizePx * 4.1f) / 72f
        return calibrated.coerceAtLeast(11f * density.coerceAtLeast(1f))
    }

    /**
     * Legacy helper preserved for virtualization range checks & tests.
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
     * Legacy linear metrics helper preserved for backward-compatible unit verification.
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

        val startIdx = visibleRange.first
        var cursorRawX = if (startIdx <= floorIdx) {
            startIdx * stride
        } else {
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
     * and inertia intensity without overshooting on gentle drags.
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

        if (absVel < 260f) {
            return currentPosition.roundToInt().coerceIn(0, maxIdx)
        }

        val rawAlbumDelta = -(velocityPxPerSec / safeStep) * 0.24f * inertiaIntensity.coerceIn(0.4f, 2.0f)
        val cappedDelta = rawAlbumDelta.coerceIn(-12f, 12f)
        val projected = currentPosition + cappedDelta

        val rounded = projected.roundToInt()
        val finalIdx = if (rounded == currentPosition.roundToInt() && absVel > 550f) {
            if (velocityPxPerSec < 0f) rounded + 1 else rounded - 1
        } else {
            rounded
        }
        return finalIdx.coerceIn(0, maxIdx)
    }

    /**
     * Computes adaptive snap animation duration in ms (target range 250–450 ms).
     */
    fun computeSnapDurationMs(
        currentPosition: Float,
        targetIndex: Int,
        animationSpeed: Float,
        reduceMotion: Boolean,
    ): Int {
        if (reduceMotion) return 90
        val distance = abs(targetIndex - currentPosition)
        val baseMs = (260f + (distance.coerceAtMost(6f) * 28f)).coerceIn(260f, 430f)
        return (baseMs / animationSpeed.coerceIn(0.5f, 1.8f)).roundToInt().coerceIn(220, 450)
    }

    /**
     * Legacy 1D hit test helper preserved for compatibility.
     */
    fun hitTestAlbumIndex(metrics: List<AlbumLayoutMetric>, xPx: Float): Int? {
        val sorted = metrics.sortedByDescending { it.zIndex }
        return sorted.firstOrNull { m -> xPx >= m.leftPx && xPx <= (m.leftPx + m.widthPx) }?.index
    }
}
