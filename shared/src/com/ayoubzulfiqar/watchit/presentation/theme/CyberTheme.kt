package com.ayoubzulfiqar.watchit.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.settings.ThemeMode

@Immutable
data class WatchItColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceHigh: Color,
    val border: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val primary: Color,
    /** Text / icon color that is legible on top of [primary]. */
    val onPrimary: Color,
    val secondary: Color,
    /** Text / icon color that is legible on top of [secondary]. */
    val onSecondary: Color,
    val accentPink: Color,
    val accentGreen: Color,
    /** Text / icon color that is legible on top of [accentGreen]. */
    val onAccentGreen: Color,
    val accentAmber: Color,
    val gradientPrimary: Brush,
    val isDark: Boolean
)

val DarkWatchItColors = WatchItColors(
    background = Color(0xFF08080C),
    surface = Color(0xFF12121A),
    surfaceVariant = Color(0xFF181822),
    surfaceHigh = Color(0xFF20202E),
    border = Color(0xFF262638),
    borderSubtle = Color(0xFF1E1E2C),
    textPrimary = Color(0xFFF0F2F8),
    textSecondary = Color(0xFF9094A6),
    textMuted = Color(0xFF8A8FA3),
    primary = Color(0xFF00E5FF),     // Cyber Cyan
    onPrimary = Color(0xFF05050A),
    secondary = Color(0xFFA855F7),   // Neon Purple
    onSecondary = Color.White,
    accentPink = Color(0xFFFF2E63),
    accentGreen = Color(0xFF00E676),
    onAccentGreen = Color(0xFF05050A),
    accentAmber = Color(0xFFFFB300),
    gradientPrimary = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFFA855F7))),
    isDark = true
)

val AmoledWatchItColors = DarkWatchItColors.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF08080C),
    surfaceVariant = Color(0xFF0F0F14),
    surfaceHigh = Color(0xFF16161F),
    border = Color(0xFF1C1C26),
    borderSubtle = Color(0xFF12121A)
)

val LightWatchItColors = WatchItColors(
    background = Color(0xFFF8FAFC),     // Crisp Slate 50
    surface = Color(0xFFFFFFFF),        // Pure Snow White
    surfaceVariant = Color(0xFFF1F5F9), // Slate 100
    surfaceHigh = Color(0xFFE2E8F0),    // Slate 200
    border = Color(0xFFE2E8F0),         // Clean subtle border
    borderSubtle = Color(0xFFCBD5E1),
    textPrimary = Color(0xFF0F172A),    // Slate 900
    textSecondary = Color(0xFF475569),  // Slate 600
    textMuted = Color(0xFF64748B),      // Slate 500
    primary = Color(0xFF0284C7),        // Ocean Cobalt 600
    onPrimary = Color.White,
    secondary = Color(0xFF7C3AED),      // Royal Violet 600
    onSecondary = Color.White,
    accentPink = Color(0xFFE11D48),
    accentGreen = Color(0xFF16A34A),
    onAccentGreen = Color.White,
    accentAmber = Color(0xFFD97706),
    gradientPrimary = Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF7C3AED))),
    isDark = false
)

val LocalWatchItColors = staticCompositionLocalOf { LightWatchItColors }

// Global reactive theme controller (mirrors AppSettings.themeMode so the theme applies instantly)
object ThemeManager {
    var themeMode by mutableStateOf(ThemeMode.LIGHT)
    val isDarkTheme: Boolean get() = themeMode != ThemeMode.LIGHT

    fun toggle() {
        AppSettings.setTheme(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
    }
}

object WatchItTheme {
    val colors: WatchItColors
        @Composable
        get() = LocalWatchItColors.current
}

private val DarkM3ColorScheme = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF20202E),
    onPrimaryContainer = Color(0xFF00E5FF),
    secondary = Color(0xFFA855F7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF181822),
    onSecondaryContainer = Color(0xFFA855F7),
    tertiary = Color(0xFFFF2E63),
    background = Color(0xFF08080C),
    onBackground = Color(0xFFF0F2F8),
    surface = Color(0xFF12121A),
    onSurface = Color(0xFFF0F2F8),
    surfaceVariant = Color(0xFF181822),
    onSurfaceVariant = Color(0xFF9094A6),
    outline = Color(0xFF262638),
    error = Color(0xFFFF2E63)
)

private val LightM3ColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E8F0),
    onPrimaryContainer = Color(0xFF0284C7),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF7C3AED),
    tertiary = Color(0xFFE11D48),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48)
)

@Composable
fun WatchItTheme(
    darkTheme: Boolean = ThemeManager.isDarkTheme,
    content: @Composable () -> Unit
) {
    val colors = when (ThemeManager.themeMode) {
        ThemeMode.LIGHT -> LightWatchItColors
        ThemeMode.DARK -> DarkWatchItColors
        ThemeMode.AMOLED -> AmoledWatchItColors
    }
    val m3ColorScheme = if (darkTheme) DarkM3ColorScheme else LightM3ColorScheme

    CompositionLocalProvider(LocalWatchItColors provides colors) {
        MaterialTheme(
            colorScheme = m3ColorScheme,
            content = content
        )
    }
}
