package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme = darkColorScheme(
    primary = GodotCyan,
    onPrimary = StudioObsidian,
    primaryContainer = GodotCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = GodotAmber,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = GodotAmber,
    tertiary = GodotEmerald,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioSurfaceBorder,
    error = GodotRose,
    onError = TextPrimary
)

@Composable
fun GodotCraftTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        content = content
    )
}
