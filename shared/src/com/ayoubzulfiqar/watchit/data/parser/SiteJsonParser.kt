package com.ayoubzulfiqar.watchit.data.parser

import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

object SiteJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val wrapperKeys = listOf("sites", "catalog", "data", "items", "websites", "entries")

    /**
     * Parses a catalog from a JSON array, a single site object, or a wrapper object
     * (`{"sites": [...]}`). Malformed entries inside an array are skipped instead of failing the
     * whole import; the import only fails when nothing usable could be read.
     */
    fun parseSites(jsonString: String): Result<List<SiteConfig>> {
        return runCatching {
            val trimmed = jsonString.trim().removePrefix("﻿")
            if (trimmed.isEmpty()) return@runCatching emptyList()

            val rootElement = try {
                json.parseToJsonElement(trimmed)
            } catch (e: Exception) {
                throw IllegalArgumentException("Invalid JSON: ${e.message?.lineSequence()?.firstOrNull() ?: "could not parse"}")
            }

            val elements: List<JsonElement> = when (rootElement) {
                is JsonArray -> rootElement.toList()
                is JsonObject -> {
                    val arrayCandidate = wrapperKeys.firstNotNullOfOrNull { key -> rootElement[key] as? JsonArray }
                    arrayCandidate?.toList() ?: listOf(rootElement)
                }
                else -> throw IllegalArgumentException("Expected JSON array [...] or JSON object {...}")
            }

            var skipped = 0
            val rawSites = elements.mapNotNull { element ->
                if (element !is JsonObject) {
                    skipped++
                    return@mapNotNull null
                }
                try {
                    json.decodeFromJsonElement<SiteConfig>(element)
                } catch (_: Exception) {
                    skipped++
                    null
                }
            }

            if (rawSites.isEmpty() && skipped > 0) {
                throw IllegalArgumentException("No valid site entries found ($skipped malformed entries skipped)")
            }

            rawSites.mapNotNull { raw -> normalize(raw) }
        }
    }

    private fun normalize(raw: SiteConfig): SiteConfig? {
        val trimmedUrl = raw.url.trim()
        if (trimmedUrl.isBlank()) return null

        val cleanUrl = if (trimmedUrl.startsWith("http://", ignoreCase = true) || trimmedUrl.startsWith("https://", ignoreCase = true)) {
            trimmedUrl
        } else {
            "https://$trimmedUrl"
        }
        val domain = if (raw.domain.isNotBlank()) raw.domain.trim().lowercase() else SiteConfig.extractDomain(cleanUrl)
        if (domain.isBlank()) return null
        val id = if (raw.id.isNotBlank()) raw.id.trim() else "custom_${cleanUrl.hashCode()}"

        val parsedCat = raw.category.trim()
        val finalCategory = if (parsedCat.isBlank() || parsedCat.equals(SiteCategory.ALL, ignoreCase = true)) {
            SiteCategory.CUSTOM
        } else {
            parsedCat
        }

        return raw.copy(
            id = id,
            name = raw.name.trim().ifBlank { domain },
            url = cleanUrl,
            domain = domain,
            category = finalCategory,
            hideSelectors = raw.hideSelectors.map { it.trim() }.filter { it.isNotBlank() },
            safeCdnDomains = raw.safeCdnDomains.map { it.trim().lowercase() }.filter { it.isNotBlank() },
            isCustom = true
        )
    }

    fun serializeSites(sites: List<SiteConfig>): String {
        return json.encodeToString(sites)
    }
}
