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

    private fun decodePercentEncoding(str: String): String {
        return str.replace("+", " ").replace("%20", " ")
    }

    fun normalizeDomain(host: String): String {
        return host.trim().lowercase().removePrefix("www.")
    }

    fun isHostAllowed(host: String, site: SiteConfig): Boolean {
        if (host.isBlank()) return false
        val cleanHost = normalizeDomain(host)
        val cleanDomain = normalizeDomain(site.domain)

        if (cleanDomain.isNotBlank() && (cleanHost == cleanDomain || cleanHost.endsWith(".$cleanDomain"))) {
            return true
        }

        for (safe in site.safeCdnDomains) {
            val cleanSafe = normalizeDomain(safe)
            if (cleanSafe.isNotBlank() && (cleanHost == cleanSafe || cleanHost.endsWith(".$cleanSafe"))) {
                return true
            }
        }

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
