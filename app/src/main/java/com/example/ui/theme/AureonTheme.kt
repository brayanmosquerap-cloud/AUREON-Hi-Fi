package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

@Immutable
data class AureonExtendedColors(
    val canvasBackground: Color,
    val railSurface: Color,
    val consoleSurface: Color,
    val elevatedContainer: Color,
    val borderSubtle: Color,
    val dynamicAccent: Color,
    val dynamicAccentSoft: Color,
    val onDynamicAccent: Color,
    val inactive: Color,
    val favorite: Color,
)

val LocalAureonColors = staticCompositionLocalOf {
    AureonExtendedColors(
        canvasBackground = AureonColors.AmoledBlack,
        railSurface = AureonColors.PrimaryBackground,
        consoleSurface = AureonColors.SecondarySurface,
        elevatedContainer = AureonColors.ContainerSurface,
        borderSubtle = AureonColors.SubtleBorder,
        dynamicAccent = AureonColors.DefaultAccent,
        dynamicAccentSoft = AureonColors.DefaultAccentBright,
        onDynamicAccent = Color(AccentColorUtils.WHITE_CONTENT_ARGB),
        inactive = AureonColors.InactiveElement,
        favorite = AureonColors.FavoriteActive,
    )
}

private val AureonShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun AureonTheme(
    amoledMode: Boolean = true,
    accentColor: Color = AureonColors.DefaultAccent,
    accentBrightColor: Color = AureonColors.DefaultAccentBright,
    useAccentForFavorites: Boolean = false,
    content: @Composable () -> Unit,
) {
    val background = if (amoledMode) AureonColors.AmoledBlack else AureonColors.PrimaryBackground
    val surface = if (amoledMode) AureonColors.PrimaryBackground else AureonColors.SecondarySurface

    val onAccent = remember(accentColor) {
        Color(AccentColorUtils.bestOnAccentContentArgb(accentColor.toArgb()))
    }
    val readableAccentSoft = remember(accentBrightColor) {
        Color(AccentColorUtils.readableAccentOnDarkArgb(accentBrightColor.toArgb()))
    }
    val favoriteTint = remember(useAccentForFavorites, readableAccentSoft) {
        if (useAccentForFavorites) readableAccentSoft else AureonColors.FavoriteActive
    }

    val colorScheme = remember(background, surface, accentColor, readableAccentSoft, onAccent) {
        darkColorScheme(
            primary = readableAccentSoft,
            onPrimary = onAccent,
            primaryContainer = accentColor,
            onPrimaryContainer = onAccent,
            secondary = accentColor,
            onSecondary = onAccent,
            secondaryContainer = AureonColors.ContainerSurface,
            onSecondaryContainer = AureonColors.TextPrimary,
            background = background,
            onBackground = AureonColors.TextPrimary,
            surface = surface,
            onSurface = AureonColors.TextPrimary,
            surfaceVariant = AureonColors.ContainerSurface,
            onSurfaceVariant = AureonColors.TextSecondary,
            outline = AureonColors.SubtleBorder,
            outlineVariant = Color(0xFF1A1A1F),
            error = AureonColors.ErrorRed,
            onError = Color.White,
        )
    }

    val extended = remember(background, accentColor, readableAccentSoft, onAccent, favoriteTint) {
        AureonExtendedColors(
            canvasBackground = background,
            railSurface = AureonColors.PrimaryBackground,
            consoleSurface = AureonColors.SecondarySurface,
            elevatedContainer = AureonColors.ContainerSurface,
            borderSubtle = AureonColors.SubtleBorder,
            dynamicAccent = accentColor,
            dynamicAccentSoft = readableAccentSoft,
            onDynamicAccent = onAccent,
            inactive = AureonColors.InactiveElement,
            favorite = favoriteTint,
        )
    }

    val typography = remember { buildAureonTypography(DesignTokens.TEXT_SCALE) }

    CompositionLocalProvider(LocalAureonColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AureonShapes,
            content = content,
        )
    }
}
