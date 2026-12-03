package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TetriDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianNight,
    primaryContainer = DeepCyan.copy(alpha = 0.25f),
    onPrimaryContainer = ElectricCyan,
    secondary = NeonMagenta,
    onSecondary = ObsidianNight,
    secondaryContainer = DeepMagenta.copy(alpha = 0.25f),
    onSecondaryContainer = NeonMagenta,
    tertiary = AmberGold,
    onTertiary = ObsidianNight,
    tertiaryContainer = AmberGold.copy(alpha = 0.2f),
    onTertiaryContainer = AmberGold,
    background = ObsidianNight,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianHigh,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder.copy(alpha = 0.5f),
    error = CrimsonAlert,
    onError = ObsidianNight
)

val TetriShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TetriStackTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TetriDarkColorScheme,
        typography = Typography,
        shapes = TetriShapes,
        content = content
    )
}
