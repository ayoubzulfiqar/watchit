package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SiteRepositoryPersistenceTest {

    private val repository = SiteRepository()

    @BeforeTest
    fun setUp() {
        repository.clearAllCustomSites()
    }

    @Test
    fun testImportAndPersistenceAcrossReload() {
        val json1 = """
            [
              {
                "name": "Site One",
                "url": "https://site-one.com"
              }
            ]
        """.trimIndent()

        val importRes = repository.importJson(json1)
        assertTrue(importRes.isSuccess)
        assertEquals(1, importRes.getOrNull())
        assertEquals(1, repository.getAllSites().size)

        // Simulate new app process by reloading persisted data
        SiteRepository.loadPersistedData()
        val allSites = repository.getAllSites()
        assertEquals(1, allSites.size)
        assertEquals("Site One", allSites[0].name)
        assertEquals("https://site-one.com", allSites[0].url)
    }

    @Test
    fun testMultipleJsonImportsAccumulateWithoutOverwriting() {
        val json1 = """
            [
              { "name": "Site 1", "url": "https://site1.com" },
              { "name": "Site 2", "url": "https://site2.com" }
            ]
        """.trimIndent()

        val json2 = """
            [
              { "name": "Site 3", "url": "https://site3.com" },
              { "name": "Site 4", "url": "https://site4.com" }
            ]
        """.trimIndent()

        repository.importJson(json1)
        repository.importJson(json2)

        assertEquals(4, repository.getAllSites().size)

        // Simulate app restart
        SiteRepository.loadPersistedData()
        val sites = repository.getAllSites()
        assertEquals(4, sites.size)
        val names = sites.map { it.name }.toSet()
        assertTrue(names.contains("Site 1"))
        assertTrue(names.contains("Site 2"))
        assertTrue(names.contains("Site 3"))
        assertTrue(names.contains("Site 4"))
    }

    @Test
    fun testFavoriteTogglePersistsAcrossReload() {
        val site = SiteConfig(
            id = "test_fav_site",
            name = "Fav Site",
            url = "https://fav.com"
        )
        repository.addCustomSite(site)
        repository.toggleFavorite("test_fav_site")

        val stored = repository.getSiteById("test_fav_site")
        assertTrue(stored?.isFavorite == true)

        // Reload from storage
        SiteRepository.loadPersistedData()
        val reloaded = repository.getSiteById("test_fav_site")
        assertTrue(reloaded?.isFavorite == true)
    }

    @Test
    fun testFavoriteSurvivesUrlKeyResyncWithNewId() {
        repository.addCustomSite(
            SiteConfig(id = "old_id", name = "Old Site", url = "https://example.com/watch")
        )
        repository.toggleFavorite("old_id")
        assertTrue(repository.getSiteById("old_id")?.isFavorite == true)

        val resynced = """
            [{"id":"new_id","name":"New Site","url":"https://www.example.com/watch/"}]
        """.trimIndent()
        assertEquals(1, repository.importJson(resynced).getOrNull())

        assertEquals(null, repository.getSiteById("old_id"))
        val migrated = repository.getSiteById("new_id")
        assertEquals("New Site", migrated?.name)
        assertTrue(migrated?.isFavorite == true)
    }

    @Test
    fun testNewInstanceKeepsInMemoryStateInsteadOfStaleDisk() {
        repository.addCustomSite(
            SiteConfig(id = "live_site", name = "Live Site", url = "https://live.example.com")
        )
        PlatformStorage.saveString(
            "watchit_custom_sites_catalog",
            """[{"id":"stale_site","name":"Stale Site","url":"https://stale.example.com"}]"""
        )

        val second = SiteRepository()
        assertEquals("Live Site", second.getSiteById("live_site")?.name)
        assertEquals(null, second.getSiteById("stale_site"))

        repository.clearAllCustomSites()
    }

    @Test
    fun testHistoryMaxCapacityAndPersistence() {
        val historyRepo = HistoryRepository()
        historyRepo.clearAll()

        for (i in 1..350) {
            historyRepo.recordWatch(
                siteId = "site_$i",
                siteName = "Site $i",
                title = "Video $i",
                url = "https://example.com/watch/$i",
                faviconUrl = ""
            )
        }

        val historyList = historyRepo.historyFlow.value
        // Must be capped at 300 to protect device memory and storage
        assertEquals(300, historyList.size)
        assertEquals("Video 350", historyList.first().videoTitle)

        // Reload persisted data
        HistoryRepository.loadPersistedHistory()
        val reloadedList = historyRepo.historyFlow.value
        assertEquals(300, reloadedList.size)
        assertEquals("Video 350", reloadedList.first().videoTitle)
    }

    @Test
    fun testLargeCatalogImportIsFast() {
        val total = 1500
        val sb = StringBuilder("[")
        for (i in 1..total) {
            if (i > 1) sb.append(',')
            sb.append("""{"name":"Site $i","url":"https://site$i.example.org","category":"Cat ${i % 40}"}""")
        }
        sb.append("]")
        val json = sb.toString()

        val start = kotlin.time.TimeSource.Monotonic.markNow()
        assertEquals(total, repository.importJson(json).getOrNull())
        // Re-import must replace, not duplicate
        assertEquals(total, repository.importJson(json).getOrNull())
        val elapsedMs = start.elapsedNow().inWholeMilliseconds
        assertEquals(total, repository.getAllSites().size)
        assertTrue(elapsedMs < 5_000, "two imports of $total sites took ${elapsedMs}ms")

        assertEquals(40, repository.getKnownCategories().size)
        assertEquals(total, repository.searchSites("", sortMode = SiteSortMode.CATALOG_ORDER).size)
        assertEquals("Site 1", repository.searchSites("", sortMode = SiteSortMode.CATALOG_ORDER).first().name)
        assertEquals(1, repository.searchSites("site1500").size)
    }
}
