package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightStudioColorScheme = lightColorScheme(
    primary = StudioCobalt,
    onPrimary = Color.White,
    primaryContainer = StudioCobaltContainer,
    onPrimaryContainer = StudioOnCobaltContainer,
    secondary = StudioCyan,
    onSecondary = Color.White,
    secondaryContainer = StudioCyanContainer,
    onSecondaryContainer = StudioOnCyanContainer,
    tertiary = WhatsAppGreen,
    onTertiary = Color.White,
    background = StudioAlabaster,
    onBackground = StudioInk,
    surface = StudioWhite,
    onSurface = StudioInk,
    surfaceVariant = StudioSurfaceMuted,
    onSurfaceVariant = StudioSlate,
    surfaceContainerLowest = StudioWhite,
    surfaceContainerLow = StudioAlabaster,
    surfaceContainer = StudioSurfaceMuted,
    surfaceContainerHigh = Color(0xFFE9EEF5),
    outline = StudioOutlineStrong,
    outlineVariant = StudioOutline,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight
)

private val DarkStudioColorScheme = darkColorScheme(
    primary = DarkStudioPrimary,
    onPrimary = DarkStudioOnPrimary,
    primaryContainer = DarkStudioPrimaryContainer,
    onPrimaryContainer = DarkStudioOnPrimaryContainer,
    secondary = StudioCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = WhatsAppGreen,
    onTertiary = Color.White,
    background = DarkStudioBg,
    onBackground = DarkStudioInk,
    surface = DarkStudioSurface,
    onSurface = DarkStudioInk,
    surfaceVariant = DarkStudioSurfaceHigh,
    onSurfaceVariant = DarkStudioSlate,
    surfaceContainerLowest = DarkStudioBg,
    surfaceContainerLow = DarkStudioSurface,
    surfaceContainer = DarkStudioSurfaceHigh,
    surfaceContainerHigh = Color(0xFF222C42),
    outline = DarkStudioOutline,
    outlineVariant = Color(0xFF1F2A3F),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClearCutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkStudioColorScheme else LightStudioColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
