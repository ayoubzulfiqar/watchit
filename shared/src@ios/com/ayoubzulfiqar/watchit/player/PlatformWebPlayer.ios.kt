package com.ayoubzulfiqar.watchit.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

@Composable
actual fun PlatformWebPlayer(
    site: SiteConfig,
    initialUrl: String,
    modifier: Modifier,
    isDesktopMode: Boolean,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onBlockedCountChanged: (Int) -> Unit,
    canGoBackState: (Boolean) -> Unit,
    canGoForwardState: (Boolean) -> Unit,
    controllerRef: (WebPlayerController) -> Unit,
    onMediaDetected: (MediaStreamInfo) -> Unit,
    onPlaybackProgress: (Float) -> Unit,
    onShieldEvent: (ShieldEvent) -> Unit,
    onPageError: (PageLoadError?) -> Unit
) {
    LaunchedEffect(initialUrl) {
        onUrlChanged(initialUrl)
        onTitleChanged(site.name)
        PlatformMediaHandler.openInBrowser(initialUrl)
    }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("${site.name}\nCatalog preview only on iOS. Opening in Safari.")
    }
}
