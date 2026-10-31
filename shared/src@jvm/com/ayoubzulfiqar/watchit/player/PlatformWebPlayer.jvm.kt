package com.ayoubzulfiqar.watchit.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    onMediaDetected: (com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo) -> Unit
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Desktop WebPlayer: ${site.name} ($initialUrl)")
    }
}
