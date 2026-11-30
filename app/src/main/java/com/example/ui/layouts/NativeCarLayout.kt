package com.example.ui.layouts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.model.Album
import com.example.model.AlbumColorPalette
import com.example.model.LibraryCategory
import com.example.model.PlaybackState
import com.example.navigation.AppShell
import com.example.ui.components.ArtworkImage
import com.example.ui.theme.AureonColors
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters
import com.example.viewmodel.LibraryUiState
import kotlinx.coroutines.launch

/**
 * Panoramic native Android head-unit layout (1024x600, 1280x720, 1280x480, 1920x720, 1920x1080).
 *
 * Safety-by-default & unified top-navigation design:
 * - ZERO sidebars, ZERO navigation drawers, and ZERO app bottom navigation bars.
 * - Starts in Driving-Safe Simplified Mode with oversized tactile targets (>= 52dp), high contrast,
 *   large 1:1 album cover, simple Previous/Next album stepping, and full-width MiniPlayer.
 * - Parked Mode unlocks the full vinyl carousel and the unified customizable top navigation bar.
 */
@Composable
fun NativeCarLayout(
    libraryState: LibraryUiState,
    playbackState: PlaybackState,
    activeCategory: LibraryCategory,
    isSearchOpen: Boolean,
    carouselPosition: Animatable<Float, *>,
    onSelectCategory: (LibraryCategory) -> Unit,
    onOpenSearch: () -> Unit,
    onStepAlbumConfirmed: (Album, Int) -> Unit,
    onToggleFavoriteTrack: () -> Unit,
    onOpenQueue: () -> Unit,
    topBar: (@Composable () -> Unit)?,
    miniPlayer: @Composable () -> Unit,
    fullParkedContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAdaptiveLayoutSpec.current
    val extended = LocalAureonColors.current
    val scope = rememberCoroutineScope()

    // Always default to driving-safe simplified mode; parked exploration requires explicit confirmation
    var isParkedUnlocked by rememberSaveable { mutableStateOf(false) }
    var showParkedConfirmDialog by remember { mutableStateOf(false) }
    var pendingOpenSearchAfterUnlock by remember { mutableStateOf(false) }

    BackHandler(enabled = isParkedUnlocked && (isSearchOpen || activeCategory != LibraryCategory.ALBUMS)) {
        onSelectCategory(LibraryCategory.ALBUMS)
    }

    if (isParkedUnlocked) {
        // Parked panoramic mode: full vinyl carousel + unified customizable top navigation bar
        AppShell(
            topBar = topBar,
            miniPlayer = miniPlayer,
            content = fullParkedContent,
            trailingHeaderAction = {
                CarActionPill(
                    icon = Icons.Rounded.DirectionsCar,
                    label = stringResource(R.string.car_mode_driving_label),
                    height = if (spec.isCompactHeight) 44.dp else 48.dp,
                    highlighted = false,
                    onClick = {
                        isParkedUnlocked = false
                        if (isSearchOpen || activeCategory != LibraryCategory.ALBUMS) {
                            onSelectCategory(LibraryCategory.ALBUMS)
                        }
                    },
                    testTag = "car_safety_mode_toggle",
                )
            },
            modifier = modifier.testTag("native_car_parked_layout"),
        )
    } else {
        // Driving-safe panoramic simplified mode (ZERO sidebars or drawers)
        val currentAlbum = remember(playbackState.playingAlbumId, libraryState.albums, libraryState.selectedAlbumIndex) {
            libraryState.albums.firstOrNull { it.id == playbackState.playingAlbumId }
                ?: libraryState.albums.getOrNull(
                    libraryState.selectedAlbumIndex.coerceIn(0, (libraryState.albums.size - 1).coerceAtLeast(0))
                )
        }
        val activeIndex = remember(currentAlbum?.id, libraryState.albums) {
            val idx = if (currentAlbum != null) libraryState.albums.indexOfFirst { it.id == currentAlbum.id } else 0
            idx.coerceAtLeast(0)
        }
        val glowColor = Color((currentAlbum?.palette ?: AlbumColorPalette.Default).vibrantArgb)
        val isUltraLowHeight = spec.heightDp < 520f

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(extended.canvasBackground)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.24f * DesignTokens.AMBIENT_GLOW_INTENSITY),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.28f, size.height * 0.45f),
                            radius = size.maxDimension * 0.55f,
                        )
                    )
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    horizontal = if (isUltraLowHeight) 14.dp else 20.dp,
                    vertical = if (isUltraLowHeight) 6.dp else 10.dp,
                )
                .testTag("native_car_driving_layout"),
            verticalArrangement = Arrangement.spacedBy(if (isUltraLowHeight) 6.dp else 10.dp),
        ) {
            CarDrivingHeaderBar(
                isCompactHeight = isUltraLowHeight,
                onRequestSearch = {
                    pendingOpenSearchAfterUnlock = true
                    showParkedConfirmDialog = true
                },
                onRequestParkedUnlock = {
                    pendingOpenSearchAfterUnlock = false
                    showParkedConfirmDialog = true
                },
                onOpenQueue = onOpenQueue,
            )

            // Panoramic Now-Playing + Oversized Album Stepper
            CarDrivingHeroPanel(
                album = currentAlbum,
                playbackState = playbackState,
                canStepPrevious = libraryState.albums.size > 1 && activeIndex > 0,
                canStepNext = libraryState.albums.size > 1 && activeIndex < libraryState.albums.lastIndex,
                isUltraLowHeight = isUltraLowHeight,
                onPreviousAlbum = {
                    val prevIdx = (activeIndex - 1).coerceAtLeast(0)
                    val prevAlbum = libraryState.albums.getOrNull(prevIdx) ?: return@CarDrivingHeroPanel
                    scope.launch {
                        carouselPosition.animateTo(
                            targetValue = prevIdx.toFloat(),
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                        )
                    }
                    onStepAlbumConfirmed(prevAlbum, prevIdx)
                },
                onNextAlbum = {
                    val nextIdx = (activeIndex + 1).coerceAtMost(libraryState.albums.lastIndex)
                    val nextAlbum = libraryState.albums.getOrNull(nextIdx) ?: return@CarDrivingHeroPanel
                    scope.launch {
                        carouselPosition.animateTo(
                            targetValue = nextIdx.toFloat(),
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                        )
                    }
                    onStepAlbumConfirmed(nextAlbum, nextIdx)
                },
                onToggleFavorite = onToggleFavoriteTrack,
                onUnlockExplore = {
                    pendingOpenSearchAfterUnlock = false
                    showParkedConfirmDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            // Shared metadata-free MiniPlayer (automatically scaled for NATIVE_CAR via LocalAdaptiveLayoutSpec)
            miniPlayer()
        }
    }

    if (showParkedConfirmDialog) {
        AlertDialog(
            onDismissRequest = {
                showParkedConfirmDialog = false
                pendingOpenSearchAfterUnlock = false
            },
            containerColor = AureonColors.ContainerSurface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.LocalParking,
                    contentDescription = null,
                    tint = extended.dynamicAccentSoft,
                    modifier = Modifier.size(32.dp),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.car_mode_unlock_parked_title),
                    color = AureonColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.car_mode_unlock_parked_body),
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isParkedUnlocked = true
                        showParkedConfirmDialog = false
                        if (pendingOpenSearchAfterUnlock) {
                            onOpenSearch()
                        } else {
                            onSelectCategory(LibraryCategory.ALBUMS)
                        }
                        pendingOpenSearchAfterUnlock = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.dynamicAccent,
                        contentColor = extended.onDynamicAccent,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("car_confirm_parked_button"),
                ) {
                    Text(stringResource(R.string.car_mode_confirm_parked))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showParkedConfirmDialog = false
                        pendingOpenSearchAfterUnlock = false
                    },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(stringResource(R.string.cancel), color = AureonColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun CarDrivingHeaderBar(
    isCompactHeight: Boolean,
    onRequestSearch: () -> Unit,
    onRequestParkedUnlock: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val pillHeight = if (isCompactHeight) 48.dp else 52.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Fixed top-left minimalist Search button + driving mode status
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onRequestSearch,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("top_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_open_search),
                    tint = AureonColors.TextPrimary,
                    modifier = Modifier.size(if (isCompactHeight) 24.dp else 26.dp),
                )
            }
            Column {
                Text(
                    text = "AUREON Hi-Fi",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                if (!isCompactHeight) {
                    Text(
                        text = stringResource(R.string.car_mode_driving_hint),
                        color = AureonColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Oversized tactile car action pills
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CarActionPill(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = "Cola",
                height = pillHeight,
                highlighted = false,
                onClick = onOpenQueue,
                testTag = "car_quick_queue_button",
            )
            CarActionPill(
                icon = Icons.Rounded.LocalParking,
                label = "Explorar",
                height = pillHeight,
                highlighted = true,
                onClick = onRequestParkedUnlock,
                testTag = "car_safety_mode_toggle",
            )
        }
    }
}

@Composable
private fun CarActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    height: androidx.compose.ui.unit.Dp,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val extended = LocalAureonColors.current
    val bg = if (highlighted) extended.dynamicAccent else AureonColors.ContainerSurface
    val fg = if (highlighted) extended.onDynamicAccent else AureonColors.TextPrimary

    Row(
        modifier = Modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, if (highlighted) Color.Transparent else extended.borderSubtle, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

@Composable
private fun CarDrivingHeroPanel(
    album: Album?,
    playbackState: PlaybackState,
    canStepPrevious: Boolean,
    canStepNext: Boolean,
    isUltraLowHeight: Boolean,
    onPreviousAlbum: () -> Unit,
    onNextAlbum: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUnlockExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val palette = album?.palette ?: AlbumColorPalette.Default
    val dominant = Color(palette.dominantArgb)
    val dark = Color(palette.darkArgb)
    val primaryText = Color(palette.onCardTextArgb)
    val secondaryText = Color(palette.onCardSecondaryTextArgb)

    val currentTrack = playbackState.currentTrack
    val titleText = currentTrack?.title ?: album?.title ?: stringResource(R.string.no_track_playing)
    val subtitleText = when {
        currentTrack != null -> "${currentTrack.artist} • ${currentTrack.albumTitle}"
        album != null -> if (album.year > 0) "${album.artist} • ${album.year}" else album.artist
        else -> stringResource(R.string.select_album_hint)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(dominant.copy(alpha = 0.88f), dark.copy(alpha = 0.94f))
                )
            )
            .border(1.dp, extended.borderSubtle, RoundedCornerShape(24.dp))
            .padding(if (isUltraLowHeight) 14.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isUltraLowHeight) 16.dp else 24.dp),
    ) {
        // Strictly 1:1 square high-contrast artwork
        ArtworkImage(
            artworkUri = currentTrack?.artworkUri ?: album?.artworkUri,
            title = album?.title ?: titleText,
            palette = palette,
            contentDescription = stringResource(R.string.cd_album_art),
            cornerRadius = 16.dp,
            seed = album?.demoSeed?.takeIf { it != 0 } ?: (album?.id?.hashCode() ?: 17),
            isThumbnail = false,
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f),
        )

        // Right high-legibility info + large steering-friendly album steppers
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(if (isUltraLowHeight) 2.dp else 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (playbackState.isPlaying) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Reproduciendo",
                            tint = primaryText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = if (album != null) {
                            Formatters.formatTrackCount(album.trackCount)
                        } else {
                            "AUREON Hi-Fi"
                        },
                        color = secondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }

                AnimatedContent(
                    targetState = titleText,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "car_hero_title",
                ) { text ->
                    Text(
                        text = text,
                        color = primaryText,
                        style = (if (isUltraLowHeight) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp)
                        }).copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = subtitleText,
                    color = secondaryText,
                    style = if (isUltraLowHeight) {
                        MaterialTheme.typography.titleSmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Large single-tap album steppers + favorite toggle (>= 52dp height for automotive touch)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CarBigControlButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    label = stringResource(R.string.car_mode_prev_album),
                    enabled = canStepPrevious,
                    onClick = onPreviousAlbum,
                    isCompactHeight = isUltraLowHeight,
                    modifier = Modifier.weight(1f),
                    testTag = "car_prev_album_button",
                )

                CarBigControlButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    label = stringResource(R.string.car_mode_next_album),
                    enabled = canStepNext,
                    onClick = onNextAlbum,
                    isCompactHeight = isUltraLowHeight,
                    modifier = Modifier.weight(1f),
                    testTag = "car_next_album_button",
                )

                if (currentTrack != null) {
                    val isFav = currentTrack.isFavorite
                    Box(
                        modifier = Modifier
                            .size(if (isUltraLowHeight) 52.dp else 60.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(role = Role.Button, onClick = onToggleFavorite)
                            .testTag("car_favorite_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (isFav) extended.favorite else primaryText,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(if (isUltraLowHeight) 52.dp else 60.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(role = Role.Button, onClick = onUnlockExplore)
                            .testTag("car_explore_albums_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = "Explorar álbumes",
                            tint = primaryText,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarBigControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    isCompactHeight: Boolean,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    val alpha = if (enabled) 1f else 0.36f
    Row(
        modifier = modifier
            .height(if (isCompactHeight) 50.dp else 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.16f else 0.06f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier.size(26.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = alpha),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
