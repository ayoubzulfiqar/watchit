package com.ayoubzulfiqar.watchit.player

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.shield.DomainMatcher
import java.io.ByteArrayInputStream

class ShieldWebViewClient(
    private val site: SiteConfig,
    private val onUrlChanged: (String) -> Unit = {},
    private val onTitleChanged: (String) -> Unit = {},
    private val onBlockedIncrement: () -> Unit = {},
    private val onNavStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit = { _, _ -> },
    private val onMediaDetected: (MediaStreamInfo) -> Unit = {}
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
        val urlString = uri.toString()

        // Handle intent, tel, mailto schemes safely
        if (scheme != "http" && scheme != "https") {
            if (scheme.equals("intent", ignoreCase = true)) {
                try {
                    val intent = android.content.Intent.parseUri(urlString, android.content.Intent.URI_INTENT_SCHEME)
                    val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                    if (!fallbackUrl.isNullOrBlank()) {
                        view?.loadUrl(fallbackUrl)
                        return true
                    }
                } catch (_: Exception) {}
            }
            view?.post { onBlockedIncrement() }
            return true
        }

        // Check if the URL points directly to a downloadable file
        if (DomainMatcher.isDownloadableUrl(urlString)) {
            val ctx = view?.context ?: return false
            PlatformDownloader.downloadUrl(
                context = ctx,
                url = urlString,
                userAgent = view.settings.userAgentString,
                referer = view.url
            )
            return true
        }

        val host = uri.host ?: ""
        if (!AppSettings.isGlobalShieldEnabled || !site.isAdBlockEnabled || DomainMatcher.isHostAllowed(host, site)) {
            return false // Allow navigation within site, whitelisted CDNs, or approved download hosts
        }

        // Drop unapproved external redirects / popup ads
        AppSettings.incrementBlockedCounter()
        view?.post { onBlockedIncrement() }
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        if (url == null) return false
        val uri = Uri.parse(url)
        val scheme = uri.scheme ?: ""

        if (scheme != "http" && scheme != "https") {
            if (scheme.equals("intent", ignoreCase = true)) {
                try {
                    val intent = android.content.Intent.parseUri(url, android.content.Intent.URI_INTENT_SCHEME)
                    val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                    if (!fallbackUrl.isNullOrBlank()) {
                        view?.loadUrl(fallbackUrl)
                        return true
                    }
                } catch (_: Exception) {}
            }
            view?.post { onBlockedIncrement() }
            return true
        }

        if (DomainMatcher.isDownloadableUrl(url)) {
            val ctx = view?.context ?: return false
            PlatformDownloader.downloadUrl(
                context = ctx,
                url = url,
                userAgent = view.settings.userAgentString,
                referer = view?.url
            )
            return true
        }

        val host = uri.host ?: ""
        if (!site.isAdBlockEnabled || DomainMatcher.isHostAllowed(host, site)) {
            return false
        }

        AppSettings.incrementBlockedCounter()
        view?.post { onBlockedIncrement() }
        return true
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val uri = request?.url
        if (uri != null) {
            val host = uri.host?.lowercase() ?: ""
            if (AppSettings.isGlobalShieldEnabled && site.isAdBlockEnabled) {
                for (pattern in adPatterns) {
                    if (host.contains(pattern)) {
                        AppSettings.incrementBlockedCounter()
                        view?.post { onBlockedIncrement() }
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                }
            }

            // Sniff media stream requests (.mp4, .m3u8, .mpd, .webm, .mkv) if enabled in settings
            if (AppSettings.isAutoSniffEnabled) {
                val urlString = uri.toString()
                val cleanUrl = urlString.substringBefore("?").lowercase()
                val isMedia = cleanUrl.endsWith(".mp4") || cleanUrl.endsWith(".m4v") ||
                              cleanUrl.endsWith(".webm") || cleanUrl.endsWith(".mkv") ||
                              cleanUrl.endsWith(".m3u8") || cleanUrl.endsWith(".mpd")
                if (isMedia) {
                    val isHlsOrDash = cleanUrl.endsWith(".m3u8") || cleanUrl.endsWith(".mpd")
                    val mimeType = when {
                        cleanUrl.endsWith(".m3u8") -> "application/x-mpegURL"
                        cleanUrl.endsWith(".mpd") -> "application/dash+xml"
                        cleanUrl.endsWith(".webm") -> "video/webm"
                        cleanUrl.endsWith(".mkv") -> "video/x-matroska"
                        else -> "video/mp4"
                    }
                    view?.post {
                        val pageTitle = try {
                            view.title?.ifBlank { site.name } ?: site.name
                        } catch (_: Throwable) {
                            site.name
                        }
                        onMediaDetected(
                            MediaStreamInfo(
                                url = urlString,
                                title = pageTitle,
                                mimeType = mimeType,
                                isSegmented = isHlsOrDash
                            )
                        )
                    }
                }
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

            val css = site.fullClutterCss
            if (css.isNotBlank()) {
                val encodedCss = css.replace("\\", "\\\\").replace("\n", " ").replace("'", "\\'")
                it.evaluateJavascript(
                    """
                    (function() {
                        var style = document.getElementById('watchit-cleaner-css');
                        if (!style && (document.head || document.documentElement)) {
                            style = document.createElement('style');
                            style.id = 'watchit-cleaner-css';
                            style.type = 'text/css';
                            style.textContent = '$encodedCss';
                            (document.head || document.documentElement).appendChild(style);
                        }
                    })();
                    """.trimIndent(),
                    null
                )
            }
        }
    }

    private var mainFrameRetryCount = 0
    private var lastFailingUrl: String? = null

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        mainFrameRetryCount = 0
        if (url != null) {
            onUrlChanged(url)
        }
        view?.let { webView ->
            onNavStateChanged(webView.canGoBack(), webView.canGoForward())

            val title = webView.title ?: ""
            if (title.isNotBlank()) {
                onTitleChanged(title)
            }

            // Inject clutter-busting CSS and layout resilience styles
            val css = site.fullClutterCss
            val encodedCss = if (css.isNotBlank()) css.replace("\\", "\\\\").replace("\n", " ").replace("'", "\\'") else ""
            if (encodedCss.isNotBlank()) {
                val js = """
                    (function() {
                        var style = document.getElementById('watchit-cleaner-css');
                        if (!style) {
                            style = document.createElement('style');
                            style.id = 'watchit-cleaner-css';
                            style.type = 'text/css';
                            (document.head || document.documentElement).appendChild(style);
                        }
                        style.textContent = '$encodedCss';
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

            // Retarget _blank links and ensure taps on video cards navigate in the player
            val linkHookJs = """
                (function() {
                    if (window._watchitLinkHooked) return;
                    window._watchitLinkHooked = true;

                    var css = '$encodedCss';
                    function ensureStyles() {
                        if (!css) return;
                        var style = document.getElementById('watchit-cleaner-css');
                        if (!style && (document.head || document.documentElement)) {
                            style = document.createElement('style');
                            style.id = 'watchit-cleaner-css';
                            style.type = 'text/css';
                            style.textContent = css;
                            (document.head || document.documentElement).appendChild(style);
                        }
                    }

                    function retarget() {
                        var anchors = document.querySelectorAll('a[target="_blank"]');
                        for (var i = 0; i < anchors.length; i++) {
                            anchors[i].removeAttribute('target');
                        }
                    }
                    retarget();
                    ensureStyles();

                    document.addEventListener('click', function(e) {
                        var a = e.target.closest('a');
                        if (a && a.href) {
                            if (a.target === '_blank') {
                                a.removeAttribute('target');
                            }
                            var href = a.getAttribute('href') || a.href;
                            var isBlobOrData = href.startsWith('blob:') || href.startsWith('data:');
                            var hasDownloadAttr = a.hasAttribute('download');
                            if (hasDownloadAttr && !isBlobOrData) {
                                var dlName = a.getAttribute('download') || '';
                                window.WatchItBridge && window.WatchItBridge.triggerDownload(a.href, dlName, location.href);
                                e.preventDefault();
                                e.stopPropagation();
                                return;
                            }
                            if (isBlobOrData && hasDownloadAttr) {
                                var fileName = a.getAttribute('download') || 'download_' + Date.now();
                                if (href.startsWith('data:')) {
                                    var parts = href.split(',');
                                    var b64 = parts[1];
                                    var mime = (parts[0].match(/:(.*?);/) || [])[1] || 'application/octet-stream';
                                    window.WatchItBridge && window.WatchItBridge.onBase64Download(b64, fileName, mime);
                                } else {
                                    fetch(href).then(function(r) { return r.blob(); }).then(function(blob) {
                                        var reader = new FileReader();
                                        reader.onloadend = function() {
                                            var b64 = reader.result.split(',')[1];
                                            window.WatchItBridge && window.WatchItBridge.onBase64Download(b64, fileName, blob.type || 'application/octet-stream');
                                        };
                                        reader.readAsDataURL(blob);
                                    }).catch(function(err) {
                                        console.error('Blob fetch failed', err);
                                    });
                                }
                                e.preventDefault();
                                e.stopPropagation();
                            }
                        }
                    }, true);

                    if (window.MutationObserver) {
                        new MutationObserver(function() {
                            retarget();
                            ensureStyles();
                        }).observe(document.body || document.documentElement, {
                            childList: true,
                            subtree: true
                        });
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(linkHookJs, null)

            // Inject Multi-Target Media Stream Sniffer (HTML5, Embeds, iframes, JS Players & MSE)
            val mediaSnifferJs = """
                (function() {
                    if (window._watchitMediaSnifferHooked) return;
                    window._watchitMediaSnifferHooked = true;

                    function reportMedia(url, mimeType, isSegmented) {
                        if (!url || typeof url !== 'string') return;
                        if (url.startsWith('blob:') || url.startsWith('data:') || url.length < 5) return;
                        var title = document.title || 'Video Stream';
                        if (window.WatchItBridge && window.WatchItBridge.onMediaDetected) {
                            window.WatchItBridge.onMediaDetected(url, title, mimeType || 'video/mp4', !!isSegmented);
                        }
                    }

                    // 1. Hook HTMLMediaElement prototype
                    var origPlay = HTMLMediaElement.prototype.play;
                    HTMLMediaElement.prototype.play = function() {
                        try {
                            var src = this.currentSrc || this.src;
                            if (src) {
                                var isSeg = src.indexOf('.m3u8') !== -1 || src.indexOf('.mpd') !== -1;
                                reportMedia(src, this.type || (isSeg ? 'application/x-mpegURL' : 'video/mp4'), isSeg);
                            }
                        } catch(e) {}
                        return origPlay.apply(this, arguments);
                    };

                    var origLoad = HTMLMediaElement.prototype.load;
                    HTMLMediaElement.prototype.load = function() {
                        try {
                            var src = this.currentSrc || this.src;
                            if (src) {
                                var isSeg = src.indexOf('.m3u8') !== -1 || src.indexOf('.mpd') !== -1;
                                reportMedia(src, this.type || (isSeg ? 'application/x-mpegURL' : 'video/mp4'), isSeg);
                            }
                        } catch(e) {}
                        return origLoad.apply(this, arguments);
                    };

                    // 2. Scan DOM for video elements and sources
                    function scanMediaElements() {
                        try {
                            var videos = document.querySelectorAll('video');
                            for (var i = 0; i < videos.length; i++) {
                                var v = videos[i];
                                var src = v.currentSrc || v.src;
                                if (src) {
                                    var isSeg = src.indexOf('.m3u8') !== -1 || src.indexOf('.mpd') !== -1;
                                    reportMedia(src, v.type || (isSeg ? 'application/x-mpegURL' : 'video/mp4'), isSeg);
                                }
                                var sources = v.querySelectorAll('source');
                                for (var j = 0; j < sources.length; j++) {
                                    var s = sources[j];
                                    if (s.src) {
                                        var isSegSource = s.src.indexOf('.m3u8') !== -1 || s.src.indexOf('.mpd') !== -1;
                                        reportMedia(s.src, s.type || (isSegSource ? 'application/x-mpegURL' : 'video/mp4'), isSegSource);
                                    }
                                }
                            }

                            // 3. Scan accessible iframes
                            var iframes = document.querySelectorAll('iframe');
                            for (var k = 0; k < iframes.length; k++) {
                                try {
                                    var doc = iframes[k].contentDocument || iframes[k].contentWindow.document;
                                    if (doc) {
                                        var ifeVideos = doc.querySelectorAll('video');
                                        for (var m = 0; m < ifeVideos.length; m++) {
                                            var iv = ifeVideos[m];
                                            var isrc = iv.currentSrc || iv.src;
                                            if (isrc) {
                                                var isSegIfe = isrc.indexOf('.m3u8') !== -1 || isrc.indexOf('.mpd') !== -1;
                                                reportMedia(isrc, iv.type || (isSegIfe ? 'application/x-mpegURL' : 'video/mp4'), isSegIfe);
                                            }
                                        }
                                    }
                                } catch(e) {}
                            }

                            // 4. Hook JS player globals
                            if (window.jwplayer && typeof window.jwplayer === 'function') {
                                try {
                                    var jw = window.jwplayer();
                                    if (jw && typeof jw.getPlaylistItem === 'function') {
                                        var item = jw.getPlaylistItem();
                                        if (item && item.file) {
                                            reportMedia(item.file, 'video/mp4', item.file.indexOf('.m3u8') !== -1);
                                        }
                                    }
                                } catch(e) {}
                            }
                            if (window.videojs && typeof window.videojs.getAllPlayers === 'function') {
                                try {
                                    var vjsPlayers = window.videojs.getAllPlayers();
                                    for (var p = 0; p < vjsPlayers.length; p++) {
                                        var vsrc = vjsPlayers[p].currentSrc && vjsPlayers[p].currentSrc();
                                        if (vsrc) {
                                            reportMedia(vsrc, 'video/mp4', vsrc.indexOf('.m3u8') !== -1);
                                        }
                                    }
                                } catch(e) {}
                            }
                        } catch(e) {}
                    }

                    scanMediaElements();
                    setInterval(scanMediaElements, 3000);

                    if (window.MutationObserver) {
                        new MutationObserver(function() {
                            scanMediaElements();
                        }).observe(document.body || document.documentElement, {
                            childList: true,
                            subtree: true
                        });
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(mediaSnifferJs, null)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: android.webkit.WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        val isMain = request?.isForMainFrame == true
        val failingUrl = request?.url?.toString() ?: ""
        val desc = error?.description?.toString() ?: ""

        if (isMain) {
            val isTransient = desc.contains("ERR_CONNECTION_RESET", ignoreCase = true) ||
                    desc.contains("ERR_CONNECTION_CLOSED", ignoreCase = true) ||
                    desc.contains("ERR_CONNECTION_TIMED_OUT", ignoreCase = true) ||
                    desc.contains("ERR_CACHE_MISS", ignoreCase = true) ||
                    desc.contains("ERR_EMPTY_RESPONSE", ignoreCase = true) ||
                    desc.contains("ERR_NETWORK_CHANGED", ignoreCase = true)

            if (isTransient) {
                if (failingUrl != lastFailingUrl) {
                    lastFailingUrl = failingUrl
                    mainFrameRetryCount = 0
                }
                if (mainFrameRetryCount < 3) {
                    mainFrameRetryCount++
                    view?.postDelayed({
                        view.reload()
                    }, (mainFrameRetryCount * 800L))
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onReceivedError(
        view: WebView?,
        errorCode: Int,
        description: String?,
        failingUrl: String?
    ) {
        super.onReceivedError(view, errorCode, description, failingUrl)
        val desc = description ?: ""
        val isTransient = desc.contains("ERR_CONNECTION_RESET", ignoreCase = true) ||
                desc.contains("ERR_CONNECTION_CLOSED", ignoreCase = true) ||
                desc.contains("ERR_CACHE_MISS", ignoreCase = true) ||
                errorCode == ERROR_CONNECT ||
                errorCode == ERROR_TIMEOUT

        if (isTransient && mainFrameRetryCount < 3) {
            mainFrameRetryCount++
            view?.postDelayed({
                view.reload()
            }, (mainFrameRetryCount * 800L))
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: android.webkit.SslErrorHandler?,
        error: android.net.http.SslError?
    ) {
        val host = error?.url?.let { Uri.parse(it).host } ?: ""
        if (DomainMatcher.isHostAllowed(host, site)) {
            handler?.proceed()
        } else {
            super.onReceivedSslError(view, handler, error)
        }
    }
}
