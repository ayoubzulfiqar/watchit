package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.data.catalog.DefaultCatalog
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.parser.SiteJsonParser
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Ordering options for the catalog grid. */
enum class SiteSortMode(val label: String) {
    FAVORITES_FIRST("Favorites first"),
    NAME("A → Z"),
    CATALOG_ORDER("Catalog order")
}

class SiteRepository {

    companion object {
        private const val KEY_CUSTOM_SITES = "watchit_custom_sites_catalog"
        private const val KEY_FAVORITES = "watchit_favorite_site_ids"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        private val lock = Any()
        private val customSites = mutableListOf<SiteConfig>()
        private val favoriteIds = mutableSetOf<String>()
        private var initialized = false

        private val _sitesFlow = MutableStateFlow<List<SiteConfig>>(emptyList())
        val sitesFlow: StateFlow<List<SiteConfig>> = _sitesFlow.asStateFlow()

        init {
            if (!initialized) {
                initialized = true
                loadPersistedData()
                refreshSites()
            }
        }

        fun loadPersistedData() {
            try {
                val savedSitesJson = PlatformStorage.loadString(KEY_CUSTOM_SITES)
                if (!savedSitesJson.isNullOrBlank()) {
                    val parsed = SiteJsonParser.parseSites(savedSitesJson).getOrNull()
                    if (parsed != null && parsed.isNotEmpty()) {
                        synchronized(lock) {
                            customSites.clear()
                            customSites.addAll(parsed)
                        }
                    }
                }
                val savedFavsJson = PlatformStorage.loadString(KEY_FAVORITES)
                if (!savedFavsJson.isNullOrBlank()) {
                    val favList = json.decodeFromString<List<String>>(savedFavsJson)
                    synchronized(lock) {
                        favoriteIds.clear()
                        favoriteIds.addAll(favList)
                    }
                }
            } catch (_: Exception) {
            }
            refreshSites()
        }

        private fun persistData() {
            try {
                val (sitesToSave, favsToSave) = synchronized(lock) {
                    Pair(customSites.toList(), favoriteIds.toList())
                }
                val serialized = SiteJsonParser.serializeSites(sitesToSave)
                PlatformStorage.saveString(KEY_CUSTOM_SITES, serialized)
                val serializedFavs = json.encodeToString(favsToSave)
                PlatformStorage.saveString(KEY_FAVORITES, serializedFavs)
            } catch (_: Exception) {
            }
        }

        private fun refreshSites() {
            synchronized(lock) {
                val all = (customSites + DefaultCatalog.sites).map { site ->
                    site.copy(isFavorite = favoriteIds.contains(site.id))
                }
                _sitesFlow.update { all }
            }
        }
    }

    val sitesFlow: StateFlow<List<SiteConfig>> = Companion.sitesFlow

    fun getAllSites(): List<SiteConfig> {
        return _sitesFlow.value
    }

    fun getSiteById(id: String): SiteConfig? {
        return _sitesFlow.value.find { it.id == id }
    }

    /** Finds a site whose homepage matches [url] (scheme, `www.` and trailing slash insensitive). */
    fun findSiteByUrl(url: String): SiteConfig? {
        val key = SiteConfig.normalizedUrlKey(url)
        if (key.isBlank()) return null
        return _sitesFlow.value.find { SiteConfig.normalizedUrlKey(it.url) == key }
    }

    /** Distinct category labels currently in the catalog, most common first (single pass). */
    fun getKnownCategories(): List<String> {
        val counts = LinkedHashMap<String, Pair<String, Int>>()
        for (site in _sitesFlow.value) {
            val cat = site.category.trim()
            if (cat.isBlank() || cat.equals(SiteCategory.ALL, ignoreCase = true)) continue
            val key = cat.lowercase()
            val existing = counts[key]
            counts[key] = if (existing == null) Pair(cat, 1) else Pair(existing.first, existing.second + 1)
        }
        return counts.values.sortedByDescending { it.second }.map { it.first }
    }

    fun searchSites(
        query: String,
        category: String = SiteCategory.ALL,
        sortMode: SiteSortMode = SiteSortMode.FAVORITES_FIRST
    ): List<SiteConfig> {
        val cleanQuery = query.trim().lowercase()
        val cleanCategory = category.trim()
        val filtered = _sitesFlow.value.filter { site ->
            val matchesCategory = when {
                cleanCategory.isEmpty() || cleanCategory.equals(SiteCategory.ALL, ignoreCase = true) -> true
                cleanCategory.equals(SiteCategory.CUSTOM, ignoreCase = true) -> site.isCustom || site.category.equals(SiteCategory.CUSTOM, ignoreCase = true)
                else -> site.category.equals(cleanCategory, ignoreCase = true) ||
                        SiteCategory.formatLabel(site.category).equals(cleanCategory, ignoreCase = true)
            }

            val matchesQuery = if (cleanQuery.isEmpty()) {
                true
            } else {
                site.name.lowercase().contains(cleanQuery) ||
                        site.domain.lowercase().contains(cleanQuery) ||
                        site.url.lowercase().contains(cleanQuery) ||
                        site.category.lowercase().contains(cleanQuery)
            }

            matchesCategory && matchesQuery
        }
        return when (sortMode) {
            SiteSortMode.FAVORITES_FIRST -> filtered.sortedWith(
                compareByDescending<SiteConfig> { it.isFavorite }.thenBy { it.name.lowercase() }
            )
            SiteSortMode.NAME -> filtered.sortedBy { it.name.lowercase() }
            SiteSortMode.CATALOG_ORDER -> filtered
        }
    }

    fun toggleFavorite(siteId: String) {
        synchronized(lock) {
            if (favoriteIds.contains(siteId)) {
                favoriteIds.remove(siteId)
            } else {
                favoriteIds.add(siteId)
            }
        }
        refreshSites()
        persistData()
    }

    fun addCustomSite(site: SiteConfig) {
        val cleanDomain = if (site.domain.isNotBlank()) site.domain else SiteConfig.extractDomain(site.url)
        val cleanCat = site.category.trim()
        val finalCategory = if (cleanCat.isNotBlank() && !cleanCat.equals(SiteCategory.ALL, ignoreCase = true)) cleanCat else SiteCategory.CUSTOM
        val custom = site.copy(
            domain = cleanDomain,
            category = finalCategory,
            isCustom = true
        )
        synchronized(lock) {
            customSites.removeAll { it.id == custom.id }
            customSites.add(0, custom)
            if (custom.isFavorite) favoriteIds.add(custom.id)
        }
        refreshSites()
        persistData()
    }

    /**
     * Replaces the site with id [originalId] by [updated] in place (keeps list position and
     * favorite flag even when the id changes because the URL changed).
     */
    fun updateCustomSite(originalId: String, updated: SiteConfig) {
        val cleanDomain = if (updated.domain.isNotBlank()) updated.domain else SiteConfig.extractDomain(updated.url)
        val cleanCat = updated.category.trim()
        val finalCategory = if (cleanCat.isNotBlank() && !cleanCat.equals(SiteCategory.ALL, ignoreCase = true)) cleanCat else SiteCategory.CUSTOM
        val custom = updated.copy(domain = cleanDomain, category = finalCategory, isCustom = true)
        synchronized(lock) {
            val wasFavorite = favoriteIds.remove(originalId)
            val idx = customSites.indexOfFirst { it.id == originalId }
            customSites.removeAll { it.id == custom.id && it.id != originalId }
            if (idx == -1) {
                customSites.add(0, custom)
            } else {
                customSites[idx] = custom
            }
            if (wasFavorite || custom.isFavorite) favoriteIds.add(custom.id)
        }
        refreshSites()
        persistData()
    }

    fun deleteCustomSite(siteId: String) {
        synchronized(lock) {
            customSites.removeAll { it.id == siteId }
            favoriteIds.remove(siteId)
        }
        refreshSites()
        persistData()
    }

    fun clearAllCustomSites() {
        synchronized(lock) {
            customSites.clear()
            favoriteIds.clear()
        }
        refreshSites()
        persistData()
    }

    /**
     * Imports a JSON catalog. Existing entries with the same id or (normalized) URL are replaced,
     * so re-syncing the same catalog never produces duplicates.
     */
    fun importJson(jsonString: String): Result<Int> {
        val result = SiteJsonParser.parseSites(jsonString)
        return result.map { parsedList ->
            var count = 0
            synchronized(lock) {
                // O(N + M): index existing sites by id and normalized URL, replace in place, append new ones.
                val merged = LinkedHashMap<String, SiteConfig>(customSites.size + parsedList.size)
                val idByUrlKey = HashMap<String, String>(customSites.size + parsedList.size)
                for (existing in customSites) {
                    merged[existing.id] = existing
                    idByUrlKey[SiteConfig.normalizedUrlKey(existing.url)] = existing.id
                }
                for (site in parsedList) {
                    val key = SiteConfig.normalizedUrlKey(site.url)
                    idByUrlKey[key]?.let { oldId ->
                        if (oldId != site.id) {
                            merged.remove(oldId)
                            if (favoriteIds.remove(oldId)) favoriteIds.add(site.id)
                        }
                    }
                    merged.remove(site.id)
                    merged[site.id] = site
                    idByUrlKey[key] = site.id
                    if (site.isFavorite) favoriteIds.add(site.id)
                    count++
                }
                customSites.clear()
                customSites.addAll(merged.values)
            }
            refreshSites()
            persistData()
            count
        }
    }

    fun exportJson(): String {
        return SiteJsonParser.serializeSites(getAllSites())
    }
}
