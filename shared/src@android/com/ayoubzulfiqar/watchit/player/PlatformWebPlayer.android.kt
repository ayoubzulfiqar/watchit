package com.ayoubzulfiqar.watchit.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Handler
import android.os.Looper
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.shield.ShieldPolicy
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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

/**
 * JavaScript bridge. Every callback is marshalled to the main thread because WebView invokes
 * `@JavascriptInterface` methods on a dedicated JS thread.
 */
class WatchItJsBridge(
    private val context: Context,
    private val site: SiteConfig,
    private val onUrlChanged: (String) -> Unit,
    private val onTitleChanged: (String) -> Unit,
    private val onSpaNavigated: () -> Unit = {},
    private val onMediaDetected: (MediaStreamInfo) -> Unit = {},
    private val onPlaybackProgress: (Float) -> Unit = {},
    private val onShieldEvent: (ShieldEvent) -> Unit = {},
    private val currentPageUrlRef: AtomicReference<String>,
    private val base64DownloadAllowed: AtomicBoolean = AtomicBoolean(false)
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun isConfiguredSitePage(): Boolean {
        val page = currentPageUrlRef.get().takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return false
        val pageDomain = SiteConfig.extractDomain(page)
        val siteDomain = SiteConfig.extractDomain(site.url).ifBlank { SiteConfig.extractDomain(site.domain) }
        return pageDomain.isNotBlank() && pageDomain == siteDomain
    }

    /** Synchronous query used by the injected DOM cleaner (runs on the JS thread; lists are volatile). */
    @JavascriptInterface
    fun isBlockedHost(host: String): Boolean {
        if (host.isBlank() || !AppSettings.isGlobalShieldEnabled || !site.isAdBlockEnabled) return false
        return ShieldPolicy.classify(host, site) == ShieldPolicy.HostClass.BLOCKED
    }

    @JavascriptInterface
    fun onCosmeticRemoved(count: Int) {
        if (count <= 0) return
        mainHandler.post { onShieldEvent(ShieldEvent(ShieldEvent.Kind.COSMETIC_REMOVED, "", count)) }
    }

    @JavascriptInterface
    fun onPopupBlocked(host: String) {
        AppSettings.incrementBlockedCounter()
        mainHandler.post { onShieldEvent(ShieldEvent(ShieldEvent.Kind.POPUP_BLOCKED, host)) }
    }

    @JavascriptInterface
    fun onUrlChange(url: String, title: String) {
        if (url.isNotBlank()) currentPageUrlRef.set(url)
        mainHandler.post {
            if (url.isNotBlank()) onUrlChanged(url)
            if (title.isNotBlank()) onTitleChanged(title)
            onSpaNavigated()
        }
    }

    @JavascriptInterface
    fun onBase64Download(base64Data: String, fileName: String, mimeType: String) {
        if (!base64DownloadAllowed.compareAndSet(true, false) && !isConfiguredSitePage()) return
        PlatformDownloader.downloadBase64(context, base64Data, fileName, mimeType)
    }

    @JavascriptInterface
    fun triggerDownload(url: String, fileName: String) {
        triggerDownload(url, fileName, null)
    }

    @JavascriptInterface
    fun triggerDownload(url: String, fileName: String, referer: String?) {
        if (!isConfiguredSitePage()) return
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        val safeReferer = currentPageUrlRef.get().takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: site.url
        PlatformDownloader.downloadUrl(
            context = context,
            url = url,
            contentDisposition = if (fileName.isNotBlank()) "attachment; filename=\"$fileName\"" else null,
            referer = safeReferer
        )
    }

    @JavascriptInterface
    fun onMediaDetected(url: String, title: String, mimeType: String, isSegmented: Boolean) {
        if (url.isBlank()) return
        mainHandler.post {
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

    @JavascriptInterface
    fun onPlaybackProgress(currentTime: Double, duration: Double) {
        if (duration <= 0.0 || currentTime.isNaN() || duration.isNaN()) return
        val fraction = (currentTime / duration).toFloat().coerceIn(0f, 1f)
        mainHandler.post { onPlaybackProgress(fraction) }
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
    onMediaDetected: (MediaStreamInfo) -> Unit,
    onPlaybackProgress: (Float) -> Unit,
    onShieldEvent: (ShieldEvent) -> Unit,
    onPageError: (PageLoadError?) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var chromeClientInstance by remember { mutableStateOf<FullscreenWebChromeClient?>(null) }
    var blockedCount by remember { mutableIntStateOf(0) }
    var isImmersive by remember { mutableStateOf(false) }
    val base64DownloadAllowed = remember { AtomicBoolean(false) }
    val currentPageUrlRef = remember(initialUrl) { AtomicReference(initialUrl) }
    LaunchedEffect(initialUrl) { currentPageUrlRef.set(initialUrl) }

    // Pause media/timers when the app goes to the background unless background audio is enabled.
    DisposableEffect(lifecycleOwner, webViewInstance) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> if (!AppSettings.isBackgroundAudioEnabled) webViewInstance?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewInstance?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.let { act ->
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.navigationBars())
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
            }
            try {
                chromeClientInstance?.onHideCustomView()
                webViewInstance?.apply {
                    stopLoading()
                    loadUrl("about:blank")
                    clearHistory()
                    removeAllViews()
                    destroy()
                }
                webViewInstance = null
            } catch (_: Exception) {
            }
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

            override fun canGoForward(): Boolean = webViewInstance?.canGoForward() == true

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

            override fun loadHtml(html: String, baseUrl: String) {
                webViewInstance?.loadDataWithBaseURL(baseUrl, html, "text/html", "utf-8", null)
            }

            override fun isFullscreen(): Boolean = chromeClientInstance?.isFullscreen() == true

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

            override fun rescanMedia() {
                webViewInstance?.evaluateJavascript("window._watchitScanMedia && window._watchitScanMedia();", null)
            }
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
                keepScreenOn = true

                setLayerType(
                    if (AppSettings.isHardwareAccelerationEnabled) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE,
                    null
                )

                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = AppSettings.isJavaScriptEnabled
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = !AppSettings.isAggressivePopupBlocking
                    mediaPlaybackRequiresUserGesture = !AppSettings.autoPlayVideos
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    textZoom = 100
                    offscreenPreRaster = true
                    userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                }

                val bridge = WatchItJsBridge(
                    context = ctx,
                    site = site,
                    onUrlChanged = onUrlChanged,
                    onTitleChanged = onTitleChanged,
                    onSpaNavigated = {
                        canGoBackState(canGoBack())
                        canGoForwardState(canGoForward())
                    },
                    onMediaDetected = onMediaDetected,
                    onPlaybackProgress = onPlaybackProgress,
                    onShieldEvent = onShieldEvent,
                    currentPageUrlRef = currentPageUrlRef,
                    base64DownloadAllowed = base64DownloadAllowed
                )
                addJavascriptInterface(bridge, "WatchItBridge")

                setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                    val dlHost = try { Uri.parse(url).host ?: "" } catch (_: Exception) { "" }
                    if (!url.startsWith("blob:") && !url.startsWith("data:") &&
                        AppSettings.isGlobalShieldEnabled && site.isAdBlockEnabled &&
                        ShieldPolicy.classify(dlHost, site) == ShieldPolicy.HostClass.BLOCKED
                    ) {
                        AppSettings.incrementBlockedCounter()
                        blockedCount++
                        onBlockedCountChanged(blockedCount)
                        onShieldEvent(ShieldEvent(ShieldEvent.Kind.DOWNLOAD_BLOCKED, dlHost))
                        return@setDownloadListener
                    }
                    if (url.startsWith("blob:") || url.startsWith("data:")) {
                        base64DownloadAllowed.set(true)
                        val guessedName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                        val encodedUrl = url.replace("\\", "\\\\").replace("'", "\\'")
                        val encodedName = guessedName.replace("\\", "\\\\").replace("'", "\\'")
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
                    onProgressChangedCallback = onProgressChanged,
                    onTitleReceived = onTitleChanged,
                    popupPolicy = { url, isUserGesture ->
                        val host = try { Uri.parse(url).host ?: "" } catch (_: Exception) { "" }
                        ShieldPolicy.allowPopup(
                            host = host,
                            site = site,
                            shieldEnabled = AppSettings.isGlobalShieldEnabled,
                            aggressive = AppSettings.isAggressivePopupBlocking,
                            isUserGesture = isUserGesture
                        )
                    },
                    onPopupBlocked = {
                        AppSettings.incrementBlockedCounter()
                        blockedCount++
                        onBlockedCountChanged(blockedCount)
                        onShieldEvent(ShieldEvent(ShieldEvent.Kind.POPUP_BLOCKED, "popup"))
                    },
                    suppressJsDialogs = { AppSettings.isAggressivePopupBlocking }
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
                    onMediaDetected = onMediaDetected,
                    onShieldEvent = onShieldEvent,
                    onPageError = onPageError
                )

                loadUrl(initialUrl)
            }
        },
        update = { webView ->
            if (webView.layoutParams?.height != ViewGroup.LayoutParams.MATCH_PARENT ||
                webView.layoutParams?.width != ViewGroup.LayoutParams.MATCH_PARENT
            ) {
                webView.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        }
    )
}
