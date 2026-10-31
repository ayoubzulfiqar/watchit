package com.ayoubzulfiqar.watchit.presentation.theme

import androidx.compose.runtime.Composable

// Delegate to the specialized CyberTheme
@Composable
fun LegacyWatchItTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    WatchItTheme(darkTheme = darkTheme, content = content)
}
