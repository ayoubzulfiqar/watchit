package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.data.catalog.DefaultCatalog
import com.ayoubzulfiqar.watchit.data.parser.SiteJsonParser
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SiteRepository {

    companion object {
        private val customSites = mutableListOf<SiteConfig>()
        private val favoriteIds = mutableSetOf<String>()

        private val _sitesFlow = MutableStateFlow<List<SiteConfig>>(emptyList())
        val sitesFlow: StateFlow<List<SiteConfig>> = _sitesFlow.asStateFlow()

        init {
            refreshSites()
        }

        private fun refreshSites() {
            val all = (customSites + DefaultCatalog.sites).map { site ->
                site.copy(isFavorite = favoriteIds.contains(site.id))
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

    fun searchSites(query: String, category: SiteCategory = SiteCategory.ALL): List<SiteConfig> {
        val cleanQuery = query.trim().lowercase()
        return _sitesFlow.value.filter { site ->
            val matchesCategory = when (category) {
                SiteCategory.ALL -> true
                SiteCategory.CUSTOM -> site.isCustom
                else -> site.category == category
            }

            val matchesQuery = if (cleanQuery.isEmpty()) {
                true
            } else {
                site.name.lowercase().contains(cleanQuery) ||
                        site.domain.lowercase().contains(cleanQuery) ||
                        site.url.lowercase().contains(cleanQuery)
            }

            matchesCategory && matchesQuery
        }.sortedWith(
            compareByDescending<SiteConfig> { it.isFavorite }
                .thenBy { it.name.lowercase() }
        )
    }

    fun toggleFavorite(siteId: String) {
        if (favoriteIds.contains(siteId)) {
            favoriteIds.remove(siteId)
        } else {
            favoriteIds.add(siteId)
        }
        refreshSites()
    }

    fun addCustomSite(site: SiteConfig) {
        val cleanDomain = if (site.domain.isNotBlank()) site.domain else SiteConfig.extractDomain(site.url)
        val custom = site.copy(
            domain = cleanDomain,
            category = SiteCategory.CUSTOM,
            isCustom = true
        )
        customSites.removeAll { it.id == custom.id }
        customSites.add(0, custom)
        refreshSites()
    }

    fun deleteCustomSite(siteId: String) {
        customSites.removeAll { it.id == siteId }
        favoriteIds.remove(siteId)
        refreshSites()
    }

    fun clearAllCustomSites() {
        customSites.clear()
        favoriteIds.clear()
        refreshSites()
    }

    fun importJson(jsonString: String): Result<Int> {
        val result = SiteJsonParser.parseSites(jsonString)
        return result.map { parsedList ->
            var count = 0
            for (site in parsedList) {
                customSites.removeAll { it.id == site.id || it.url == site.url }
                customSites.add(site)
                count++
            }
            refreshSites()
            count
        }
    }

    fun exportJson(): String {
        return SiteJsonParser.serializeSites(getAllSites())
    }
}
