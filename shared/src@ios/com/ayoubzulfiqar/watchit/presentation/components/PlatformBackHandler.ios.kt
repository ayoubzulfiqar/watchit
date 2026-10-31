package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit
) {
    // Handled by iOS edge swipe gestures
}
