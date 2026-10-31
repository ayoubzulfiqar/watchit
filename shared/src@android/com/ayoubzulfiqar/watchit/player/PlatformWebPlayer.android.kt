package com.ayoubzulfiqar.watchit.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.6367.113 Mobile Safari/537.36"

class WatchItJsBridge(
    private val onUrlChanged: (String) -> Unit,
    private val onTitleChanged: (String) -> Unit
) {
    @JavascriptInterface
    fun onUrlChange(url: String, title: String) {
        if (url.isNotBlank()) onUrlChanged(url)
        if (title.isNotBlank()) onTitleChanged(title)
    }
}

@SuppressLint("SetJavaScriptEnabled")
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
    controllerRef: (WebPlayerController) -> Unit
) {
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var blockedCount by remember { mutableIntStateOf(0) }

    val controller = remember(webViewInstance) {
        object : WebPlayerController {
            override fun goBack() {
                webViewInstance?.let { if (it.canGoBack()) it.goBack() }
            }

            override fun goForward() {
                webViewInstance?.let { if (it.canGoForward()) it.goForward() }
            }

            override fun reload() {
                webViewInstance?.reload()
            }

            override fun loadUrl(url: String) {
                webViewInstance?.loadUrl(url)
            }
        }
    }

    LaunchedEffect(controller) {
        controllerRef(controller)
    }

    // React to Desktop/Mobile UA changes dynamically
    LaunchedEffect(isDesktopMode, webViewInstance) {
        webViewInstance?.settings?.let { settings ->
            settings.userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
            webViewInstance?.reload()
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                webViewInstance = this
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                keepScreenOn = true // Wakelock during playback

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                }

                val bridge = WatchItJsBridge(
                    onUrlChanged = onUrlChanged,
                    onTitleChanged = onTitleChanged
                )
                addJavascriptInterface(bridge, "WatchItBridge")

                val activity = context.findActivity()
                webChromeClient = FullscreenWebChromeClient(
                    activity = activity,
                    onProgressChangedCallback = onProgressChanged
                )

                webViewClient = ShieldWebViewClient(
                    site = site,
                    onUrlChanged = onUrlChanged,
                    onTitleChanged = onTitleChanged,
                    onBlockedIncrement = {
                        blockedCount++
                        onBlockedCountChanged(blockedCount)
                    },
                    onNavStateChanged = { canBack, canForward ->
                        canGoBackState(canBack)
                        canGoForwardState(canForward)
                    }
                )

                loadUrl(initialUrl)
            }
        },
        update = { webView ->
            webViewInstance = webView
        }
    )
}
