package com.ayoubzulfiqar.watchit.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

interface WebPlayerController {
    fun canGoBack(): Boolean = false
    fun goBack(): Boolean = false
    fun canGoForward(): Boolean = false
    fun goForward(): Boolean = false
    fun reload()
    fun loadUrl(url: String)
    fun isFullscreen(): Boolean = false
    fun exitFullscreen(): Boolean = false
    fun toggleImmersiveMode(): Boolean = false
    fun isImmersiveMode(): Boolean = false
}

@Composable
expect fun PlatformWebPlayer(
    site: SiteConfig,
    initialUrl: String,
    modifier: Modifier = Modifier,
    isDesktopMode: Boolean = false,
    onTitleChanged: (String) -> Unit = {},
    onUrlChanged: (String) -> Unit = {},
    onProgressChanged: (Int) -> Unit = {},
    onBlockedCountChanged: (Int) -> Unit = {},
    canGoBackState: (Boolean) -> Unit = {},
    canGoForwardState: (Boolean) -> Unit = {},
    controllerRef: (WebPlayerController) -> Unit = {},
    onMediaDetected: (com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo) -> Unit = {}
)
