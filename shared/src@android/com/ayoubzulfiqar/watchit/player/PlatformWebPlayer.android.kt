package com.ayoubzulfiqar.watchit.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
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
    "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

class WatchItJsBridge(
    private val context: Context,
    private val onUrlChanged: (String) -> Unit,
    private val onTitleChanged: (String) -> Unit,
    private val onSpaNavigated: () -> Unit = {},
    private val onMediaDetected: (MediaStreamInfo) -> Unit = {}
) {
    @JavascriptInterface
    fun onUrlChange(url: String, title: String) {
        if (url.isNotBlank()) onUrlChanged(url)
        if (title.isNotBlank()) onTitleChanged(title)
        onSpaNavigated()
    }

    @JavascriptInterface
    fun onBase64Download(base64Data: String, fileName: String, mimeType: String) {
        PlatformDownloader.downloadBase64(context, base64Data, fileName, mimeType)
    }

    @JavascriptInterface
    fun triggerDownload(url: String, fileName: String) {
        triggerDownload(url, fileName, null)
    }

    @JavascriptInterface
    fun triggerDownload(url: String, fileName: String, referer: String? = null) {
        PlatformDownloader.downloadUrl(
            context = context,
            url = url,
            contentDisposition = "attachment; filename=\"$fileName\"",
            referer = referer
        )
    }

    @JavascriptInterface
    fun onMediaDetected(url: String, title: String, mimeType: String, isSegmented: Boolean) {
        android.util.Log.i("WatchItJsBridge", "onMediaDetected: url=$url, title=$title, mime=$mimeType, isSegmented=$isSegmented")
        if (url.isNotBlank()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onMediaDetected(
                    MediaStreamInfo(
                        url = url,
                        title = title.ifBlank { "Media Stream" },
                        mimeType = mimeType.ifBlank { "video/mp4" },
                        isSegmented = isSegmented
                    )
                )
            }
        }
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
    controllerRef: (WebPlayerController) -> Unit,
    onMediaDetected: (MediaStreamInfo) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var chromeClientInstance by remember { mutableStateOf<FullscreenWebChromeClient?>(null) }
    var blockedCount by remember { mutableIntStateOf(0) }
    var isImmersive by remember { mutableStateOf(false) }

    DisposableEffect(activity) {
        onDispose {
            activity?.let { act ->
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.navigationBars())
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
            }
            try {
                webViewInstance?.apply {
                    stopLoading()
                    loadUrl("about:blank")
                    clearHistory()
                    removeAllViews()
                    destroy()
                }
                webViewInstance = null
            } catch (_: Exception) {}
        }
    }

    val controller = remember(webViewInstance, chromeClientInstance, activity, isImmersive) {
        object : WebPlayerController {
            override fun canGoBack(): Boolean {
                return (chromeClientInstance?.isFullscreen() == true) || (webViewInstance?.canGoBack() == true)
            }

            override fun goBack(): Boolean {
                if (chromeClientInstance?.isFullscreen() == true) {
                    chromeClientInstance?.onHideCustomView()
                    return true
                }
                val wv = webViewInstance ?: return false
                if (wv.canGoBack()) {
                    wv.goBack()
                    return true
                }
                return false
            }

            override fun canGoForward(): Boolean {
                return webViewInstance?.canGoForward() == true
            }

            override fun goForward(): Boolean {
                val wv = webViewInstance ?: return false
                if (wv.canGoForward()) {
                    wv.goForward()
                    return true
                }
                return false
            }

            override fun reload() {
                webViewInstance?.reload()
            }

            override fun loadUrl(url: String) {
                webViewInstance?.loadUrl(url)
            }

            override fun isFullscreen(): Boolean {
                return chromeClientInstance?.isFullscreen() == true
            }

            override fun exitFullscreen(): Boolean {
                return if (chromeClientInstance?.isFullscreen() == true) {
                    chromeClientInstance?.onHideCustomView()
                    true
                } else false
            }

            override fun toggleImmersiveMode(): Boolean {
                val act = activity ?: return false
                val next = !isImmersive
                isImmersive = next
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (next) {
                    insetsController.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    insetsController.show(WindowInsetsCompat.Type.navigationBars())
                    insetsController.hide(WindowInsetsCompat.Type.statusBars())
                }
                return next
            }

            override fun isImmersiveMode(): Boolean = isImmersive
        }
    }

    LaunchedEffect(controller) {
        controllerRef(controller)
    }

    // React to Desktop/Mobile UA changes dynamically only when toggled
    var lastDesktopMode by remember { mutableStateOf(isDesktopMode) }
    LaunchedEffect(isDesktopMode) {
        if (lastDesktopMode != isDesktopMode) {
            lastDesktopMode = isDesktopMode
            webViewInstance?.settings?.let { settings ->
                settings.userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                webViewInstance?.reload()
            }
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                webViewInstance = this
                keepScreenOn = true // Wakelock during playback

                // Enable first & third party cookies for authenticated cross-origin video CDNs (TikTok, etc.)
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = true
                    allowContentAccess = true
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                }

                val bridge = WatchItJsBridge(
                    context = ctx,
                    onUrlChanged = onUrlChanged,
                    onTitleChanged = onTitleChanged,
                    onSpaNavigated = {
                        post {
                            canGoBackState(canGoBack())
                            canGoForwardState(canGoForward())
                        }
                    },
                    onMediaDetected = onMediaDetected
                )
                addJavascriptInterface(bridge, "WatchItBridge")

                setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                    if (url.startsWith("blob:") || url.startsWith("data:")) {
                        val guessedName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                        val encodedUrl = url.replace("'", "\\'")
                        val encodedName = guessedName.replace("'", "\\'")
                        evaluateJavascript(
                            """
                            (function() {
                                var u = '$encodedUrl';
                                var name = '$encodedName';
                                if (u.startsWith('data:')) {
                                    var parts = u.split(',');
                                    var b64 = parts[1];
                                    var mime = (parts[0].match(/:(.*?);/) || [])[1] || 'application/octet-stream';
                                    window.WatchItBridge && window.WatchItBridge.onBase64Download(b64, name, mime);
                                } else {
                                    fetch(u).then(function(r) { return r.blob(); }).then(function(blob) {
                                        var reader = new FileReader();
                                        reader.onloadend = function() {
                                            var b64 = reader.result.split(',')[1];
                                            window.WatchItBridge && window.WatchItBridge.onBase64Download(b64, name, blob.type || 'application/octet-stream');
                                        };
                                        reader.readAsDataURL(blob);
                                    }).catch(function(e) {
                                        console.error('Blob fetch failed', e);
                                    });
                                }
                            })();
                            """.trimIndent(),
                            null
                        )
                    } else {
                        PlatformDownloader.downloadUrl(
                            context = ctx,
                            url = url,
                            userAgent = userAgent,
                            contentDisposition = contentDisposition,
                            mimeType = mimetype,
                            referer = this.url
                        )
                    }
                }

                val chromeClient = FullscreenWebChromeClient(
                    activity = activity,
                    onProgressChangedCallback = onProgressChanged
                )
                chromeClientInstance = chromeClient
                webChromeClient = chromeClient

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
                    },
                    onMediaDetected = onMediaDetected
                )

                loadUrl(initialUrl)
            }
        },
        update = { webView ->
            webViewInstance = webView
            if (webView.layoutParams?.height != ViewGroup.LayoutParams.MATCH_PARENT ||
                webView.layoutParams?.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                webView.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        }
    )
}
