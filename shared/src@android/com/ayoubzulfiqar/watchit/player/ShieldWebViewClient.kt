package com.ayoubzulfiqar.watchit.player

import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.shield.DomainMatcher
import com.ayoubzulfiqar.watchit.domain.shield.ShieldFilterList
import com.ayoubzulfiqar.watchit.domain.shield.ShieldPolicy
import java.io.ByteArrayInputStream
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class ShieldWebViewClient(
    private val site: SiteConfig,
    private val onUrlChanged: (String) -> Unit = {},
    private val onTitleChanged: (String) -> Unit = {},
    private val onBlockedIncrement: () -> Unit = {},
    private val onNavStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit = { _, _ -> },
    private val onMediaDetected: (MediaStreamInfo) -> Unit = {},
    private val onShieldEvent: (ShieldEvent) -> Unit = {},
    private val onPageError: (PageLoadError?) -> Unit = {}
) : WebViewClient() {

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Media URLs already reported for the current page (sniffing happens on a worker thread). */
    private val reportedMediaUrls: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

    private var mainFrameRetryCount = 0
    private var lastFailingUrl: String? = null

    private fun countBlocked(kind: ShieldEvent.Kind, host: String) {
        AppSettings.incrementBlockedCounter()
        mainHandler.post {
            onBlockedIncrement()
            onShieldEvent(ShieldEvent(kind, host))
        }
    }

    private fun shieldOn(): Boolean = AppSettings.isGlobalShieldEnabled

    /**
     * Shared top-level navigation policy for both the modern and legacy callbacks.
     * @return true when the navigation was consumed (blocked, downloaded or redirected).
     */
    private fun handleNavigation(view: WebView?, uri: Uri, hasGesture: Boolean, isRedirect: Boolean): Boolean {
        val scheme = uri.scheme?.lowercase() ?: ""
        val urlString = uri.toString()

        if (scheme != "http" && scheme != "https") {
            if (scheme == "about" || scheme == "data" || scheme == "blob" || scheme == "javascript") return false
            if (scheme == "intent") {
                try {
                    val intent = android.content.Intent.parseUri(urlString, android.content.Intent.URI_INTENT_SCHEME)
                    val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                    if (!fallbackUrl.isNullOrBlank() && fallbackUrl.startsWith("http")) {
                        val fallbackHost = Uri.parse(fallbackUrl).host ?: ""
                        val allowed = ShieldPolicy.allowNavigation(
                            host = fallbackHost,
                            site = site,
                            shieldEnabled = shieldOn(),
                            aggressive = AppSettings.isAggressivePopupBlocking,
                            hasUserGesture = hasGesture,
                            isRedirect = isRedirect
                        )
                        if (allowed) {
                            view?.loadUrl(fallbackUrl)
                            return true
                        }
                    }
                } catch (_: Exception) {
                }
            }
            // intent://, market://, tel:, sms:, mailto:, custom app schemes: never leave the player.
            countBlocked(ShieldEvent.Kind.NAVIGATION_BLOCKED, "$scheme: link")
            return true
        }

        val host = uri.host ?: ""

        if (DomainMatcher.isDownloadableUrl(urlString)) {
            val allowed = ShieldPolicy.allowDownload(host, site, shieldOn(), hasGesture)
            if (!allowed) {
                countBlocked(ShieldEvent.Kind.DOWNLOAD_BLOCKED, host)
                return true
            }
            val ctx = view?.context ?: return false
            PlatformDownloader.downloadUrl(
                context = ctx,
                url = urlString,
                userAgent = view.settings.userAgentString,
                referer = view.url
            )
            return true
        }

        val allowed = ShieldPolicy.allowNavigation(
            host = host,
            site = site,
            shieldEnabled = shieldOn(),
            aggressive = AppSettings.isAggressivePopupBlocking,
            hasUserGesture = hasGesture,
            isRedirect = isRedirect
        )
        if (allowed) return false

        countBlocked(ShieldEvent.Kind.NAVIGATION_BLOCKED, host)
        return true
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        return handleNavigation(view, uri, hasGesture = request.hasGesture(), isRedirect = request.isRedirect)
    }

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        if (url == null) return false
        return handleNavigation(view, Uri.parse(url), hasGesture = true, isRedirect = false)
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val uri = request?.url
        if (uri != null) {
            val host = uri.host?.lowercase() ?: ""
            val pathAndQuery = (uri.encodedPath ?: "") + (uri.encodedQuery?.let { "?$it" } ?: "")

            // Main-frame documents are governed by the navigation policy, not the resource policy.
            val isMainFrame = request.isForMainFrame
            if (!isMainFrame && !ShieldPolicy.allowResource(host, site, shieldOn(), pathAndQuery)) {
                countBlocked(ShieldEvent.Kind.NETWORK_BLOCKED, host)
                return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
            }

            if (AppSettings.isAutoSniffEnabled && !ShieldFilterList.isBlockedHost(host)) {
                val urlString = uri.toString()
                val mimeType = DomainMatcher.mediaMimeTypeForUrl(urlString)
                if (mimeType != null && reportedMediaUrls.add(urlString)) {
                    val isSegmented = mimeType.contains("mpegurl", ignoreCase = true) || mimeType.contains("dash", ignoreCase = true)
                    mainHandler.post {
                        val pageTitle = try {
                            view?.title?.takeIf { it.isNotBlank() } ?: site.name
                        } catch (_: Throwable) {
                            site.name
                        }
                        onMediaDetected(
                            MediaStreamInfo(
                                url = urlString,
                                title = pageTitle,
                                mimeType = mimeType,
                                isSegmented = isSegmented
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
        view?.let { onNavStateChanged(it.canGoBack(), it.canGoForward()) }
    }

    private fun encodedCleanerCss(): String {
        if (!AppSettings.isCosmeticFiltering) return ""
        val css = site.fullClutterCss
        if (css.isBlank()) return ""
        return css.replace("\\", "\\\\").replace("\n", " ").replace("'", "\\'")
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        reportedMediaUrls.clear()
        if (url != null) onUrlChanged(url)
        mainHandler.post { onPageError(null) }
        view?.let {
            onNavStateChanged(it.canGoBack(), it.canGoForward())
            val encodedCss = encodedCleanerCss()
            if (encodedCss.isNotBlank()) {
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
            if (AppSettings.isAggressivePopupBlocking && shieldOn() && site.isAdBlockEnabled) {
                it.evaluateJavascript(POPUP_HARDENING_JS, null)
            }
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        mainFrameRetryCount = 0
        if (url != null) onUrlChanged(url)
        val webView = view ?: return
        onNavStateChanged(webView.canGoBack(), webView.canGoForward())

        val title = webView.title ?: ""
        if (title.isNotBlank()) onTitleChanged(title)

        val encodedCss = encodedCleanerCss()
        if (encodedCss.isNotBlank()) {
            webView.evaluateJavascript(
                """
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
                """.trimIndent(),
                null
            )
        }

        webView.evaluateJavascript(SPA_HOOK_JS, null)
        webView.evaluateJavascript(linkHookJs(encodedCss), null)
        webView.evaluateJavascript(PROGRESS_HOOK_JS, null)
        if (AppSettings.isAutoSniffEnabled) {
            webView.evaluateJavascript(MEDIA_SNIFFER_JS, null)
        }
        if (shieldOn() && site.isAdBlockEnabled) {
            if (AppSettings.isAggressivePopupBlocking) webView.evaluateJavascript(POPUP_HARDENING_JS, null)
            if (AppSettings.isCosmeticFiltering) webView.evaluateJavascript(DOM_CLEANER_JS, null)
        }

        val customJs = site.customJs.trim()
        if (customJs.isNotBlank()) {
            webView.evaluateJavascript("(function(){ try { $customJs } catch (e) { console.error('WatchIt customJs', e); } })();", null)
        }
    }

    private fun isTransient(desc: String, errorCode: Int = 0): Boolean {
        return desc.contains("ERR_CONNECTION_RESET", ignoreCase = true) ||
            desc.contains("ERR_CONNECTION_CLOSED", ignoreCase = true) ||
            desc.contains("ERR_CONNECTION_TIMED_OUT", ignoreCase = true) ||
            desc.contains("ERR_CACHE_MISS", ignoreCase = true) ||
            desc.contains("ERR_EMPTY_RESPONSE", ignoreCase = true) ||
            desc.contains("ERR_NETWORK_CHANGED", ignoreCase = true) ||
            desc.contains("ERR_TIMED_OUT", ignoreCase = true) ||
            errorCode == ERROR_CONNECT || errorCode == ERROR_TIMEOUT
    }

    private fun humanizeError(desc: String): String {
        val d = desc.uppercase()
        return when {
            d.contains("ERR_INTERNET_DISCONNECTED") -> "No internet connection."
            d.contains("ERR_NAME_NOT_RESOLVED") || d.contains("ERR_NAME_RESOLUTION_FAILED") -> "The site's address could not be resolved. Check the URL or your DNS."
            d.contains("ERR_CONNECTION_REFUSED") -> "The server refused the connection."
            d.contains("ERR_TIMED_OUT") || d.contains("ERR_CONNECTION_TIMED_OUT") -> "The connection timed out."
            d.contains("ERR_CONNECTION_RESET") || d.contains("ERR_CONNECTION_CLOSED") -> "The connection was interrupted."
            d.contains("ERR_SSL") || d.contains("ERR_CERT") -> "The site's security certificate could not be verified, so the connection was refused."
            d.contains("ERR_BLOCKED_BY") -> "The request was blocked."
            d.contains("ERR_TOO_MANY_REDIRECTS") -> "The page redirected too many times."
            desc.isBlank() -> "The page could not be loaded."
            else -> desc
        }
    }

    private fun handleMainFrameFailure(view: WebView?, failingUrl: String, desc: String, errorCode: Int = 0) {
        if (failingUrl != lastFailingUrl) {
            lastFailingUrl = failingUrl
            mainFrameRetryCount = 0
        }
        if (isTransient(desc, errorCode) && mainFrameRetryCount < 3) {
            mainFrameRetryCount++
            view?.postDelayed({ view.reload() }, (mainFrameRetryCount * 800L))
            return
        }
        val error = PageLoadError(url = failingUrl, description = humanizeError(desc))
        mainHandler.post { onPageError(error) }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: android.webkit.WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame != true) return
        val failingUrl = request.url?.toString() ?: ""
        val desc = error?.description?.toString() ?: ""
        handleMainFrameFailure(view, failingUrl, desc, error?.errorCode ?: 0)
    }

    @Deprecated("Deprecated in Java")
    override fun onReceivedError(
        view: WebView?,
        errorCode: Int,
        description: String?,
        failingUrl: String?
    ) {
        super.onReceivedError(view, errorCode, description, failingUrl)
        handleMainFrameFailure(view, failingUrl ?: "", description ?: "", errorCode)
    }

    /**
     * Certificate errors are never bypassed: silently proceeding would expose logins and cookies
     * to man-in-the-middle attacks and is a Play Store rejection reason.
     */
    override fun onReceivedSslError(
        view: WebView?,
        handler: android.webkit.SslErrorHandler?,
        error: android.net.http.SslError?
    ) {
        handler?.cancel()
        val url = error?.url ?: view?.url ?: ""
        mainHandler.post {
            onPageError(PageLoadError(url, "The site's security certificate could not be verified, so the connection was refused."))
        }
    }

    companion object {
        private val SPA_HOOK_JS = """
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

                var lastTitle = document.title;
                setInterval(function() {
                    if (document.title && document.title !== lastTitle) {
                        lastTitle = document.title;
                        window.WatchItBridge && window.WatchItBridge.onUrlChange(location.href, document.title);
                    }
                }, 2000);
            })();
        """.trimIndent()

        private val PROGRESS_HOOK_JS = """
            (function() {
                if (window._watchitProgressHooked) return;
                window._watchitProgressHooked = true;
                var last = 0;
                document.addEventListener('timeupdate', function(e) {
                    var v = e.target;
                    if (!v || !v.duration || v.duration === Infinity || v.duration < 30) return;
                    var now = Date.now();
                    if (now - last < 5000) return;
                    last = now;
                    try {
                        window.WatchItBridge && window.WatchItBridge.onPlaybackProgress(v.currentTime, v.duration);
                    } catch (err) {}
                }, true);
            })();
        """.trimIndent()

        /**
         * Neutralises the most common pop-under tricks at the JS level: window.open to blocked
         * hosts, programmatic clicks on hidden anchors, and body-level onclick redirect handlers.
         */
        private val POPUP_HARDENING_JS = """
            (function() {
                if (window._watchitPopupHardened) return;
                window._watchitPopupHardened = true;
                var base = location.hostname.replace(/^www\./, '');
                function sameSite(h) { return h === base || h.endsWith('.' + base); }
                function hostOf(u) { try { return new URL(u, location.href).hostname.replace(/^www\./, ''); } catch (e) { return ''; } }
                function blocked(h) { try { return !!(window.WatchItBridge && window.WatchItBridge.isBlockedHost(h)); } catch (e) { return false; } }

                var origOpen = window.open;
                window.open = function(u) {
                    try {
                        var h = u ? hostOf(String(u)) : '';
                        if (h && !sameSite(h) && blocked(h)) {
                            window.WatchItBridge && window.WatchItBridge.onPopupBlocked(h);
                            return null;
                        }
                    } catch (e) {}
                    return origOpen.apply(window, arguments);
                };

                // Programmatic .click() on anchors that were never rendered is the classic pop-under trigger.
                var origClick = HTMLElement.prototype.click;
                HTMLElement.prototype.click = function() {
                    try {
                        if (this.tagName === 'A' && this.href) {
                            var h = hostOf(this.href);
                            var rect = this.getBoundingClientRect();
                            var hidden = rect.width === 0 || rect.height === 0;
                            if (h && !sameSite(h) && (blocked(h) || hidden)) {
                                window.WatchItBridge && window.WatchItBridge.onPopupBlocked(h || 'hidden-link');
                                return;
                            }
                        }
                    } catch (e) {}
                    return origClick.apply(this, arguments);
                };
            })();
        """.trimIndent()

        /**
         * DOM cleaner: hides ad iframes (blocked hosts or standard ad sizes from third parties),
         * anti-adblock walls, and transparent full-screen click-jacking overlays.
         */
        private val DOM_CLEANER_JS = """
            (function() {
                if (window._watchitCleanerHooked) return;
                window._watchitCleanerHooked = true;

                var AD_SIZES = {'300x250':1,'728x90':1,'320x50':1,'160x600':1,'300x600':1,'336x280':1,'970x250':1,'970x90':1,'320x100':1,'468x60':1,'250x250':1,'200x200':1,'120x600':1,'300x50':1,'320x480':1,'480x320':1};
                var base = location.hostname.replace(/^www\./, '');
                function sameSite(h) { return !h || h === base || h.endsWith('.' + base); }
                function hostOf(u) { try { return new URL(u, location.href).hostname.replace(/^www\./, ''); } catch (e) { return ''; } }
                function blocked(h) { try { return !!(h && window.WatchItBridge && window.WatchItBridge.isBlockedHost(h)); } catch (e) { return false; } }
                function hasMedia(el) { try { return el.tagName === 'VIDEO' || el.tagName === 'AUDIO' || !!el.querySelector('video, audio, canvas'); } catch (e) { return false; } }
                function hide(el, why) {
                    try {
                        el.style.setProperty('display', 'none', 'important');
                        el.setAttribute('data-watchit-removed', why);
                    } catch (e) {}
                }
                function report(n) { try { window.WatchItBridge && window.WatchItBridge.onCosmeticRemoved(n); } catch (e) {} }

                var AB_SELECTORS = '[id*="adblock" i],[class*="adblock" i],[id*="ad-block" i],[class*="ad-block" i],.fc-ab-root,#fc-ab-root,[class*="anti-ad" i],[id*="antiad" i],[class*="blocker-notice" i],[id*="blocker-notice" i],[class*="adb-modal" i],[id*="adb-modal" i]';

                function clean() {
                    var removed = 0;
                    var unlockScroll = false;
                    try {
                        // 1. Ad iframes: blocked hosts, or standard ad creative sizes from third parties.
                        var iframes = document.querySelectorAll('iframe:not([data-watchit-removed])');
                        for (var i = 0; i < iframes.length; i++) {
                            var f = iframes[i];
                            var src = f.src || f.getAttribute('data-src') || '';
                            var h = hostOf(src);
                            if (h && blocked(h)) { hide(f, 'blocked-host'); removed++; continue; }
                            if (h && !sameSite(h)) {
                                // clientWidth/Height exclude borders; also honour declared width/height attributes.
                                var cw = f.clientWidth || 0, ch = f.clientHeight || 0;
                                var aw = parseInt(f.getAttribute('width') || '0', 10), ah = parseInt(f.getAttribute('height') || '0', 10);
                                var keys = [cw + 'x' + ch, aw + 'x' + ah];
                                var r = f.getBoundingClientRect();
                                keys.push(Math.round(r.width) + 'x' + Math.round(r.height));
                                for (var q = 0; q < keys.length; q++) {
                                    if (AD_SIZES[keys[q]]) { hide(f, 'ad-size'); removed++; break; }
                                }
                            }
                        }

                        // 2. Anti-adblock walls and overlays that lock the page.
                        var walls = document.querySelectorAll(AB_SELECTORS);
                        for (var w = 0; w < walls.length; w++) {
                            var el = walls[w];
                            if (el.hasAttribute('data-watchit-removed') || hasMedia(el)) continue;
                            var cs = getComputedStyle(el);
                            var rr = el.getBoundingClientRect();
                            var cover = (rr.width * rr.height) / Math.max(1, innerWidth * innerHeight);
                            if (cs.position === 'fixed' || cs.position === 'absolute' || cover > 0.4) {
                                hide(el, 'anti-adblock');
                                removed++;
                                unlockScroll = true;
                            }
                        }

                        // 3. Transparent click-jacking layers over the page (top two DOM levels only).
                        var candidates = [];
                        var top = document.body ? document.body.children : [];
                        for (var t = 0; t < top.length && candidates.length < 400; t++) {
                            candidates.push(top[t]);
                            var kids = top[t].children;
                            for (var k = 0; k < kids.length && candidates.length < 400; k++) candidates.push(kids[k]);
                        }
                        for (var c = 0; c < candidates.length; c++) {
                            var n = candidates[c];
                            if (!n || n.hasAttribute('data-watchit-removed')) continue;
                            var tag = n.tagName;
                            if (tag !== 'DIV' && tag !== 'A' && tag !== 'SPAN' && tag !== 'SECTION') continue;
                            var st = getComputedStyle(n);
                            if (st.position !== 'fixed' && st.position !== 'absolute') continue;
                            var z = parseInt(st.zIndex || '0', 10);
                            if (isNaN(z) || z < 1000) continue;
                            var rect = n.getBoundingClientRect();
                            var coverage = (rect.width * rect.height) / Math.max(1, innerWidth * innerHeight);
                            if (coverage < 0.6) continue;
                            if (hasMedia(n) || n.querySelector('input, textarea, select, button, form, img')) continue;
                            var op = parseFloat(st.opacity || '1');
                            var bg = st.backgroundColor;
                            var transparent = op <= 0.1 || bg === 'rgba(0, 0, 0, 0)' || bg === 'transparent';
                            var text = (n.innerText || '').trim();
                            if (transparent && text.length === 0) { hide(n, 'overlay'); removed++; }
                        }

                        if (unlockScroll) {
                            document.documentElement.style.setProperty('overflow', 'auto', 'important');
                            if (document.body) document.body.style.setProperty('overflow', 'auto', 'important');
                        }
                    } catch (e) {}
                    if (removed > 0) report(removed);
                }

                clean();
                setInterval(clean, 2500);
                document.addEventListener('click', function() { setTimeout(clean, 60); }, true);
                if (window.MutationObserver) {
                    var pending = false;
                    new MutationObserver(function() {
                        if (pending) return;
                        pending = true;
                        setTimeout(function() { pending = false; clean(); }, 400);
                    }).observe(document.documentElement, { childList: true, subtree: true });
                }
            })();
        """.trimIndent()

        private fun linkHookJs(encodedCss: String): String = """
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
                    var a = e.target && e.target.closest ? e.target.closest('a') : null;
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

        private val MEDIA_SNIFFER_JS = """
            (function() {
                if (window._watchitMediaSnifferHooked) return;
                window._watchitMediaSnifferHooked = true;

                var reported = {};
                function guessMime(url, fallback) {
                    var u = (url || '').toLowerCase().split('?')[0];
                    if (u.indexOf('.m3u8') !== -1) return 'application/x-mpegURL';
                    if (u.indexOf('.mpd') !== -1) return 'application/dash+xml';
                    if (u.indexOf('.webm') !== -1) return 'video/webm';
                    if (u.indexOf('.mkv') !== -1) return 'video/x-matroska';
                    if (u.indexOf('.ogg') !== -1 || u.indexOf('.ogv') !== -1) return 'video/ogg';
                    return fallback || 'video/mp4';
                }
                function reportMedia(url, mimeType) {
                    if (!url || typeof url !== 'string') return;
                    if (url.startsWith('blob:') || url.startsWith('data:') || url.length < 5) return;
                    if (reported[url]) return;
                    reported[url] = true;
                    var isSeg = url.indexOf('.m3u8') !== -1 || url.indexOf('.mpd') !== -1;
                    var title = document.title || 'Video Stream';
                    if (window.WatchItBridge && window.WatchItBridge.onMediaDetected) {
                        window.WatchItBridge.onMediaDetected(url, title, guessMime(url, mimeType), !!isSeg);
                    }
                }

                var origPlay = HTMLMediaElement.prototype.play;
                HTMLMediaElement.prototype.play = function() {
                    try {
                        var src = this.currentSrc || this.src;
                        if (src) reportMedia(src, this.type);
                    } catch(e) {}
                    return origPlay.apply(this, arguments);
                };

                var origLoad = HTMLMediaElement.prototype.load;
                HTMLMediaElement.prototype.load = function() {
                    try {
                        var src = this.currentSrc || this.src;
                        if (src) reportMedia(src, this.type);
                    } catch(e) {}
                    return origLoad.apply(this, arguments);
                };

                try {
                    var origFetch = window.fetch;
                    if (origFetch) {
                        window.fetch = function(input) {
                            try {
                                var u = typeof input === 'string' ? input : (input && input.url);
                                if (u && (u.indexOf('.m3u8') !== -1 || u.indexOf('.mpd') !== -1)) reportMedia(u);
                            } catch(e) {}
                            return origFetch.apply(this, arguments);
                        };
                    }
                    var origOpen = XMLHttpRequest.prototype.open;
                    XMLHttpRequest.prototype.open = function(method, url) {
                        try {
                            if (url && (url.indexOf('.m3u8') !== -1 || url.indexOf('.mpd') !== -1)) reportMedia(url);
                        } catch(e) {}
                        return origOpen.apply(this, arguments);
                    };
                } catch(e) {}

                function scanMediaElements() {
                    try {
                        var videos = document.querySelectorAll('video');
                        for (var i = 0; i < videos.length; i++) {
                            var v = videos[i];
                            var src = v.currentSrc || v.src;
                            if (src) reportMedia(src, v.type);
                            var sources = v.querySelectorAll('source');
                            for (var j = 0; j < sources.length; j++) {
                                if (sources[j].src) reportMedia(sources[j].src, sources[j].type);
                            }
                        }

                        var iframes = document.querySelectorAll('iframe');
                        for (var k = 0; k < iframes.length; k++) {
                            try {
                                var doc = iframes[k].contentDocument || iframes[k].contentWindow.document;
                                if (doc) {
                                    var ifeVideos = doc.querySelectorAll('video');
                                    for (var m = 0; m < ifeVideos.length; m++) {
                                        var isrc = ifeVideos[m].currentSrc || ifeVideos[m].src;
                                        if (isrc) reportMedia(isrc, ifeVideos[m].type);
                                    }
                                }
                            } catch(e) {}
                        }

                        if (window.jwplayer && typeof window.jwplayer === 'function') {
                            try {
                                var jw = window.jwplayer();
                                if (jw && typeof jw.getPlaylistItem === 'function') {
                                    var item = jw.getPlaylistItem();
                                    if (item && item.file) reportMedia(item.file);
                                    if (item && item.sources) {
                                        for (var s = 0; s < item.sources.length; s++) {
                                            if (item.sources[s].file) reportMedia(item.sources[s].file, item.sources[s].type);
                                        }
                                    }
                                }
                            } catch(e) {}
                        }
                        if (window.videojs && typeof window.videojs.getAllPlayers === 'function') {
                            try {
                                var vjsPlayers = window.videojs.getAllPlayers();
                                for (var p = 0; p < vjsPlayers.length; p++) {
                                    var vsrc = vjsPlayers[p].currentSrc && vjsPlayers[p].currentSrc();
                                    if (vsrc) reportMedia(vsrc);
                                }
                            } catch(e) {}
                        }
                        if (window.Hls && window.Hls.instances) {
                            try {
                                var inst = window.Hls.instances;
                                for (var h = 0; h < inst.length; h++) {
                                    if (inst[h] && inst[h].url) reportMedia(inst[h].url, 'application/x-mpegURL');
                                }
                            } catch(e) {}
                        }
                    } catch(e) {}
                }

                window._watchitScanMedia = function() {
                    reported = {};
                    scanMediaElements();
                };

                scanMediaElements();
                setInterval(scanMediaElements, 3000);

                if (window.MutationObserver) {
                    var pending = false;
                    new MutationObserver(function() {
                        if (pending) return;
                        pending = true;
                        setTimeout(function() { pending = false; scanMediaElements(); }, 500);
                    }).observe(document.body || document.documentElement, {
                        childList: true,
                        subtree: true
                    });
                }
            })();
        """.trimIndent()
    }
}
