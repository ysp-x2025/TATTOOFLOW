package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioExtendedColors(
    val backgroundSecondary: Color = ObsidianSecondary,
    val surfaceElevated: Color = ObsidianElevated,
    val cardSurface: Color = ObsidianCard,
    val border: Color = ObsidianBorder,
    val goldAccent: Color = ChampagneGold,
    val goldHighlight: Color = GoldHighlight,
    val goldTint: Color = GoldSubtleTint,
    val textPrimary: Color = IvoryPrimary,
    val textSecondary: Color = WarmStoneSecondary,
    val textMuted: Color = MutedAsh,
    val success: Color = StatusSuccess,
    val warning: Color = StatusWarning,
    val error: Color = StatusError,
    val info: Color = StatusInfo
)

val LocalStudioColors = staticCompositionLocalOf { StudioExtendedColors() }

private val TattooFlowDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianPrimary,
    primaryContainer = GoldSubtleTint,
    onPrimaryContainer = GoldHighlight,
    secondary = GoldHighlight,
    onSecondary = ObsidianPrimary,
    secondaryContainer = ObsidianElevated,
    onSecondaryContainer = IvoryPrimary,
    tertiary = StatusInfo,
    onTertiary = ObsidianPrimary,
    background = ObsidianPrimary,
    onBackground = IvoryPrimary,
    surface = ObsidianSecondary,
    onSurface = IvoryPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = WarmStoneSecondary,
    surfaceContainerLowest = ObsidianPrimary,
    surfaceContainerLow = ObsidianSecondary,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = ObsidianElevated,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = StatusError,
    onError = ObsidianPrimary
)

val TattooFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TattooFlowTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalStudioColors provides StudioExtendedColors()) {
        MaterialTheme(
            colorScheme = TattooFlowDarkColorScheme,
            typography = TattooFlowTypography,
            shapes = TattooFlowShapes,
            content = content
        )
    }
}
