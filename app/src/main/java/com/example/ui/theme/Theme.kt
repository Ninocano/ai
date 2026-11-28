package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CapkidiDarkColorScheme = darkColorScheme(
    primary = CapkidiCyan,
    onPrimary = Color(0xFF04131D),
    primaryContainer = Color(0xFF102A3B),
    onPrimaryContainer = CapkidiCyan,
    secondary = CapkidiIndigo,
    onSecondary = Color(0xFF0D0F24),
    secondaryContainer = Color(0xFF1A1F3C),
    onSecondaryContainer = CapkidiIndigo,
    tertiary = CapkidiViolet,
    background = CapkidiBackground,
    onBackground = CapkidiTextPrimary,
    surface = CapkidiSurface,
    onSurface = CapkidiTextPrimary,
    surfaceVariant = CapkidiSurfaceElevated,
    onSurfaceVariant = CapkidiTextSecondary,
    outline = CapkidiSurfaceBorder,
    error = CapkidiCoralError,
    onError = Color(0xFF28060C)
)

@Composable
fun CapkidiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CapkidiDarkColorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    CapkidiTheme(content = content)
}
