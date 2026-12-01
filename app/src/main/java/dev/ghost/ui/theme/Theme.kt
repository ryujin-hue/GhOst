package dev.ghost.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = GhostPurple,
    onPrimary = Color.White,
    primaryContainer = GhostPurpleDark,
    onPrimaryContainer = Color.White,
    secondary = GhostTeal,
    onSecondary = Color.Black,
    background = GhostBackground,
    onBackground = GhostOnSurface,
    surface = GhostSurface,
    onSurface = GhostOnSurface,
    surfaceVariant = GhostSurfaceVariant,
    onSurfaceVariant = Color(0xFFB9B9C9),
    error = GhostError
)

private val LightColors = lightColorScheme(
    primary = GhostPurpleDark,
    onPrimary = Color.White,
    secondary = Color(0xFF00897B),
    background = Color(0xFFF7F6FC),
    onBackground = Color(0xFF14141C),
    surface = Color.White,
    onSurface = Color(0xFF14141C),
    error = GhostError
)

@Composable
fun GhostTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content
    )
}
