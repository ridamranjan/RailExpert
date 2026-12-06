package com.re.railexpert.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF195C47),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EEE2),
    onPrimaryContainer = Color(0xFF154634),
    secondaryContainer = Color(0xFFD9EEE2),
    onSecondaryContainer = Color(0xFF154634),
    background = Color(0xFFF3F4ED),
    onBackground = Color(0xFF152A22),
    surface = Color(0xFFFFFEFA),
    onSurface = Color(0xFF152A22),
    surfaceVariant = Color(0xFFE6EBE3),
    onSurfaceVariant = Color(0xFF42574B),
    outline = Color(0xFF718376),
    outlineVariant = Color(0xFFD9E1D7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DD6B9),
    onPrimary = Color(0xFF103D2D),
    primaryContainer = Color(0xFF294F40),
    onPrimaryContainer = Color(0xFFD6F3E1),
    secondaryContainer = Color(0xFF294F40),
    onSecondaryContainer = Color(0xFFD6F3E1),
    background = Color(0xFF121C17),
    onBackground = Color(0xFFE5EEE7),
    surface = Color(0xFF1C2A23),
    onSurface = Color(0xFFE5EEE7),
    surfaceVariant = Color(0xFF24362D),
    onSurfaceVariant = Color(0xFFB7C9BC),
    outline = Color(0xFF899E90),
    outlineVariant = Color(0xFF405448)
)

@Composable
fun RailExpertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, typography = Typography, content = content)
}
