package com.ayoubzulfiqar.watchit.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

interface WebPlayerController {
    fun goBack()
    fun goForward()
    fun reload()
    fun loadUrl(url: String)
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
    controllerRef: (WebPlayerController) -> Unit = {}
)
