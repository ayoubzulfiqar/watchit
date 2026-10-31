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

        return false
    }
}
