package com.ayoubzulfiqar.watchit.domain.shield

import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

object DomainMatcher {

    val globalSafeCdnDomains: Set<String> = setOf(
        "googlevideo.com",
        "ytimg.com",
        "gstatic.com",
        "googleusercontent.com",
        "cloudfront.net",
        "akamaihd.net",
        "vimeocdn.com",
        "twimg.com",
        "jsdelivr.net",
        "unpkg.com",
        "fastly.net",
        // TikTok / Shorts Video CDNs
        "tiktokcdn.com",
        "tiktokcdn-us.com",
        "tiktokcdn-eu.com",
        "tiktokv.com",
        "byteoversea.com",
        "byteoversea.net",
        "bytedance.com",
        "ibytedtos.com",
        "ibyteimg.com",
        "muscdn.com",
        "ttwstatic.com",
        // Anti-bot & Captcha verification infrastructure
        "cloudflare.com",
        "cloudflare.net",
        "cloudflareinsights.com",
        "cloudflarestream.com",
        "cf-assets.com",
        "turnstile.com",
        "recaptcha.net",
        "google.com",
        "hcaptcha.com",
        "arkoselabs.com",
        "funcaptcha.com",
        "perimeterx.net",
        "incapsula.com"
    )

    val globalDownloadHosts: Set<String> = setOf(
        "kwik.cx",
        "kwik.si",
        "uwucdn.top",
        "uwucdn.net",
        "uwucdn.com",
        "mp4upload.com",
        "gofile.io",
        "mega.nz",
        "mega.co.nz",
        "pixeldrain.com",
        "mediafire.com",
        "krakenfiles.com",
        "qiwi.gg",
        "qiwi.to",
        "doodstream.com",
        "dood.to",
        "dood.so",
        "dood.ws",
        "dood.cx",
        "streamtape.com",
        "filelions.to",
        "filelions.online",
        "streamwish.to",
        "vidguard.to",
        "dropload.io",
        "mixdrop.co",
        "mixdrop.to",
        "1fichier.com",
        "send.cm",
        "buzzheavier.com",
        "rapid-cloud.co",
        "megacloud.tv"
    )

    val downloadableExtensions: Set<String> = setOf(
        ".mp4", ".mkv", ".webm", ".avi", ".mov", ".wmv", ".flv", ".3gp", ".m4v", ".ts",
        ".zip", ".rar", ".7z", ".tar", ".gz", ".apk", ".pdf",
        ".mp3", ".m4a", ".aac", ".opus", ".flac", ".wav"
    )

    /** Media container / manifest extensions the sniffer reports as playable streams. */
    val mediaStreamExtensions: Set<String> = setOf(
        ".mp4", ".m4v", ".webm", ".mkv", ".mov", ".m3u8", ".mpd", ".flv", ".3gp"
    )

    fun isDownloadableUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val cleanUrl = url.trim().lowercase()
        val urlWithoutFragment = cleanUrl.split("#")[0]
        val path = urlWithoutFragment.split("?")[0]

        // 1. Path ends with a downloadable extension
        if (downloadableExtensions.any { ext -> path.endsWith(ext) }) {
            return true
        }

        // 2. Query parameter contains a downloadable extension (e.g. ?file=video.mp4, ?filename=ep.mkv)
        val queryIdx = urlWithoutFragment.indexOf('?')
        if (queryIdx != -1 && queryIdx < urlWithoutFragment.length - 1) {
            val queryString = urlWithoutFragment.substring(queryIdx + 1)
            val params = queryString.split("&")
            for (p in params) {
                val eqIdx = p.indexOf('=')
                val value = if (eqIdx != -1) p.substring(eqIdx + 1) else p
                if (downloadableExtensions.any { ext -> value.endsWith(ext) }) {
                    return true
                }
            }
        }

        // 3. Dedicated video stream or download path segments combined with an extension in URL
        val hasPathMarker = path.contains("/mp4/") || path.contains("/mkv/") || path.contains("/video/") || path.contains("/download/")
        if (hasPathMarker && downloadableExtensions.any { ext -> cleanUrl.contains(ext) }) {
            return true
        }

        return false
    }

    /** Returns the media mime type for a URL, or null when the URL is not a recognised media stream. */
    fun mediaMimeTypeForUrl(url: String): String? {
        val path = url.trim().lowercase().substringBefore('#').substringBefore('?')
        return when {
            path.endsWith(".m3u8") -> "application/x-mpegURL"
            path.endsWith(".mpd") -> "application/dash+xml"
            path.endsWith(".webm") -> "video/webm"
            path.endsWith(".mkv") -> "video/x-matroska"
            path.endsWith(".mov") -> "video/quicktime"
            path.endsWith(".flv") -> "video/x-flv"
            path.endsWith(".3gp") -> "video/3gpp"
            path.endsWith(".mp4") || path.endsWith(".m4v") -> "video/mp4"
            else -> null
        }
    }

    fun extractFileNameFromUrl(url: String): String? {
        val cleanUrl = url.split("#")[0]
        val queryIdx = cleanUrl.indexOf('?')
        if (queryIdx != -1) {
            val query = cleanUrl.substring(queryIdx + 1)
            val params = query.split("&")
            for (p in params) {
                val parts = p.split("=", limit = 2)
                if (parts.size == 2) {
                    val key = parts[0].lowercase()
                    val value = parts[1]
                    if ((key == "file" || key == "filename" || key == "name" || key == "title") &&
                        downloadableExtensions.any { ext -> value.lowercase().endsWith(ext) }) {
                        return decodePercentEncoding(value)
                    }
                }
            }
        }
        val path = cleanUrl.split("?")[0]
        val lastSegment = path.substringAfterLast('/')
        if (downloadableExtensions.any { ext -> lastSegment.lowercase().endsWith(ext) }) {
            return decodePercentEncoding(lastSegment)
        }
        return null
    }

    /**
     * Full RFC 3986 percent-decoding (UTF-8) with `+` treated as a space, as used in query strings.
     * Invalid escape sequences are kept verbatim instead of throwing.
     */
    fun decodePercentEncoding(str: String): String {
        if (!str.contains('%') && !str.contains('+')) return str
        val bytes = ArrayList<Byte>(str.length)
        var i = 0
        while (i < str.length) {
            val c = str[i]
            when {
                c == '+' -> {
                    bytes.add(' '.code.toByte())
                    i++
                }
                c == '%' && i + 2 < str.length -> {
                    val hex = str.substring(i + 1, i + 3)
                    val value = hex.toIntOrNull(16)
                    if (value != null) {
                        bytes.add(value.toByte())
                        i += 3
                    } else {
                        bytes.add(c.code.toByte())
                        i++
                    }
                }
                else -> {
                    val encoded = c.toString().encodeToByteArray()
                    for (b in encoded) bytes.add(b)
                    i++
                }
            }
        }
        return bytes.toByteArray().decodeToString()
    }

    fun normalizeDomain(host: String): String {
        return host.trim().lowercase().removePrefix("www.")
    }

    /** True for the opened site itself. The site must never be shielded from the user. */
    fun isSiteHost(host: String, site: SiteConfig): Boolean {
        if (host.isBlank()) return false
        val cleanHost = normalizeDomain(host)
        val cleanDomain = normalizeDomain(site.domain)
        return cleanDomain.isNotBlank() && (cleanHost == cleanDomain || cleanHost.endsWith(".$cleanDomain"))
    }

    /** True for CDNs declared by the site. Checked after block lists so a catalog cannot exempt a tracker. */
    fun isDeclaredCdn(host: String, site: SiteConfig): Boolean {
        if (host.isBlank()) return false
        val cleanHost = normalizeDomain(host)
        for (safe in site.safeCdnDomains) {
            val cleanSafe = normalizeDomain(safe)
            if (cleanSafe.isNotBlank() && (cleanHost == cleanSafe || cleanHost.endsWith(".$cleanSafe"))) {
                return true
            }
        }
        return false
    }

    /** True for the site's own domain or a CDN it explicitly declares. */
    fun isSiteOrDeclaredCdn(host: String, site: SiteConfig): Boolean =
        isSiteHost(host, site) || isDeclaredCdn(host, site)

    fun isHostAllowed(host: String, site: SiteConfig): Boolean {
        if (host.isBlank()) return false
        val cleanHost = normalizeDomain(host)
        if (isSiteOrDeclaredCdn(cleanHost, site)) return true

        for (safe in globalSafeCdnDomains) {
            val cleanSafe = normalizeDomain(safe)
            if (cleanSafe.isNotBlank() && (cleanHost == cleanSafe || cleanHost.endsWith(".$cleanSafe"))) {
                return true
            }
        }

        for (dl in globalDownloadHosts) {
            val cleanDl = normalizeDomain(dl)
            if (cleanDl.isNotBlank() && (cleanHost == cleanDl || cleanHost.endsWith(".$cleanDl"))) {
                return true
            }
        }

        return false
    }
}
