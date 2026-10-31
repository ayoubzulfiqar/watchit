package com.ayoubzulfiqar.watchit

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "WatchIT",
        icon = rememberVectorPainter(CyberIcons.Logo)
    ) {
        App()
    }
}
