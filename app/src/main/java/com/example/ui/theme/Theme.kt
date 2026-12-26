package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AshDarkColorScheme = darkColorScheme(
    primary = EmberOrange,
    onPrimary = ObsidianVoid,
    primaryContainer = Color(0xFF4A2110),
    onPrimaryContainer = EmberGlow,
    secondary = BioTeal,
    onSecondary = ObsidianVoid,
    secondaryContainer = Color(0xFF0B3532),
    onSecondaryContainer = BioTeal,
    tertiary = AmberGold,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = BoneWhite,
    surface = ObsidianSurface,
    onSurface = BoneWhite,
    surfaceVariant = SlateContainer,
    onSurfaceVariant = AshMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateContainer,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = Color(0xFF2F3E4E),
    outline = SlateBorder,
    outlineVariant = Color(0xFF24303C),
    error = BloodCrimson,
    onError = BoneWhite
)

private val AshShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AshSurvivalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AshDarkColorScheme,
        typography = Typography,
        shapes = AshShapes,
        content = content
    )
}
