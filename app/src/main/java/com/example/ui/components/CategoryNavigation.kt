package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.adaptive.LocalAdaptiveLayoutSpec
import com.example.adaptive.WindowWidthClass
import com.example.model.LibraryCategory
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.model.TopNavigationPreferences
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Unified, minimalist, adaptive, and customizable top navigation bar for AUREON Hi-Fi:
 * - Fixed top-left Search button (minimalist magnifying glass icon, >= 48dp touch target, zero containers/text).
 * - Horizontally scrollable (on narrow screens) / generously spaced (on wide screens) visible category pills
 *   strictly showing text-only labels (ZERO icons next to category texts, ZERO numeric counters or badges).
 * - Auto-scrolls the active category into view without interfering with carousel horizontal gestures.
 * - Keeps the existing sort selector on screens where library sorting applies (Albums).
 */
@Composable
fun CategoryNavigation(
    activeCategory: LibraryCategory,
    isSearchOpen: Boolean,
    topNavigationPreferences: TopNavigationPreferences,
    sortCriteria: SortCriteria,
    sortDirection: SortDirection,
    onToggleSearch: () -> Unit,
    onSelectCategory: (LibraryCategory) -> Unit,
    onSelectSortCriteria: (SortCriteria) -> Unit,
    onSetSortDirection: (SortDirection) -> Unit,
    onToggleSortDirection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    val spec = LocalAdaptiveLayoutSpec.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val visibleCategories = remember(topNavigationPreferences) {
        topNavigationPreferences.visibleCategories()
    }
    val listState = rememberLazyListState()

    // Ensure the active category always scrolls smoothly into view when changed
    LaunchedEffect(activeCategory, isSearchOpen, visibleCategories) {
        if (!isSearchOpen) {
            val activeIdx = visibleCategories.indexOf(activeCategory)
            if (activeIdx >= 0) {
                val visibleItems = listState.layoutInfo.visibleItemsInfo
                val isFullyVisible = visibleItems.any { item ->
                    item.index == activeIdx &&
                        item.offset >= listState.layoutInfo.viewportStartOffset &&
                        (item.offset + item.size) <= listState.layoutInfo.viewportEndOffset
                }
                if (!isFullyVisible) {
                    if (spec.isSystemReduceMotion) {
                        listState.scrollToItem(activeIdx)
                    } else {
                        listState.animateScrollToItem(activeIdx)
                    }
                }
            }
        }
    }

    val isNarrowPhone = spec.widthClass == WindowWidthClass.COMPACT
    val isWideDisplay = spec.widthClass >= WindowWidthClass.EXPANDED
    val isCompactHeight = spec.isCompactHeight
    val showSortSelector = !isSearchOpen && activeCategory == LibraryCategory.ALBUMS

    val pillHorizontalPad = when {
        isNarrowPhone -> 14.dp
        isWideDisplay -> 18.dp
        else -> 16.dp
    }
    val pillVerticalPad = when {
        isCompactHeight -> 6.dp
        isNarrowPhone -> 8.dp
        else -> 9.dp
    }
    val tabTextStyle = if (isCompactHeight) {
        MaterialTheme.typography.titleSmall
    } else {
        MaterialTheme.typography.titleMedium
    }

    val searchIconTint by animateColorAsState(
        targetValue = if (isSearchOpen) extended.dynamicAccentSoft else AureonColors.TextPrimary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "top_search_icon_tint",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isNarrowPhone) 0.dp else 4.dp,
                vertical = if (isCompactHeight) 2.dp else 4.dp,
            )
            .testTag("top_navigation_bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Fixed top-left minimalist Search button (>= 48dp touch target, zero background container, zero text)
        IconButton(
            onClick = onToggleSearch,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("top_search_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(
                    if (isSearchOpen) R.string.cd_close_search else R.string.cd_open_search
                ),
                tint = searchIconTint,
                modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp),
            )
        }

        Spacer(modifier = Modifier.width(if (isNarrowPhone) 2.dp else 6.dp))

        // Unified horizontal category bar — text-only labels, ZERO icons, ZERO counters, gesture-isolated LazyRow
        LazyRow(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .testTag("top_navigation_categories_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isWideDisplay) 10.dp else 6.dp),
        ) {
            items(
                items = visibleCategories,
                key = { it.stableId },
            ) { category ->
                val selected = !isSearchOpen && category == activeCategory
                val pillBg by animateColorAsState(
                    targetValue = if (selected) extended.dynamicAccent else Color.Transparent,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "top_nav_pill_bg_${category.stableId}",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) {
                        extended.onDynamicAccent
                    } else {
                        AureonColors.TextSecondary.copy(alpha = 0.92f)
                    },
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "top_nav_label_${category.stableId}",
                )

                Box(
                    modifier = Modifier
                        .animateItem()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(if (isNarrowPhone) 14.dp else 16.dp))
                        .background(pillBg)
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectCategory(category) },
                        )
                        .padding(horizontal = pillHorizontalPad, vertical = pillVerticalPad)
                        .testTag("category_tab_${category.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = category.label,
                        color = labelColor,
                        style = tabTextStyle.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (showSortSelector) {
            Spacer(modifier = Modifier.width(if (isNarrowPhone) 4.dp else 10.dp))

            // Right sort selector & direction toggle (shown on Albums where library ordering applies)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isNarrowPhone) 0.dp else 4.dp),
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                role = Role.DropdownList,
                                onClick = { sortMenuExpanded = true },
                            )
                            .padding(
                                horizontal = if (isNarrowPhone) 8.dp else 12.dp,
                                vertical = if (isCompactHeight) 6.dp else 8.dp,
                            )
                            .testTag("sort_dropdown_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isNarrowPhone) sortCriteria.label else "Ordenar: ${sortCriteria.label}",
                            color = AureonColors.TextPrimary.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Abrir menú de ordenamiento",
                            tint = AureonColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = AureonColors.ContainerSurface,
                    ) {
                        SortMenuOption(
                            label = "Nombre del álbum",
                            selected = sortCriteria == SortCriteria.ALBUM_NAME,
                            onClick = {
                                onSelectSortCriteria(SortCriteria.ALBUM_NAME)
                                sortMenuExpanded = false
                            },
                        )
                        SortMenuOption(
                            label = "Nombre del artista",
                            selected = sortCriteria == SortCriteria.ARTIST_NAME,
                            onClick = {
                                onSelectSortCriteria(SortCriteria.ARTIST_NAME)
                                sortMenuExpanded = false
                            },
                        )
                        SortMenuOption(
                            label = "Año de lanzamiento",
                            selected = sortCriteria == SortCriteria.YEAR,
                            onClick = {
                                onSelectSortCriteria(SortCriteria.YEAR)
                                sortMenuExpanded = false
                            },
                        )
                        SortMenuOption(
                            label = "Fecha de incorporación",
                            selected = sortCriteria == SortCriteria.DATE_ADDED,
                            onClick = {
                                onSelectSortCriteria(SortCriteria.DATE_ADDED)
                                sortMenuExpanded = false
                            },
                        )
                        HorizontalDivider(color = AureonColors.SubtleBorder)
                        SortMenuOption(
                            label = "Orden ascendente",
                            selected = sortDirection == SortDirection.ASCENDING,
                            onClick = {
                                onSetSortDirection(SortDirection.ASCENDING)
                                sortMenuExpanded = false
                            },
                        )
                        SortMenuOption(
                            label = "Orden descendente",
                            selected = sortDirection == SortDirection.DESCENDING,
                            onClick = {
                                onSetSortDirection(SortDirection.DESCENDING)
                                sortMenuExpanded = false
                            },
                        )
                    }
                }

                if (!isNarrowPhone) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(AureonColors.SubtleBorder)
                    )

                    IconButton(
                        onClick = onToggleSortDirection,
                        modifier = Modifier.testTag("sort_direction_toggle"),
                    ) {
                        Icon(
                            imageVector = if (sortDirection == SortDirection.ASCENDING) {
                                Icons.Rounded.FilterList
                            } else {
                                Icons.Rounded.ArrowDownward
                            },
                            contentDescription = if (sortDirection == SortDirection.ASCENDING) {
                                "Orden ascendente, pulsar para cambiar a descendente"
                            } else {
                                "Orden descendente, pulsar para cambiar a ascendente"
                            },
                            tint = AureonColors.TextPrimary.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenuOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                color = if (selected) AureonColors.TextPrimary else AureonColors.TextSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = LocalAureonColors.current.dynamicAccentSoft,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else null,
        onClick = onClick,
    )
}
