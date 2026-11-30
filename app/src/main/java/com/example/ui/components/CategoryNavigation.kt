package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.LibraryCategory
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors

/**
 * Top horizontal category bar strictly displaying ONLY category names (ZERO numeric counters or badges)
 * plus a functional sort dropdown menu on the right.
 */
@Composable
fun CategoryNavigation(
    activeCategory: LibraryCategory,
    sortCriteria: SortCriteria,
    sortDirection: SortDirection,
    onSelectCategory: (LibraryCategory) -> Unit,
    onSelectSortCriteria: (SortCriteria) -> Unit,
    onSetSortDirection: (SortDirection) -> Unit,
    onToggleSortDirection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Strictly clean category labels — NO numbers or badges allowed
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryCategory.entries.forEach { category ->
                val selected = category == activeCategory
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (selected) extended.dynamicAccent else Color.Transparent
                        )
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectCategory(category) },
                        )
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("category_tab_${category.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = category.label,
                        color = if (selected) extended.onDynamicAccent else AureonColors.TextPrimary.copy(alpha = 0.80f),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right sort selector & direction toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("sort_dropdown_button"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ordenar: ${sortCriteria.label}",
                        color = AureonColors.TextPrimary.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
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
