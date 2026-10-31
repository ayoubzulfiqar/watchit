package com.ayoubzulfiqar.watchit.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class SiteCategory {
    ALL,
    ANIME,
    VIDEO_SOCIAL,
    STREAMING,
    MATURE,
    CUSTOM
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
    val id: String,
    val name: String,
    val url: String,
    val domain: String = extractDomain(url),
    val category: SiteCategory = SiteCategory.STREAMING,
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
            val rules = allSelectors.joinToString("\n") { "$it { display: none !important; }" }
            val sandbox = """
                *:not(input):not(textarea):not([contenteditable="true"]) {
                  -webkit-touch-callout: none !important;
                  -webkit-user-select: none !important;
                  user-select: none !important;
                  -webkit-tap-highlight-color: transparent !important;
                }
                input, textarea, [contenteditable="true"] {
                  -webkit-user-select: auto !important;
                  user-select: auto !important;
                }
            """.trimIndent()
            return "$rules\n$sandbox"
        }

    companion object {
        val globalHideSelectors = listOf(
            "header",
            "#header",
            ".header",
            "footer",
            "#footer",
            ".footer",
            "[class*=\"banner\" i]",
            "[id*=\"banner\" i]",
            "[class*=\"popup\" i]",
            "[id*=\"popup\" i]",
            "[class*=\"modal\" i]",
            "[class*=\"chat\" i]",
            "[id*=\"chat\" i]",
            "[class*=\"cookie\" i]",
            "[id*=\"cookie\" i]",
            "[class*=\"ads\" i]",
            "[id*=\"ads\" i]",
            "[class*=\"advert\" i]"
        )

        fun extractDomain(rawUrl: String): String {
            return try {
                val clean = rawUrl.trim().lowercase()
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .split("/")[0]
                    .split("?")[0]
                    .removePrefix("www.")
                    .let { host ->
                        // If host has a mobile prefix e.g. "m.youtube.com", extract "youtube.com"
                        val parts = host.split(".")
                        if (parts.size >= 2) {
                            parts.takeLast(2).joinToString(".")
                        } else {
                            host
                        }
                    }
                clean
            } catch (e: Exception) {
                ""
            }
        }
    }
}
