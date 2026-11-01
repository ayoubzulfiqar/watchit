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

        private val _sitesFlow = MutableStateFlow<List<SiteConfig>>(emptyList())
        val sitesFlow: StateFlow<List<SiteConfig>> = _sitesFlow.asStateFlow()

        init {
            loadPersistedData()
            refreshSites()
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
            } catch (_: Exception) {}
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
            } catch (_: Exception) {}
        }

        private fun refreshSites() {
            val all = synchronized(lock) {
                (customSites + DefaultCatalog.sites).map { site ->
                    site.copy(isFavorite = favoriteIds.contains(site.id))
                }
            }
            _sitesFlow.update { all }
        }
    }

    val sitesFlow: StateFlow<List<SiteConfig>> = Companion.sitesFlow

    fun getAllSites(): List<SiteConfig> {
        return _sitesFlow.value
    }

    fun getSiteById(id: String): SiteConfig? {
        return _sitesFlow.value.find { it.id == id }
    }

    fun searchSites(query: String, category: String = SiteCategory.ALL): List<SiteConfig> {
        val cleanQuery = query.trim().lowercase()
        val cleanCategory = category.trim()
        return _sitesFlow.value.filter { site ->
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
        }.sortedWith(
            compareByDescending<SiteConfig> { it.isFavorite }
                .thenBy { it.name.lowercase() }
        )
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

    fun importJson(jsonString: String): Result<Int> {
        val result = SiteJsonParser.parseSites(jsonString)
        return result.map { parsedList ->
            var count = 0
            synchronized(lock) {
                for (site in parsedList) {
                    customSites.removeAll { it.id == site.id || it.url == site.url }
                    customSites.add(site)
                    count++
                }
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
