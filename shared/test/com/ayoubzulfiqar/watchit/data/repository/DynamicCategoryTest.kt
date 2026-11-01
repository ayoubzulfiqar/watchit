package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.presentation.components.CategoryChipData
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DynamicCategoryTest {

    private lateinit var repository: SiteRepository

    @BeforeTest
    fun setup() {
        repository = SiteRepository()
        repository.clearAllCustomSites()
    }

    @Test
    fun testCategoryFormatLabel() {
        assertEquals("All Sites", SiteCategory.formatLabel("ALL"))
        assertEquals("All Sites", SiteCategory.formatLabel(""))
        assertEquals("Anime Streams", SiteCategory.formatLabel("ANIME"))
        assertEquals("Video & Social", SiteCategory.formatLabel("VIDEO_SOCIAL"))
        assertEquals("Streaming Portals", SiteCategory.formatLabel("STREAMING"))
        assertEquals("Custom Sites", SiteCategory.formatLabel("CUSTOM"))
        assertEquals("Korean Drama", SiteCategory.formatLabel("korean_drama"))
        assertEquals("Sports Live", SiteCategory.formatLabel("sports-live"))
        assertEquals("Tech News", SiteCategory.formatLabel("tech news"))
    }

    @Test
    fun testDynamicCategoryFilteringInRepository() {
        repository.addCustomSite(SiteConfig(id = "s1", name = "Site 1", url = "https://s1.org", category = "Manga"))
        repository.addCustomSite(SiteConfig(id = "s2", name = "Site 2", url = "https://s2.org", category = "manga"))
        repository.addCustomSite(SiteConfig(id = "s3", name = "Site 3", url = "https://s3.org", category = "Sports"))
        repository.addCustomSite(SiteConfig(id = "s4", name = "Site 4", url = "https://s4.org", category = "Gaming"))

        // ALL returns all 4
        assertEquals(4, repository.searchSites("", SiteCategory.ALL).size)

        // Case-insensitive matching for Manga returns 2
        val mangaSites = repository.searchSites("", "Manga")
        assertEquals(2, mangaSites.size)
        assertTrue(mangaSites.all { it.category.equals("manga", ignoreCase = true) })

        val sportsSites = repository.searchSites("", "sports")
        assertEquals(1, sportsSites.size)
        assertEquals("Site 3", sportsSites.first().name)
    }

    @Test
    fun testAggregationWith100PlusCategories() {
        val sites = mutableListOf<SiteConfig>()

        // 30 sites in "Anime"
        for (i in 1..30) {
            sites.add(SiteConfig(id = "anime_$i", name = "Anime $i", url = "https://anime$i.org", category = "Anime"))
        }
        // 20 sites in "Manga"
        for (i in 1..20) {
            sites.add(SiteConfig(id = "manga_$i", name = "Manga $i", url = "https://manga$i.org", category = "Manga"))
        }
        // 100 distinct categories with 1 site each
        for (i in 1..100) {
            sites.add(SiteConfig(id = "custom_cat_$i", name = "Site $i", url = "https://c$i.org", category = "Genre_$i"))
        }

        assertEquals(150, sites.size)

        // Aggregate categories single-pass: group by unified formatted label
        val categoryMap = LinkedHashMap<String, Pair<String, Int>>()
        for (site in sites) {
            val cat = site.category.trim()
            if (cat.isNotBlank() && !cat.equals(SiteCategory.ALL, ignoreCase = true)) {
                val formattedLabel = SiteCategory.formatLabel(cat)
                val normalized = formattedLabel.lowercase()
                val existing = categoryMap[normalized]
                if (existing == null) {
                    categoryMap[normalized] = Pair(formattedLabel, 1)
                } else {
                    categoryMap[normalized] = Pair(existing.first, existing.second + 1)
                }
            }
        }

        val discovered = categoryMap.values.map { (catLabel, count) ->
            CategoryChipData(
                id = catLabel,
                label = catLabel,
                count = count
            )
        }.sortedWith(
            compareByDescending<CategoryChipData> { it.count }
                .thenBy { it.label }
        )

        // Total categories: 102 (Anime, Manga, + 100 Genre_X)
        assertEquals(102, discovered.size)

        // Top categories by count
        assertEquals("Anime Streams", discovered[0].label)
        assertEquals(30, discovered[0].count)

        assertEquals("Manga", discovered[1].label)
        assertEquals(20, discovered[1].count)

        // Remaining 100 all have count 1
        assertTrue(discovered.drop(2).all { it.count == 1 })
    }

    @Test
    fun testMergeVariantCategoryRepresentations() {
        repository.addCustomSite(SiteConfig(id = "a1", name = "A1", url = "https://a1.org", category = "ANIME"))
        repository.addCustomSite(SiteConfig(id = "a2", name = "A2", url = "https://a2.org", category = "Anime Streams"))
        repository.addCustomSite(SiteConfig(id = "a3", name = "A3", url = "https://a3.org", category = "anime"))

        // Search with "Anime Streams" finds all 3
        val found = repository.searchSites("", "Anime Streams")
        assertEquals(3, found.size)
    }
}
