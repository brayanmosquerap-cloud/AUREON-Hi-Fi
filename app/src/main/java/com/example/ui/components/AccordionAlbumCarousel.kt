package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.PresentationMode
import com.example.animations.CarouselEngine
import com.example.gestures.carouselPointerGestures
import com.example.model.Album
import com.example.ui.theme.AureonColors
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.GestureDefaults
import com.example.utilities.lerpPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Signature AccordionAlbumCarousel (Album Spine Carousel):
 * - Custom Compose Layout computing continuous width expansion/compression in O(visibleWindow)
 * - Direct finger-tracking horizontal drag with velocity-based inertia and automatic centering
 * - Immediate animation cancellation on new touch down
 * - Preserves vinyl-spine aesthetic across phones, tablets, and parked automotive displays
 * - Center card tap opens AlbumDetailScreen; side spine tap centers, expands, and confirms selection
 * - Long-press or "..." opens full contextual album menu
 * - 2-finger pinch zoom opens cover lightbox without accidental horizontal scroll
 */
@Composable
fun AccordionAlbumCarousel(
    albums: List<Album>,
    carouselPosition: Animatable<Float, *>,
    playingAlbumId: String?,
    isPlaybackActive: Boolean,
    currentTrackTitle: String? = null,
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
    var zoomedAlbum by remember { mutableStateOf<Album?>(null) }
    var pinchAccumulator by remember { mutableFloatStateOf(1f) }
    var lastHapticIndex by remember { mutableStateOf(carouselPosition.value.roundToInt()) }
    var activeSnapJob by remember { mutableStateOf<Job?>(null) }

    val pos = carouselPosition.value.coerceIn(0f, (albums.size - 1).toFloat())

    // Trigger subtle haptic tick when crossing confirmed album indices during interactive gestures
    LaunchedEffect(pos.roundToInt()) {
        val rounded = pos.roundToInt().coerceIn(0, albums.lastIndex)
        if (rounded != lastHapticIndex) {
            lastHapticIndex = rounded
            if (GestureDefaults.HAPTIC_FEEDBACK_ENABLED) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Per-album ambient background glow is preserved regardless of global manual accent mode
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
                                ambientGlowColor.copy(alpha = 0.22f * DesignTokens.AMBIENT_GLOW_INTENSITY),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height * 0.48f),
                            radius = size.maxDimension * 0.45f,
                        )
                    )
                }
            }
            .testTag("accordion_album_carousel")
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val viewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Adaptive locked design dimensions:
        // On TABLET_LANDSCAPE, spec supplies exact DesignTokens (52dp spine, 6dp gap) with zero drift.
        val collapsedWidthPx = with(density) {
            (spec.collapsedSpineWidthDp / DesignTokens.CAROUSEL_DENSITY)
                .coerceIn(36f, 64f).dp.toPx()
        }
        val gapPx = with(density) {
            (spec.albumGapDp / DesignTokens.CAROUSEL_DENSITY).coerceIn(4f, 10f).dp.toPx()
        }

        // Compute ideal expanded card width per presentation mode so top artwork stays 1:1 square
        val expandedWidthPx = when (spec.mode) {
            PresentationMode.PHONE_PORTRAIT -> {
                val metadataFooterPx = with(density) { 140.dp.toPx() }
                val maxCoverHeightPx = (viewportHeightPx * 0.94f - metadataFooterPx).coerceAtLeast(120f)
                val heightDrivenPx = maxCoverHeightPx + with(density) { 24.dp.toPx() }
                // Reserve space for at least 1 visible vinyl spine on each side
                val maxForSideSpinesPx = (viewportWidthPx - (collapsedWidthPx + gapPx) * 2.2f)
                    .coerceAtLeast(viewportWidthPx * 0.56f)
                val widthTargetPx = (viewportWidthPx * 0.66f).coerceAtMost(maxForSideSpinesPx)
                minOf(heightDrivenPx, widthTargetPx).coerceIn(
                    minimumValue = (collapsedWidthPx * 3.0f).coerceAtMost(viewportWidthPx * 0.70f),
                    maximumValue = (viewportWidthPx * 0.68f).coerceAtLeast(collapsedWidthPx * 3.0f),
                )
            }

            PresentationMode.PHONE_LANDSCAPE -> {
                val metadataFooterPx = with(density) {
                    if (viewportHeightPx < with(density) { 260.dp.toPx() }) 98.dp.toPx() else 124.dp.toPx()
                }
                val maxCoverHeightPx = (viewportHeightPx * 0.94f - metadataFooterPx).coerceAtLeast(92f)
                val desiredPx = maxCoverHeightPx + with(density) { 20.dp.toPx() }
                desiredPx.coerceIn(
                    minimumValue = (collapsedWidthPx * 2.6f).coerceAtMost(viewportWidthPx * 0.45f),
                    maximumValue = (viewportWidthPx * 0.36f).coerceAtLeast(collapsedWidthPx * 2.8f),
                )
            }

            PresentationMode.TABLET_PORTRAIT -> {
                val metadataFooterPx = with(density) { 148.dp.toPx() }
                val maxCoverHeightPx = (viewportHeightPx * 0.92f - metadataFooterPx).coerceAtLeast(160f)
                val desiredPx = (maxCoverHeightPx + with(density) { 28.dp.toPx() }) * DesignTokens.COVER_SIZE_SCALE
                desiredPx.coerceIn(
                    minimumValue = (collapsedWidthPx * 3.2f).coerceAtMost(viewportWidthPx * 0.62f),
                    maximumValue = (viewportWidthPx * 0.56f).coerceAtLeast(collapsedWidthPx * 3.4f),
                )
            }

            PresentationMode.NATIVE_CAR -> {
                val metadataFooterPx = with(density) { if (spec.isCompactHeight) 110.dp.toPx() else 148.dp.toPx() }
                val maxCoverHeightPx = (viewportHeightPx * 0.94f - metadataFooterPx).coerceAtLeast(120f)
                val desiredPx = (maxCoverHeightPx + with(density) { 26.dp.toPx() }) * DesignTokens.COVER_SIZE_SCALE
                val maxRatio = if (spec.isWidePanoramic) 0.36f else 0.44f
                desiredPx.coerceIn(
                    minimumValue = (collapsedWidthPx * 2.8f).coerceAtMost(viewportWidthPx * 0.55f),
                    maximumValue = (viewportWidthPx * maxRatio).coerceAtLeast(collapsedWidthPx * 3.0f),
                )
            }

            PresentationMode.TABLET_LANDSCAPE, PresentationMode.ANDROID_AUTO -> {
                // Exact reference tablet horizontal formula preserved untouched
                val metadataFooterPx = with(density) { 148.dp.toPx() }
                val maxCoverHeightPx = (viewportHeightPx * 0.94f - metadataFooterPx).coerceAtLeast(140f)
                val desiredExpandedPx = (maxCoverHeightPx + with(density) { 28.dp.toPx() }) * DesignTokens.COVER_SIZE_SCALE
                desiredExpandedPx.coerceIn(
                    minimumValue = (collapsedWidthPx * 2.8f).coerceAtMost(viewportWidthPx * 0.72f),
                    maximumValue = (viewportWidthPx * 0.44f).coerceAtLeast(collapsedWidthPx * 3.0f),
                )
            }
        }

        val dragStepPx = ((expandedWidthPx - collapsedWidthPx) * 0.82f)
            .coerceAtLeast(110f) / GestureDefaults.DRAG_SENSITIVITY.coerceIn(0.5f, 2.0f)

        val visibleRange = CarouselEngine.computeVisibleIndexRange(
            carouselPosition = pos,
            albumCount = albums.size,
            viewportWidthPx = viewportWidthPx,
            collapsedWidthPx = collapsedWidthPx,
            gapPx = gapPx,
        )

        val metrics = CarouselEngine.computeVisibleMetrics(
            carouselPosition = pos,
            albumCount = albums.size,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            collapsedWidthPx = collapsedWidthPx,
            expandedWidthPx = expandedWidthPx,
            gapPx = gapPx,
            visibleRange = visibleRange,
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
                            dampingRatio = 0.84f,
                            stiffness = Spring.StiffnessMediumLow * GestureDefaults.ANIMATION_SPEED.coerceIn(0.6f, 1.6f),
                        ),
                    )
                }
                // Confirm ONLY when centering animation completes cleanly without interruption
                if (result.endReason == AnimationEndReason.Finished) {
                    onAlbumSelectionConfirmed(targetAlbum.id)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .carouselPointerGestures(
                    key = albums.size,
                    scope = scope,
                    pinchZoomEnabled = GestureDefaults.PINCH_ZOOM_ENABLED && !spec.isNativeCarMode,
                    touchSlopPx = touchSlopPx,
                    onTouchDownCancelAnimation = {
                        cancelPendingSnap()
                        scope.launch { carouselPosition.stop() }
                    },
                    onHorizontalDragDelta = { deltaPx ->
                        cancelPendingSnap()
                        onExplorationStarted()
                        val maxPos = (albums.size - 1).coerceAtLeast(0).toFloat()
                        val next = (carouselPosition.value - (deltaPx / dragStepPx)).coerceIn(0f, maxPos)
                        scope.launch { carouselPosition.snapTo(next) }
                    },
                    onHorizontalDragEnd = { velocityPxPerSec ->
                        val target = CarouselEngine.computeInertialTargetIndex(
                            currentPosition = carouselPosition.value,
                            velocityPxPerSec = velocityPxPerSec,
                            dragStepPx = dragStepPx,
                            albumCount = albums.size,
                            inertiaIntensity = GestureDefaults.INERTIA_INTENSITY,
                        )
                        animateToIndex(target)
                    },
                    onTapAt = { offset ->
                        val hitIndex = CarouselEngine.hitTestAlbumIndex(metrics, offset.x) ?: return@carouselPointerGestures
                        val hitAlbum = albums.getOrNull(hitIndex) ?: return@carouselPointerGestures
                        val currentCenter = carouselPosition.value.roundToInt()
                        if (hitIndex == currentCenter && abs(carouselPosition.value - hitIndex) < 0.2f) {
                            // Tapping central expanded album opens AlbumDetailScreen
                            onOpenAlbumDetail(hitAlbum)
                        } else {
                            // Tapping a side spine centers, expands, and confirms selection upon finish
                            animateToIndex(hitIndex)
                        }
                    },
                    onLongPressAt = { offset ->
                        val hitIndex = CarouselEngine.hitTestAlbumIndex(metrics, offset.x) ?: return@carouselPointerGestures
                        val hitAlbum = albums.getOrNull(hitIndex) ?: return@carouselPointerGestures
                        if (GestureDefaults.HAPTIC_FEEDBACK_ENABLED) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        contextMenuAlbum = hitAlbum
                    },
                    onPinchZoomChanged = { zoomRatio ->
                        pinchAccumulator = (pinchAccumulator * zoomRatio).coerceIn(0.75f, 2.5f)
                        if (pinchAccumulator > 1.24f && zoomedAlbum == null) {
                            val centerIdx = carouselPosition.value.roundToInt().coerceIn(0, albums.lastIndex)
                            zoomedAlbum = albums.getOrNull(centerIdx)
                        }
                    },
                    onPinchZoomEnded = {
                        pinchAccumulator = 1f
                    },
                )
        ) {
            // Custom Layout places every visible album at its exact dynamic width and offset
            Layout(
                content = {
                    for (metric in metrics) {
                        val album = albums[metric.index]
                        key(album.id) {
                            AccordionAlbumSlot(
                                album = album,
                                metric = metric,
                                isPlayingThisAlbum = album.id == playingAlbumId,
                                isPlaybackActive = isPlaybackActive,
                                currentTrackTitle = if (album.id == playingAlbumId) currentTrackTitle else null,
                                onPlayClick = { onPlayAlbum(album) },
                                onMoreClick = { contextMenuAlbum = album },
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val placeables = measurables.mapIndexed { idx, measurable ->
                    val metric = metrics[idx]
                    val w = metric.widthPx.roundToInt().coerceAtLeast(1)
                    val h = metric.heightPx.roundToInt().coerceAtLeast(1)
                    measurable.measure(Constraints.fixed(w, h))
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

            // Contextual menu dialog/dropdown for long-press or "..." tap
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
    }

    // Multi-touch pinch-to-zoom cover viewer (pinch-in closes cleanly back to carousel)
    val activeZoomAlbum = zoomedAlbum
    if (activeZoomAlbum != null) {
        CoverZoomDialog(
            album = activeZoomAlbum,
            onDismiss = { zoomedAlbum = null },
        )
    }
}

@Composable
private fun AccordionAlbumSlot(
    album: Album,
    metric: CarouselEngine.AlbumLayoutMetric,
    isPlayingThisAlbum: Boolean,
    isPlaybackActive: Boolean,
    currentTrackTitle: String?,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    // Interpolate background smoothly between collapsed spine tone and expanded card tone
    val spineBg = Color(album.palette.spineBackgroundArgb)
    val cardBg = Color(album.palette.dominantArgb)
    val blendedBg = androidx.compose.ui.graphics.lerp(spineBg, cardBg, metric.expansionFactor)
    val cornerDp = (12f + 6f * metric.expansionFactor).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(metric.zIndex)
            .clip(RoundedCornerShape(cornerDp))
            .background(blendedBg)
            .testTag("carousel_album_item_${metric.index}")
    ) {
        if (metric.spineContentAlpha > 0.02f) {
            AlbumSpine(
                album = album,
                contentAlpha = metric.spineContentAlpha,
                isCurrentlyPlaying = isPlayingThisAlbum,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (metric.cardContentAlpha > 0.02f) {
            ExpandedAlbumCard(
                album = album,
                contentAlpha = metric.cardContentAlpha,
                isAlbumCurrentlyPlaying = isPlayingThisAlbum,
                isPlaybackActive = isPlaybackActive,
                currentTrackTitle = currentTrackTitle,
                onPlayClick = onPlayClick,
                onMoreClick = onMoreClick,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun CoverZoomDialog(
    album: Album,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1.05f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.90f))
                .clickable(onClick = onDismiss)
                .pointerInput(album.id) {
                    detectTransformGestures { _, _, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.65f, 2.4f)
                        if (scale < 0.82f) {
                            onDismiss()
                        }
                    }
                }
                .padding(32.dp)
                .testTag("cover_zoom_dialog"),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 520.dp),
            ) {
                ArtworkImage(
                    artworkUri = album.artworkUri,
                    title = album.title,
                    palette = album.palette,
                    contentDescription = "Carátula ampliada de ${album.title}",
                    cornerRadius = 18.dp,
                    seed = album.demoSeed.takeIf { it != 0 } ?: album.id.hashCode(),
                    isThumbnail = false,
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = album.title,
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = if (album.year > 0) "${album.artist} • ${album.year}" else album.artist,
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .testTag("cover_zoom_close"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar ampliación",
                    tint = AureonColors.TextPrimary,
                )
            }
        }
    }
}
