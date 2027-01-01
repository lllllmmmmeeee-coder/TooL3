package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ArchiveStudioDarkScheme = darkColorScheme(
    primary = CyanNeon,
    onPrimary = MidnightViolet,
    primaryContainer = CosmicIndigo,
    onPrimaryContainer = IceCyan,
    secondary = HotPinkNeon,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF450B4E),
    onSecondaryContainer = Color(0xFFFFB8EE),
    tertiary = VioletGlow,
    onTertiary = Color.White,
    background = DeepPurpleBg,
    onBackground = TextPrimary,
    surface = Color(0xFF21053E),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF2F0B54),
    onSurfaceVariant = TextSecondary,
    outline = GlassBorderSubtle,
    error = CoralError,
    onError = Color.White
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArchiveStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArchiveStudioDarkScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
