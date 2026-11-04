package com.ayoubzulfiqar.watchit.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

/** A single shield action reported by the platform web engine. */
data class ShieldEvent(val kind: Kind, val host: String = "", val count: Int = 1) {
    enum class Kind { NETWORK_BLOCKED, NAVIGATION_BLOCKED, POPUP_BLOCKED, DOWNLOAD_BLOCKED, COSMETIC_REMOVED }
}

/** Main-frame load failure surfaced to the UI (null clears it). */
data class PageLoadError(val url: String, val description: String)

interface WebPlayerController {
    fun canGoBack(): Boolean = false
    fun goBack(): Boolean = false
    fun canGoForward(): Boolean = false
    fun goForward(): Boolean = false
    fun reload()
    fun loadUrl(url: String)

    /** Loads generated HTML (e.g. the CyberPlayer page) using [baseUrl] as origin for referer/cookies. */
    fun loadHtml(html: String, baseUrl: String) {}
    fun isFullscreen(): Boolean = false
    fun exitFullscreen(): Boolean = false
    fun toggleImmersiveMode(): Boolean = false
    fun isImmersiveMode(): Boolean = false

    /** Re-runs the injected media sniffer on demand. */
    fun rescanMedia() {}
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
    onMediaDetected: (MediaStreamInfo) -> Unit = {},
    onPlaybackProgress: (Float) -> Unit = {},
    onShieldEvent: (ShieldEvent) -> Unit = {},
    onPageError: (PageLoadError?) -> Unit = {}
)
