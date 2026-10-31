package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit
) {
    // No system back button on desktop JVM
}
