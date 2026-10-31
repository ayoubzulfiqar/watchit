package com.ayoubzulfiqar.watchit.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val CyberBackground = Color(0xFF08080C)
val CyberSurface = Color(0xFF12121A)
val CyberSurfaceVariant = Color(0xFF181822)
val CyberSurfaceHigh = Color(0xFF20202E)
val CyberBorder = Color(0xFF262638)
val CyberBorderSubtle = Color(0xFF1E1E2C)

val CyberCyan = Color(0xFF00E5FF)
val CyberPurple = Color(0xFFA855F7)
val CyberPink = Color(0xFFFF2E63)
val CyberGreen = Color(0xFF00E676)
val CyberAmber = Color(0xFFFFB300)

val CyberTextPrimary = Color(0xFFF0F2F8)
val CyberTextSecondary = Color(0xFF9094A6)
val CyberTextMuted = Color(0xFF5E6278)

val CyberGradientPrimary = Brush.horizontalGradient(
    listOf(CyberCyan, CyberPurple)
)

val CyberGradientAccent = Brush.horizontalGradient(
    listOf(CyberPurple, CyberPink)
)

private val CyberDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = Color.Black,
    primaryContainer = CyberSurfaceHigh,
    onPrimaryContainer = CyberCyan,
    secondary = CyberPurple,
    onSecondary = Color.White,
    secondaryContainer = CyberSurfaceVariant,
    onSecondaryContainer = CyberPurple,
    tertiary = CyberPink,
    background = CyberBackground,
    onBackground = CyberTextPrimary,
    surface = CyberSurface,
    onSurface = CyberTextPrimary,
    surfaceVariant = CyberSurfaceVariant,
    onSurfaceVariant = CyberTextSecondary,
    outline = CyberBorder,
    error = CyberPink
)

@Composable
fun WatchItTheme(
    darkTheme: Boolean = true, // Default to OLED cyber dark theme
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CyberDarkColorScheme,
        content = content
    )
}
