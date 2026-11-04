package com.ayoubzulfiqar.watchit.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

object SiteCategory {
    const val ALL = "ALL"
    const val ANIME = "ANIME"
    const val VIDEO_SOCIAL = "VIDEO_SOCIAL"
    const val STREAMING = "STREAMING"
    const val MATURE = "MATURE"
    const val CUSTOM = "CUSTOM"

    fun formatLabel(category: String): String {
        val clean = category.trim()
        if (clean.isBlank() || clean.equals(ALL, ignoreCase = true)) return "All Sites"
        return when (clean.uppercase()) {
            VIDEO_SOCIAL -> "Video & Social"
            ANIME -> "Anime Streams"
            STREAMING -> "Streaming Portals"
            CUSTOM -> "Custom Sites"
            MATURE -> "Mature"
            else -> {
                clean.replace("_", " ")
                    .replace("-", " ")
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { word ->
                        word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    }
            }
        }
    }
}

@Serializable
enum class UserAgentType {
    MOBILE,
    DESKTOP,
    CUSTOM
}

@Immutable
@Serializable
data class SiteConfig(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val domain: String = extractDomain(url),
    val category: String = SiteCategory.CUSTOM,
    val logoUrl: String = "",
    val hideSelectors: List<String> = emptyList(),
    val safeCdnDomains: List<String> = emptyList(),
    val customCss: String = "",
    val customJs: String = "",
    val isAdBlockEnabled: Boolean = true,
    val userAgentType: UserAgentType = UserAgentType.MOBILE,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false
) {
    val effectiveFaviconUrl: String
        get() {
            val trimmed = logoUrl.trim()
            val lower = trimmed.lowercase()
            if (trimmed.isNotBlank() && !lower.endsWith(".ico") && !lower.contains(".ico?")) {
                return trimmed
            }
            val targetDomain = if (domain.isNotBlank()) domain else extractDomain(url)
            return "https://www.google.com/s2/favicons?domain=$targetDomain&sz=128"
        }

    val fullClutterCss: String
        get() {
            val allSelectors = globalHideSelectors + hideSelectors
            val hideRules = if (allSelectors.isNotEmpty()) {
                allSelectors.joinToString("\n") { "$it { display: none !important; }" }
            } else ""
            return listOf(hideRules, customCss).filter { it.isNotBlank() }.joinToString("\n")
        }

    companion object {
        val globalHideSelectors = listOf(
            "[class*=\"ad-banner\" i]",
            "[id*=\"ad-banner\" i]",
            "[class*=\"ad-container\" i]",
            "[id*=\"ad-container\" i]",
            "[class*=\"ad-wrapper\" i]",
            "[class*=\"ad-box\" i]",
            "[class*=\"cookie-banner\" i]",
            "[id*=\"cookie-banner\" i]",
            "[class*=\"cookie-notice\" i]",
            "[id*=\"cookie-notice\" i]",
            "[class*=\"advertisement\" i]",
            "[id*=\"advertisement\" i]",
            "[class*=\"floating-ad\" i]",
            "[id*=\"floating-ad\" i]",
            "ins.adsbygoogle"
        )

        /**
         * Multi-label public suffixes where the registrable domain is three labels long
         * (e.g. "bbc.co.uk" instead of "co.uk"). Covers the common country-code second-level domains.
         */
        private val multiPartSuffixes: Set<String> = setOf(
            "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk", "net.uk", "ltd.uk", "plc.uk",
            "com.au", "net.au", "org.au", "edu.au", "gov.au", "id.au",
            "co.nz", "net.nz", "org.nz", "govt.nz",
            "co.jp", "ne.jp", "or.jp", "ac.jp", "go.jp", "gr.jp",
            "co.kr", "or.kr", "ne.kr", "go.kr",
            "com.br", "net.br", "org.br", "gov.br", "edu.br",
            "com.mx", "org.mx", "gob.mx", "com.ar", "com.co", "com.pe", "com.ve", "com.ec", "com.uy", "com.py", "com.bo", "com.cl",
            "com.tr", "net.tr", "org.tr", "com.tw", "org.tw", "com.hk", "org.hk", "com.sg", "com.my", "com.ph", "com.vn",
            "co.id", "or.id", "web.id", "ac.id", "co.in", "net.in", "org.in", "firm.in", "gen.in", "ind.in",
            "co.za", "org.za", "net.za", "web.za", "com.pk", "com.bd", "com.ng", "com.eg", "com.sa", "co.il", "org.il",
            "com.ua", "net.ua", "org.ua", "com.pl", "net.pl", "org.pl", "com.ru", "net.ru", "org.ru",
            "com.cn", "net.cn", "org.cn", "gov.cn", "co.th", "or.th", "in.th", "go.th",
            "com.gt", "com.do", "com.pr", "com.ni", "com.hn", "com.sv", "com.pa", "com.cu",
            "co.ke", "co.ug", "co.tz", "com.gh", "com.et", "com.lb", "com.kw", "com.qa", "com.om", "com.bh",
            "com.np", "com.lk", "com.mm", "com.kh", "com.au", "co.cr", "com.es", "com.pt", "co.at", "or.at",
            "com.de", "co.hu", "com.ro", "com.gr", "co.no", "com.se", "co.dk", "com.fr", "co.it"
        )

        /**
         * Extracts the registrable (apex) domain from a URL or host string.
         *
         * Handles scheme, userinfo, port, path, query and fragment stripping, the `www.` prefix,
         * IPv4 hosts, and common multi-label public suffixes (e.g. `bbc.co.uk`).
         */
        fun extractDomain(rawUrl: String): String {
            return try {
                var host = rawUrl.trim().lowercase()
                if (host.isBlank()) return ""

                val schemeIdx = host.indexOf("://")
                if (schemeIdx != -1) host = host.substring(schemeIdx + 3)
                if (host.startsWith("//")) host = host.removePrefix("//")

                host = host.takeWhile { it != '/' && it != '?' && it != '#' }
                host = host.substringAfterLast('@')

                if (host.startsWith("[")) {
                    // IPv6 literal, e.g. [::1]:8080
                    val end = host.indexOf(']')
                    return if (end != -1) host.substring(0, end + 1) else host
                }
                host = host.substringBefore(':')
                host = host.removePrefix("www.").trim('.')
                if (host.isBlank()) return ""

                val parts = host.split('.').filter { it.isNotBlank() }
                if (parts.size <= 2) return parts.joinToString(".")

                val isIpv4 = parts.size == 4 && parts.all { p -> p.all { it.isDigit() } }
                if (isIpv4) return host

                val lastTwo = parts.takeLast(2).joinToString(".")
                if (lastTwo in multiPartSuffixes) {
                    parts.takeLast(3).joinToString(".")
                } else {
                    lastTwo
                }
            } catch (e: Exception) {
                ""
            }
        }

        /**
         * Produces a stable comparison key for a URL so `https://Example.com/` and `example.com` dedupe together.
         */
        fun normalizedUrlKey(rawUrl: String): String {
            var s = rawUrl.trim().lowercase()
            if (s.isBlank()) return ""
            val schemeIdx = s.indexOf("://")
            if (schemeIdx != -1) s = s.substring(schemeIdx + 3)
            s = s.substringBefore('#')
            s = s.removePrefix("www.")
            s = s.trimEnd('/')
            return s
        }
    }
}
