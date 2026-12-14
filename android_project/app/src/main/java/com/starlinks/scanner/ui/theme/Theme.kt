package com.starlinks.scanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpatialDarkColorScheme = darkColorScheme(
    primary = StarlinkCyan,
    onPrimary = Color(0xFF04121A),
    primaryContainer = Color(0xFF0E3A4A),
    onPrimaryContainer = StarlinkCyan,
    secondary = StarlinkGreen,
    onSecondary = Color(0xFF041C14),
    tertiary = StarlinkAmber,
    background = SpatialVoidBg,
    onBackground = StarlinkTextPrimary,
    surface = StarlinkCardBg,
    onSurface = StarlinkTextPrimary,
    surfaceVariant = Color(0xFF1B2842),
    onSurfaceVariant = StarlinkTextSecondary,
    outline = Color(0x33FFFFFF),
    error = StarlinkRed
)

@Composable
fun StarlinkScannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SpatialDarkColorScheme,
        content = content
    )
}
