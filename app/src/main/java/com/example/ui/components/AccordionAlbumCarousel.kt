package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.PresentationMode
import com.example.animations.CarouselEngine
import com.example.gestures.carouselPointerGestures
import com.example.model.Album
import com.example.ui.theme.AureonColors
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.GestureDefaults
import com.example.utilities.Formatters
import com.example.utilities.lerpPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 3D Perspective Cover Flow Album Carousel for AUREON Hi-Fi:
 * - Real Y-axis 3D transformations (~68–70° lateral tilt) with calibrated camera perspective, depth shading,
 *   and sequential sleeve stacking where closer albums naturally overlap outer albums.
 * - Strictly ONE active playing album stands frontal (0°), centered, square (1:1), and elevated in front,
 *   with its metadata and explicit action buttons cleanly positioned beneath the cover.
 * - All inactive lateral albums remain compressed and tilted in 3D perspective showing partial original artwork.
 * - Simplified horizontal-only gesture system:
 *   * EXCLUSIVELY supports horizontal left/right drag (slow/fast), inertial fling, and automatic centering.
 *   * ZERO tap actions on lateral or central covers, ZERO long-press, ZERO pinch/zoom, ZERO vertical swipes.
 * - Adapts seamlessly across Phone Portrait, Phone Landscape, Tablet Portrait, Tablet Landscape, and Native Car.
 */
@Composable
fun AccordionAlbumCarousel(
    albums: List<Album>,
    carouselPosition: Animatable<Float, *>,
    playingAlbumId: String?,
    isPlaybackActive: Boolean,
    currentTrackTitle: String? = null,
    selectedAlbumId: String? = null,
    autoPlayOnAlbumSelect: Boolean = true,
    onExplorationStarted: () -> Unit,
    onTransitionStarted: (albumId: String) -> Unit,
    onAlbumSelectionConfirmed: (albumId: String) -> Unit,
    onOpenAlbumDetail: (Album) -> Unit,
    onPlayAlbum: (Album) -> Unit,
    onShuffleAlbum: (Album) -> Unit,
    onToggleFavoriteAlbum: (Album) -> Unit,
    onAddAlbumToQueue: (Album) -> Unit,
    onAddAlbumToPlaylist: (Album) -> Unit,
    onShowAlbumInfo: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (albums.isEmpty()) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val touchSlopPx = LocalViewConfiguration.current.touchSlop
    val spec = LocalAdaptiveLayoutSpec.current
    val reduceMotion = spec.isSystemReduceMotion

    var contextMenuAlbum by remember { mutableStateOf<Album?>(null) }
    var lastHapticIndex by remember { mutableIntStateOf(carouselPosition.value.roundToInt()) }
    var activeSnapJob by remember { mutableStateOf<Job?>(null) }
    var isUserDragging by remember { mutableStateOf(false) }

    val pos = carouselPosition.value.coerceIn(0f, (albums.size - 1).toFloat())

    // Single source of truth for the ONLY album allowed to open flat at center:
    // Whenever playback has an active album (playing or paused), ONLY playingAlbumId may be open.
    // Falls back to selectedAlbumId solely before any playback starts (e.g. first launch / visual demo mode).
    val effectiveActiveAlbumId = remember(playingAlbumId, selectedAlbumId, albums) {
        when {
            !playingAlbumId.isNullOrBlank() && albums.any { it.id == playingAlbumId } -> playingAlbumId
            playingAlbumId.isNullOrBlank() && !selectedAlbumId.isNullOrBlank() && albums.any { it.id == selectedAlbumId } -> selectedAlbumId
            playingAlbumId.isNullOrBlank() -> albums.firstOrNull()?.id
            else -> null
        }
    }

    val effectiveActiveIndex = remember(effectiveActiveAlbumId, albums) {
        if (effectiveActiveAlbumId == null) -1 else albums.indexOfFirst { it.id == effectiveActiveAlbumId }
    }

    // Synchronized single-open-album transition state:
    // Previous active album smoothly folds (1 -> 0) while newly active album unfolds (0 -> 1) in 340ms.
    // Guarantees zero simultaneous fully-open albums even under rapid skips.
    var displayedActiveId by remember { mutableStateOf(effectiveActiveAlbumId) }
    var closingAlbumId by remember { mutableStateOf<String?>(null) }
    var closingInitialWeight by remember { mutableFloatStateOf(0f) }
    val activeTransition = remember { Animatable(1f) }

    LaunchedEffect(effectiveActiveAlbumId) {
        if (effectiveActiveAlbumId != displayedActiveId) {
            val previousId = displayedActiveId
            closingInitialWeight = if (previousId != null) activeTransition.value else 0f
            closingAlbumId = previousId
            displayedActiveId = effectiveActiveAlbumId
            if (reduceMotion) {
                activeTransition.snapTo(1f)
                closingAlbumId = null
                closingInitialWeight = 0f
            } else {
                activeTransition.snapTo(0f)
                activeTransition.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                )
                closingAlbumId = null
                closingInitialWeight = 0f
            }
        }
    }

    // Subtle haptic tick ONLY when crossing album indices during active horizontal scrolling
    LaunchedEffect(pos.roundToInt(), isUserDragging) {
        val rounded = pos.roundToInt().coerceIn(0, albums.lastIndex)
        if (rounded != lastHapticIndex) {
            lastHapticIndex = rounded
            if (isUserDragging && GestureDefaults.HAPTIC_FEEDBACK_ENABLED) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Per-album subtle ambient background glow on the AMOLED canvas
    val ambientGlowColor = remember(pos, albums) {
        if (albums.isEmpty()) {
            Color.Transparent
        } else {
            val floorIdx = floor(pos).toInt().coerceIn(0, albums.lastIndex)
            val ceilIdx = ceil(pos).toInt().coerceIn(0, albums.lastIndex)
            val frac = pos - floorIdx
            val blended = lerpPalette(albums[floorIdx].palette, albums[ceilIdx].palette, frac)
            Color(blended.vibrantArgb)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (DesignTokens.AMBIENT_GLOW_INTENSITY > 0.01f && ambientGlowColor != Color.Transparent) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ambientGlowColor.copy(alpha = 0.20f * DesignTokens.AMBIENT_GLOW_INTENSITY),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.maxDimension * 0.44f,
                        )
                    )
                }
            }
            .testTag("accordion_album_carousel")
    ) {
        val viewportWidthDp = maxWidth.value.coerceAtLeast(1f)
        val viewportHeightDp = maxHeight.value.coerceAtLeast(1f)
        val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        val isUltraCompactHeight = viewportHeightDp < 245f
        val metadataHeightDp: Dp = when {
            isUltraCompactHeight -> 58.dp
            spec.mode == PresentationMode.PHONE_LANDSCAPE -> 64.dp
            spec.mode == PresentationMode.NATIVE_CAR && viewportHeightDp < 300f -> 66.dp
            spec.mode == PresentationMode.PHONE_PORTRAIT -> 92.dp
            else -> 98.dp
        }
        val topPaddingDp: Dp = if (isUltraCompactHeight) 2.dp else 8.dp
        val metadataGapDp: Dp = if (isUltraCompactHeight) 4.dp else 12.dp

        val stageHeightDp = (viewportHeightDp - metadataHeightDp.value - topPaddingDp.value - metadataGapDp.value)
            .coerceAtLeast(92f)
        val stageHeightPx = with(density) { stageHeightDp.dp.toPx() }.coerceAtLeast(1f)

        // Adaptive 1:1 square cover dimension per form factor so lateral 3D wings remain well-balanced
        val maxWidthFraction = when (spec.mode) {
            PresentationMode.PHONE_PORTRAIT -> 0.62f
            PresentationMode.PHONE_LANDSCAPE -> 0.34f
            PresentationMode.TABLET_PORTRAIT -> 0.48f
            PresentationMode.TABLET_LANDSCAPE, PresentationMode.ANDROID_AUTO -> 0.36f
            PresentationMode.NATIVE_CAR -> if (spec.isWidePanoramic) 0.30f else 0.36f
        }
        val coverSizeDp = minOf(
            stageHeightDp * 0.94f,
            viewportWidthDp * maxWidthFraction,
        ).coerceAtLeast(86f)
        val coverSizePx = with(density) { coverSizeDp.dp.toPx() }.coerceAtLeast(86f)

        val calibratedCameraDistance = CarouselEngine.computeCameraDistance(
            coverSizePx = coverSizePx,
            density = density.density,
        )

        val dragStepPx = (coverSizePx * 0.56f)
            .coerceAtLeast(110f) / GestureDefaults.DRAG_SENSITIVITY.coerceIn(0.5f, 2.0f)

        val visibleRange = CarouselEngine.computeCoverFlowVisibleRange(
            carouselPosition = pos,
            albumCount = albums.size,
            viewportWidthPx = viewportWidthPx,
            coverSizePx = coverSizePx,
        )

        val transitionProgress = activeTransition.value
        val metrics = CarouselEngine.computeCoverFlowMetrics(
            carouselPosition = pos,
            albumCount = albums.size,
            viewportWidthPx = viewportWidthPx,
            stageHeightPx = stageHeightPx,
            coverSizePx = coverSizePx,
            visibleRange = visibleRange,
            activeOpenIndex = effectiveActiveIndex,
            openWeightProvider = { idx ->
                val id = albums.getOrNull(idx)?.id
                when {
                    id != null && id == displayedActiveId -> transitionProgress
                    id != null && id == closingAlbumId -> closingInitialWeight * (1f - transitionProgress)
                    else -> 0f
                }
            },
            isUserDragging = isUserDragging,
        )

        fun cancelPendingSnap() {
            activeSnapJob?.cancel()
            activeSnapJob = null
        }

        fun animateToIndex(targetIdx: Int) {
            val clamped = targetIdx.coerceIn(0, albums.lastIndex)
            val targetAlbum = albums.getOrNull(clamped) ?: return
            cancelPendingSnap()
            onTransitionStarted(targetAlbum.id)

            activeSnapJob = scope.launch {
                val durationMs = CarouselEngine.computeSnapDurationMs(
                    currentPosition = carouselPosition.value,
                    targetIndex = clamped,
                    animationSpeed = GestureDefaults.ANIMATION_SPEED,
                    reduceMotion = reduceMotion,
                )
                val result = if (reduceMotion) {
                    carouselPosition.animateTo(
                        targetValue = clamped.toFloat(),
                        animationSpec = tween(durationMs, easing = FastOutSlowInEasing),
                    )
                } else {
                    carouselPosition.animateTo(
                        targetValue = clamped.toFloat(),
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMediumLow * GestureDefaults.ANIMATION_SPEED.coerceIn(0.6f, 1.6f),
                        ),
                    )
                }
                // Confirm ONLY when centering animation finishes cleanly without interruption
                if (result.endReason == AnimationEndReason.Finished) {
                    onAlbumSelectionConfirmed(targetAlbum.id)
                }
            }
        }

        // Resolve the single active open album and its current open visibility for the bottom metadata block
        val activeAlbumMetric = metrics.firstOrNull {
            albums.getOrNull(it.index)?.id == effectiveActiveAlbumId
        }
        val activeAlbum = if (effectiveActiveIndex in albums.indices) albums[effectiveActiveIndex] else null
        val activeMetadataAlpha = ((activeAlbumMetric?.openFactor ?: 0f) - 0.18f)
            .div(0.82f)
            .coerceIn(0f, 1f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPaddingDp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 3D Perspective Cover Flow Stage — strictly horizontal drag & inertia only
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeightDp.dp)
                    .carouselPointerGestures(
                        key = albums.size,
                        touchSlopPx = touchSlopPx,
                        onHorizontalDragStart = {
                            isUserDragging = true
                            cancelPendingSnap()
                            onExplorationStarted()
                            scope.launch { carouselPosition.stop() }
                        },
                        onHorizontalDragDelta = { deltaPx ->
                            val maxPos = (albums.size - 1).coerceAtLeast(0).toFloat()
                            val next = (carouselPosition.value - (deltaPx / dragStepPx)).coerceIn(0f, maxPos)
                            scope.launch { carouselPosition.snapTo(next) }
                        },
                        onHorizontalDragEnd = { velocityPxPerSec ->
                            isUserDragging = false
                            val target = CarouselEngine.computeInertialTargetIndex(
                                currentPosition = carouselPosition.value,
                                velocityPxPerSec = velocityPxPerSec,
                                dragStepPx = dragStepPx,
                                albumCount = albums.size,
                                inertiaIntensity = GestureDefaults.INERTIA_INTENSITY,
                            )
                            animateToIndex(target)
                        },
                    )
                    .testTag("coverflow_3d_stage"),
            ) {
                Layout(
                    content = {
                        for (metric in metrics) {
                            val album = albums[metric.index]
                            key(album.id) {
                                CoverFlowAlbumSleeve(
                                    album = album,
                                    metric = metric,
                                    cameraDistance = calibratedCameraDistance,
                                    isPlayingThisAlbum = album.id == playingAlbumId,
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) { measurables, constraints ->
                    val fixedSize = coverSizePx.roundToInt().coerceAtLeast(1)
                    val fixedConstraints = Constraints.fixed(fixedSize, fixedSize)
                    val placeables = measurables.map { measurable ->
                        measurable.measure(fixedConstraints)
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEachIndexed { idx, placeable ->
                            val metric = metrics[idx]
                            placeable.place(
                                x = metric.leftPx.roundToInt(),
                                y = metric.topPx.roundToInt(),
                                zIndex = metric.zIndex,
                            )
                        }
                    }
                }

                // Contextual dropdown menu opened EXCLUSIVELY via the explicit "..." button on the active album
                val menuAlbum = contextMenuAlbum
                if (menuAlbum != null) {
                    Box(modifier = Modifier.align(Alignment.Center)) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { contextMenuAlbum = null },
                            containerColor = AureonColors.ContainerSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Reproducir álbum", color = AureonColors.TextPrimary) },
                                onClick = {
                                    contextMenuAlbum = null
                                    onPlayAlbum(menuAlbum)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Reproducir aleatoriamente", color = AureonColors.TextPrimary) },
                                onClick = {
                                    contextMenuAlbum = null
                                    onShuffleAlbum(menuAlbum)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Ver canciones del álbum", color = AureonColors.TextPrimary) },
                                onClick = {
                                    contextMenuAlbum = null
                                    onOpenAlbumDetail(menuAlbum)
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (menuAlbum.isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                                        color = AureonColors.TextPrimary,
                                    )
                                },
                                onClick = {
                                    contextMenuAlbum = null
                                    onToggleFavoriteAlbum(menuAlbum)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Añadir a la cola", color = AureonColors.TextPrimary) },
                                onClick = {
                                    contextMenuAlbum = null
                                    onAddAlbumToQueue(menuAlbum)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Añadir a playlist", color = AureonColors.TextPrimary) },
                                onClick = {
                                    contextMenuAlbum = null
                                    onAddAlbumToPlaylist(menuAlbum)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Información del álbum", color = AureonColors.TextPrimary) },
                                onClick = {
                                    contextMenuAlbum = null
                                    onShowAlbumInfo(menuAlbum)
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(metadataGapDp))

            // Centered active album metadata + explicit buttons strictly beneath the active square cover
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(metadataHeightDp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (activeAlbum != null && activeMetadataAlpha > 0.02f) {
                    ActiveAlbumMetadataPanel(
                        album = activeAlbum,
                        alpha = activeMetadataAlpha,
                        isCompact = isUltraCompactHeight || spec.mode == PresentationMode.PHONE_LANDSCAPE,
                        isAlbumCurrentlyPlaying = activeAlbum.id == playingAlbumId,
                        isPlaybackActive = isPlaybackActive,
                        currentTrackTitle = if (activeAlbum.id == playingAlbumId) currentTrackTitle else null,
                        onPlayClick = { onPlayAlbum(activeAlbum) },
                        onMoreClick = { contextMenuAlbum = activeAlbum },
                        modifier = Modifier
                            .widthIn(max = (coverSizeDp + 136f).dp)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Single physical 1:1 square album sleeve rendered with real 3D Y-axis perspective transformation:
 * - Active front album: 0° rotation, 100% pure unobstructed artwork, crisp hairline rim, elevated drop shadow.
 * - Inactive lateral sleeves: ~68° Y-rotation with calibrated camera perspective, real partial original cover art,
 *   directional inner-fold depth shadow, subtle outer vinyl spine strip with vertical title, and crisp outer bevel.
 * - Pure visual + horizontal drag surface: never responds to taps, long-presses, or pinch gestures.
 */
@Composable
private fun CoverFlowAlbumSleeve(
    album: Album,
    metric: CarouselEngine.CoverFlowAlbumMetric,
    cameraDistance: Float,
    isPlayingThisAlbum: Boolean,
) {
    val isLeftWing = metric.rotationYDegrees > 0.5f
    val isRightWing = metric.rotationYDegrees < -0.5f
    val cornerDp = (2f + 2f * metric.openFactor).dp
    val sleeveShape = RoundedCornerShape(cornerDp)
    val rimAlpha = 0.14f + 0.06f * metric.openFactor
    val elevationDp = (2f + 16f * metric.openFactor).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(metric.zIndex)
            .graphicsLayer {
                rotationY = metric.rotationYDegrees
                this.cameraDistance = cameraDistance
                scaleX = metric.scale
                scaleY = metric.scale
                transformOrigin = TransformOrigin.Center
                clip = false
            }
            .shadow(
                elevation = elevationDp,
                shape = sleeveShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(sleeveShape)
            .background(Color(album.palette.darkArgb))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = rimAlpha),
                shape = sleeveShape,
            )
            .testTag("carousel_album_item_${metric.index}"),
    ) {
        // Real 1:1 original square album cover art
        ArtworkImage(
            artworkUri = album.artworkUri,
            title = album.title,
            palette = album.palette,
            contentDescription = "Carátula de ${album.title}",
            cornerRadius = 0.dp,
            seed = album.demoSeed.takeIf { it != 0 } ?: album.id.hashCode(),
            isThumbnail = false,
            modifier = Modifier.fillMaxSize(),
        )

        // Directional 3D perspective depth shadow darkening toward the inner receding edge behind the center cover
        if (metric.innerShadeAlpha > 0.01f || metric.outerDimAlpha > 0.01f) {
            val shadeColors = if (isLeftWing) {
                listOf(
                    Color.Black.copy(alpha = metric.outerDimAlpha),
                    Color.Black.copy(alpha = (metric.outerDimAlpha + metric.innerShadeAlpha) * 0.42f),
                    Color.Black.copy(alpha = metric.innerShadeAlpha),
                )
            } else {
                listOf(
                    Color.Black.copy(alpha = metric.innerShadeAlpha),
                    Color.Black.copy(alpha = (metric.outerDimAlpha + metric.innerShadeAlpha) * 0.42f),
                    Color.Black.copy(alpha = metric.outerDimAlpha),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(colors = shadeColors))
            )
        }

        // Physical vinyl/CD outer spine edge detail on tilted side sleeves (matching reference geometry)
        if (metric.spineEdgeAlpha > 0.04f && (isLeftWing || isRightWing)) {
            val spineAlignment = if (isLeftWing) Alignment.CenterStart else Alignment.CenterEnd
            val bevelAlignment = if (isLeftWing) Alignment.CenterStart else Alignment.CenterEnd

            if (isLeftWing) {
                Box(
                    modifier = Modifier
                        .align(spineAlignment)
                        .fillMaxHeight()
                        .width(18.dp)
                        .background(
                            Color(album.palette.spineBackgroundArgb)
                                .copy(alpha = 0.62f * metric.spineEdgeAlpha)
                        )
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Row(
                        modifier = Modifier
                            .alpha(metric.spineEdgeAlpha)
                            .rotateClockwiseVerticalLayout(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isPlayingThisAlbum) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(AureonColors.PlayingIndicator)
                            )
                        }
                        Text(
                            text = album.title,
                            color = Color(album.palette.onSpineTextArgb).copy(alpha = 0.88f),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Crisp specular edge rim along the closest vertical edge to separate stacked sleeves cleanly on AMOLED black
            Box(
                modifier = Modifier
                    .align(bevelAlignment)
                    .fillMaxHeight()
                    .width(1.2.dp)
                    .background(Color.White.copy(alpha = 0.24f * metric.spineEdgeAlpha))
            )
        }
    }
}

/**
 * Clean centered metadata & explicit action buttons strictly for the single active open album,
 * anchored directly below the frontal square artwork.
 */
@Composable
private fun ActiveAlbumMetadataPanel(
    album: Album,
    alpha: Float,
    isCompact: Boolean,
    isAlbumCurrentlyPlaying: Boolean,
    isPlaybackActive: Boolean,
    currentTrackTitle: String?,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .alpha(alpha)
            .testTag("active_album_metadata_${album.id}"),
        contentAlignment = Alignment.Center,
    ) {
        // Explicit left flanking contextual menu button (48dp accessible touch target)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onMoreClick)
                .semantics { contentDescription = "Opciones del álbum ${album.title}" }
                .testTag("album_more_button_${album.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = null,
                    tint = AureonColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Centered album identity (pure display text, non-interactive)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 54.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 1.dp else 3.dp),
        ) {
            Text(
                text = album.title,
                color = AureonColors.TextPrimary,
                style = (if (isCompact) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.headlineSmall
                }).copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val artistYearText = if (album.year > 0) {
                "${album.artist} · ${album.year}"
            } else {
                album.artist
            }
            Text(
                text = artistYearText,
                color = AureonColors.TextSecondary,
                style = if (isCompact) {
                    MaterialTheme.typography.bodySmall
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val activeTrackName = if (isAlbumCurrentlyPlaying) {
                currentTrackTitle?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            if (activeTrackName != null) {
                val pulseAlpha = if (isPlaybackActive) {
                    val infiniteTransition = rememberInfiniteTransition(label = "coverflow_playing_pulse")
                    val animated by infiniteTransition.animateFloat(
                        initialValue = 0.50f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "coverflow_playing_alpha",
                    )
                    animated
                } else {
                    0.48f
                }

                Row(
                    modifier = Modifier.testTag("album_card_playing_track_${album.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = if (isPlaybackActive) "Reproduciendo" else "En pausa",
                        tint = AureonColors.TextPrimary.copy(alpha = pulseAlpha),
                        modifier = Modifier.size(if (isCompact) 13.dp else 15.dp),
                    )
                    AnimatedContent(
                        targetState = activeTrackName,
                        transitionSpec = {
                            fadeIn(tween(180, easing = FastOutSlowInEasing))
                                .togetherWith(fadeOut(tween(140, easing = FastOutSlowInEasing)))
                        },
                        label = "coverflow_active_track_title",
                    ) { trackTitle ->
                        Text(
                            text = trackTitle,
                            color = AureonColors.TextPrimary.copy(alpha = 0.90f),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = if (isCompact) 11.5.sp else 13.sp,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else if (!isCompact) {
                Text(
                    text = Formatters.formatTrackCount(album.trackCount),
                    color = AureonColors.TextSecondary.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }

        // Explicit right flanking primary Play/Pause button (48dp accessible touch target)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onPlayClick)
                .semantics {
                    contentDescription = if (isAlbumCurrentlyPlaying && isPlaybackActive) {
                        "Pausar ${album.title}"
                    } else {
                        "Reproducir álbum ${album.title}"
                    }
                }
                .testTag("album_play_button_${album.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isAlbumCurrentlyPlaying && isPlaybackActive) {
                        Icons.Rounded.Pause
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = null,
                    tint = AureonColors.TextPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

/**
 * Rotates spine label 90 degrees clockwise while swapping width/height constraints
 * so long album titles truncate cleanly along the vertical sleeve edge.
 */
private fun Modifier.rotateClockwiseVerticalLayout(): Modifier = this.layout { measurable, constraints ->
    val rotatedConstraints = Constraints(
        minWidth = 0,
        maxWidth = constraints.maxHeight,
        minHeight = 0,
        maxHeight = constraints.maxWidth,
    )
    val placeable = measurable.measure(rotatedConstraints)
    layout(width = placeable.height, height = placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2,
        ) {
            rotationZ = 90f
        }
    }
}
