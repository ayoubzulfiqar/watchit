package com.ayoubzulfiqar.watchit.data.parser

import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SiteJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun parseSites(jsonString: String): Result<List<SiteConfig>> {
        return runCatching {
            val trimmed = jsonString.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()

            val rawSites: List<SiteConfig> = when {
                trimmed.startsWith("[") -> json.decodeFromString<List<SiteConfig>>(trimmed)
                trimmed.startsWith("{") -> listOf(json.decodeFromString<SiteConfig>(trimmed))
                else -> throw IllegalArgumentException("Expected JSON array [...] or JSON object {...}")
            }

            rawSites.map { raw ->
                val trimmedUrl = raw.url.trim()
                val cleanUrl = if (trimmedUrl.startsWith("http://", ignoreCase = true) || trimmedUrl.startsWith("https://", ignoreCase = true)) {
                    trimmedUrl
                } else {
                    "https://$trimmedUrl"
                }
                val domain = if (raw.domain.isNotBlank()) raw.domain else SiteConfig.extractDomain(cleanUrl)
                val id = if (raw.id.isNotBlank()) raw.id else "custom_${cleanUrl.hashCode()}"

                val parsedCat = raw.category.trim()
                val finalCategory = if (parsedCat.isBlank() || parsedCat.equals(SiteCategory.ALL, ignoreCase = true)) {
                    SiteCategory.CUSTOM
                } else {
                    parsedCat
                }

                raw.copy(
                    id = id,
                    name = raw.name.ifBlank { domain },
                    url = cleanUrl,
                    domain = domain,
                    category = finalCategory,
                    isCustom = true
                )
            }
        }
    }

    fun serializeSites(sites: List<SiteConfig>): String {
        return json.encodeToString(sites)
    }
}
