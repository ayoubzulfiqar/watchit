package com.ayoubzulfiqar.watchit.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ayoubzulfiqar.watchit.domain.shield.DomainMatcher

/**
 * Chrome client that owns HTML5 fullscreen, page titles, popup windows and JS dialogs.
 *
 * @param popupPolicy decides whether a `window.open` target may replace the current page.
 * @param suppressJsDialogs when true, alert/confirm/prompt spam is auto-dismissed.
 */
class FullscreenWebChromeClient(
    private val activity: Activity?,
    private val onProgressChangedCallback: (Int) -> Unit = {},
    private val onFullscreenChanged: (Boolean) -> Unit = {},
    private val onTitleReceived: (String) -> Unit = {},
    private val popupPolicy: (url: String, isUserGesture: Boolean) -> Boolean = { _, _ -> true },
    private val onPopupBlocked: () -> Unit = {},
    private val suppressJsDialogs: () -> Boolean = { false }
) : WebChromeClient() {

    private var customView: View? = null
    private var customViewCallback: CustomViewCallback? = null
    private var originalOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChangedCallback(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank()) onTitleReceived(title)
    }

    /**
     * Popups never get their own window. A throw-away WebView captures the target URL, the shield
     * policy decides, and allowed targets load in the main view (direct files go to the downloader).
     */
    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
        val parentWebView = view ?: return false

        if (!isUserGesture && !popupPolicy("", false)) {
            onPopupBlocked()
            return false
        }

        val tempWebView = WebView(parentWebView.context)
        tempWebView.settings.javaScriptEnabled = false
        tempWebView.webViewClient = object : WebViewClient() {
            private var handled = false

            private fun handle(url: String?) {
                if (handled) return
                handled = true
                if (!url.isNullOrBlank() && url != "about:blank") {
                    val host = try { Uri.parse(url).host ?: "" } catch (_: Exception) { "" }
                    if (popupPolicy(host, isUserGesture)) {
                        if (DomainMatcher.isDownloadableUrl(url)) {
                            PlatformDownloader.downloadUrl(
                                context = parentWebView.context,
                                url = url,
                                userAgent = parentWebView.settings.userAgentString,
                                referer = parentWebView.url
                            )
                        } else {
                            parentWebView.loadUrl(url)
                        }
                    } else {
                        onPopupBlocked()
                    }
                }
                parentWebView.post {
                    try {
                        tempWebView.stopLoading()
                        tempWebView.destroy()
                    } catch (_: Exception) {
                    }
                }
            }

            override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                handle(request?.url?.toString())
                return true
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(v: WebView?, url: String?): Boolean {
                handle(url)
                return true
            }
        }
        transport.webView = tempWebView
        resultMsg.sendToTarget()
        return true
    }

    override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        if (!suppressJsDialogs()) return super.onJsAlert(view, url, message, result)
        result?.confirm()
        return true
    }

    override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        if (!suppressJsDialogs()) return super.onJsConfirm(view, url, message, result)
        result?.cancel()
        return true
    }

    override fun onJsPrompt(view: WebView?, url: String?, message: String?, defaultValue: String?, result: JsPromptResult?): Boolean {
        if (!suppressJsDialogs()) return super.onJsPrompt(view, url, message, defaultValue, result)
        result?.cancel()
        return true
    }

    override fun onJsBeforeUnload(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        if (!suppressJsDialogs()) return super.onJsBeforeUnload(view, url, message, result)
        result?.confirm()
        return true
    }

    /** Grants DRM (EME) identifiers so licensed players work; camera/mic requests are denied. */
    override fun onPermissionRequest(request: PermissionRequest?) {
        request ?: return
        val granted = request.resources.filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
        if (granted.isNotEmpty()) {
            request.grant(granted.toTypedArray())
        } else {
            request.deny()
        }
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (customView != null) {
            callback?.onCustomViewHidden()
            return
        }

        customView = view
        customViewCallback = callback

        activity?.let { act ->
            originalOrientation = act.requestedOrientation
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

            val decorView = act.window.decorView as? ViewGroup
            decorView?.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }

        onFullscreenChanged(true)
    }

    override fun onHideCustomView() {
        if (customView == null) return

        activity?.let { act ->
            val decorView = act.window.decorView as? ViewGroup
            decorView?.removeView(customView)
            act.requestedOrientation = originalOrientation

            val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
            insetsController.show(WindowInsetsCompat.Type.navigationBars())
            insetsController.hide(WindowInsetsCompat.Type.statusBars())
        }

        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null

        onFullscreenChanged(false)
    }

    fun isFullscreen(): Boolean = customView != null
}
