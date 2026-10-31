package com.ayoubzulfiqar.watchit.player

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.shield.DomainMatcher
import java.io.ByteArrayInputStream

class ShieldWebViewClient(
    private val site: SiteConfig,
    private val onUrlChanged: (String) -> Unit = {},
    private val onTitleChanged: (String) -> Unit = {},
    private val onBlockedIncrement: () -> Unit = {},
    private val onNavStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit = { _, _ -> }
) : WebViewClient() {

    private val adPatterns = listOf(
        "doubleclick.net",
        "adservice.google.com",
        "googleads.g.doubleclick.net",
        "popads.net",
        "adsterra.com",
        "exoclick.com",
        "tsyndicate.com",
        "onclickpredictiv.com",
        "propellerads.com",
        "hilltopads.com",
        "monetag.com"
    )

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme ?: ""

        // Handle intent, tel, mailto schemes safely
        if (scheme != "http" && scheme != "https") {
            onBlockedIncrement()
            return true
        }

        val host = uri.host ?: ""
        if (!site.isAdBlockEnabled || DomainMatcher.isHostAllowed(host, site)) {
            return false // Allow navigation within site or whitelisted CDNs
        }

        // Drop unapproved external redirects / popup ads
        onBlockedIncrement()
        return true
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        if (!site.isAdBlockEnabled) return super.shouldInterceptRequest(view, request)

        val uri = request?.url ?: return super.shouldInterceptRequest(view, request)
        val host = uri.host?.lowercase() ?: ""

        // Drop known ad tracker domains synchronously before bytes load
        for (pattern in adPatterns) {
            if (host.contains(pattern)) {
                onBlockedIncrement()
                return WebResourceResponse(
                    "text/plain",
                    "UTF-8",
                    ByteArrayInputStream(ByteArray(0))
                )
            }
        }

        return super.shouldInterceptRequest(view, request)
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        view?.let {
            onNavStateChanged(it.canGoBack(), it.canGoForward())
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (url != null) {
            onUrlChanged(url)
        }
        view?.let {
            onNavStateChanged(it.canGoBack(), it.canGoForward())
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (url != null) {
            onUrlChanged(url)
        }
        view?.let { webView ->
            onNavStateChanged(webView.canGoBack(), webView.canGoForward())

            val title = webView.title ?: ""
            if (title.isNotBlank()) {
                onTitleChanged(title)
            }

            // Inject clutter-busting CSS
            val css = site.fullClutterCss
            if (css.isNotBlank()) {
                val encodedCss = css.replace("\n", " ").replace("'", "\\'")
                val js = """
                    (function() {
                        var style = document.getElementById('watchit-cleaner-css');
                        if (!style) {
                            style = document.createElement('style');
                            style.id = 'watchit-cleaner-css';
                            style.type = 'text/css';
                            style.innerHTML = '$encodedCss';
                            document.head.appendChild(style);
                        }
                    })();
                """.trimIndent()
                webView.evaluateJavascript(js, null)
            }

            // Hook SPA navigation (history.pushState / replaceState) to catch in-page episode switches
            val spaHookJs = """
                (function() {
                    if (window._watchitSpaHooked) return;
                    window._watchitSpaHooked = true;
                    
                    var pushState = history.pushState;
                    history.pushState = function() {
                        pushState.apply(history, arguments);
                        window.WatchItBridge && window.WatchItBridge.onUrlChange(location.href, document.title);
                    };

                    var replaceState = history.replaceState;
                    history.replaceState = function() {
                        replaceState.apply(history, arguments);
                        window.WatchItBridge && window.WatchItBridge.onUrlChange(location.href, document.title);
                    };

                    window.addEventListener('popstate', function() {
                        window.WatchItBridge && window.WatchItBridge.onUrlChange(location.href, document.title);
                    });
                })();
            """.trimIndent()
            webView.evaluateJavascript(spaHookJs, null)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: android.webkit.WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            val desc = error?.description?.toString() ?: ""
            if (desc.contains("ERR_CACHE_MISS", ignoreCase = true)) {
                view?.reload()
            }
        }
    }
}
