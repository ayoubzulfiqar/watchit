package com.ayoubzulfiqar.watchit.data.parser

import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SiteJsonParserTest {

    @Test
    fun testParseValidJsonArray() {
        val json = """
            [
              {
                "id": "site_1",
                "name": "Custom Video",
                "url": "https://video.example.com",
                "domain": "video.example.com",
                "category": "VIDEO_SOCIAL",
                "safeCdnDomains": ["cdn1.example.com", "cdn2.example.com"],
                "hideSelectors": [".ad-banner"],
                "isAdBlockEnabled": true,
                "userAgentType": "MOBILE",
                "isFavorite": true
              },
              {
                "id": "site_2",
                "name": "Custom Anime",
                "url": "https://anime.example.org",
                "domain": "anime.example.org",
                "category": "ANIME",
                "isFavorite": false
              }
            ]
        """.trimIndent()

        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(2, sites.size)

        val first = sites[0]
        assertEquals("site_1", first.id)
        assertEquals("Custom Video", first.name)
        assertEquals("https://video.example.com", first.url)
        assertEquals("video.example.com", first.domain)
        assertEquals(SiteCategory.VIDEO_SOCIAL, first.category)
        assertEquals(listOf("cdn1.example.com", "cdn2.example.com"), first.safeCdnDomains)
        assertEquals(listOf(".ad-banner"), first.hideSelectors)
        assertTrue(first.isAdBlockEnabled)
        assertEquals(UserAgentType.MOBILE, first.userAgentType)
        assertTrue(first.isFavorite)
        assertTrue(first.isCustom)

        val second = sites[1]
        assertEquals("site_2", second.id)
        assertEquals("Custom Anime", second.name)
        assertEquals(SiteCategory.ANIME, second.category)
        assertFalse(second.isFavorite)
        assertTrue(second.isCustom)
    }

    @Test
    fun testParseSingleJsonObject() {
        val json = """
            {
              "name": "Standalone Portal",
              "url": "https://stream.example.net"
            }
        """.trimIndent()

        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(1, sites.size)
        assertEquals("Standalone Portal", sites[0].name)
        assertEquals("https://stream.example.net", sites[0].url)
        assertEquals("example.net", sites[0].domain)
        assertTrue(sites[0].isCustom)
    }

    @Test
    fun testParseMinimalJsonWithDefaults() {
        val json = """
            [
              {
                "name": "Bare Bones",
                "url": "example.org"
              }
            ]
        """.trimIndent()

        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        val site = result.getOrThrow().first()
        assertEquals("Bare Bones", site.name)
        assertEquals("https://example.org", site.url)
        assertEquals("example.org", site.domain)
        assertTrue(site.id.isNotBlank())
        assertEquals(SiteCategory.CUSTOM, site.category)
        assertTrue(site.isCustom)
    }

    @Test
    fun testParseWithUnknownFields() {
        val json = """
            [
              {
                "name": "Extra Fields",
                "url": "https://extra.com",
                "unrecognized_field": "some data",
                "rating": 5
              }
            ]
        """.trimIndent()

        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        assertEquals("Extra Fields", result.getOrThrow().first().name)
    }

    @Test
    fun testParseInvalidJson() {
        val malformedJson = "{ invalid json content... [}"
        val result = SiteJsonParser.parseSites(malformedJson)
        assertTrue(result.isFailure)
    }

    @Test
    fun testSerializeAndRoundTrip() {
        val original = listOf(
            SiteConfig(
                id = "roundtrip_1",
                name = "RT Site",
                url = "https://roundtrip.io",
                domain = "roundtrip.io",
                category = SiteCategory.CUSTOM,
                safeCdnDomains = listOf("cdn.roundtrip.io"),
                isCustom = true,
                isFavorite = true
            )
        )

        val serialized = SiteJsonParser.serializeSites(original)
        assertTrue(serialized.contains("RT Site"))
        assertTrue(serialized.contains("https://roundtrip.io"))

        val roundTripResult = SiteJsonParser.parseSites(serialized)
        assertTrue(roundTripResult.isSuccess)
        val restored = roundTripResult.getOrThrow().first()
        assertEquals("roundtrip_1", restored.id)
        assertEquals("RT Site", restored.name)
        assertEquals("https://roundtrip.io", restored.url)
        assertEquals("roundtrip.io", restored.domain)
        assertTrue(restored.isFavorite)
        assertTrue(restored.isCustom)
    }

    @Test
    fun testDynamicArbitraryCategoriesFromJson() {
        val json = """
            [
              {"name": "Manga Dex", "url": "https://mangadex.org", "category": "Manga"},
              {"name": "Drama Wave", "url": "https://dramawave.tv", "category": "Korean Drama"},
              {"name": "ESPN Stream", "url": "https://espn.com", "category": "Sports Live"},
              {"name": "Indie Games", "url": "https://itch.io", "category": "Gaming"}
            ]
        """.trimIndent()

        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(4, sites.size)

        assertEquals("Manga", sites[0].category)
        assertEquals("Korean Drama", sites[1].category)
        assertEquals("Sports Live", sites[2].category)
        assertEquals("Gaming", sites[3].category)
    }

    @Test
    fun test100PlusUniqueCategoriesScale() {
        val totalCategories = 150
        val jsonBuilder = StringBuilder("[")
        for (i in 1..totalCategories) {
            if (i > 1) jsonBuilder.append(",")
            jsonBuilder.append("""{"name":"Site $i","url":"https://site$i.org","category":"Category_$i"}""")
        }
        jsonBuilder.append("]")

        val result = SiteJsonParser.parseSites(jsonBuilder.toString())
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(150, sites.size)

        val uniqueCategories = sites.map { it.category }.distinct()
        assertEquals(150, uniqueCategories.size)
        assertEquals("Category_1", sites.first().category)
        assertEquals("Category_150", sites.last().category)
    }

    @Test
    fun testParseWrappedSitesCatalogObject() {
        val wrappedJson = """
            {
              "version": 2,
              "exportTimestamp": 1730444000000,
              "sites": [
                {
                  "name": "Wrapped Site A",
                  "url": "https://wrap-a.com",
                  "category": "Anime"
                },
                {
                  "name": "Wrapped Site B",
                  "url": "https://wrap-b.com",
                  "category": "Tech News"
                }
              ]
            }
        """.trimIndent()

        val result = SiteJsonParser.parseSites(wrappedJson)
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(2, sites.size)
        assertEquals("Wrapped Site A", sites[0].name)
        assertEquals("https://wrap-a.com", sites[0].url)
        assertEquals("Anime", sites[0].category)
        assertEquals("Wrapped Site B", sites[1].name)
    }

    @Test
    fun testParseWrappedCatalogKey() {
        val wrappedJson = """
            {
              "catalog": [
                {
                  "name": "Catalog Site",
                  "url": "https://catalog.org"
                }
              ]
            }
        """.trimIndent()

        val result = SiteJsonParser.parseSites(wrappedJson)
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(1, sites.size)
        assertEquals("Catalog Site", sites[0].name)
    }

    @Test
    fun testParseWrappedDataKey() {
        val wrappedJson = """
            {
              "data": [
                {
                  "name": "Data Site",
                  "url": "https://data.tv"
                }
              ]
            }
        """.trimIndent()

        val result = SiteJsonParser.parseSites(wrappedJson)
        assertTrue(result.isSuccess)
        val sites = result.getOrThrow()
        assertEquals(1, sites.size)
        assertEquals("Data Site", sites[0].name)
    }

    @Test
    fun testMalformedEntriesAreSkippedNotFatal() {
        val json = """
            [
              {"name": "Good", "url": "https://good.example"},
              {"name": "Bad category type", "url": "https://bad.example", "hideSelectors": "not-a-list"},
              "just a string",
              {"name": "No url at all"},
              {"name": "Also Good", "url": "also-good.example"}
            ]
        """.trimIndent()
        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        val names = result.getOrThrow().map { it.name }
        assertEquals(listOf("Good", "Also Good"), names)
    }

    @Test
    fun testAllEntriesMalformedIsAnError() {
        val result = SiteJsonParser.parseSites("""[1, 2, "x"]""")
        assertTrue(result.isFailure)
    }

    @Test
    fun testBomAndWebsitesWrapperKey() {
        val json = "\uFEFF" + """{"websites": [{"name": "W", "url": "https://w.example"}]}"""
        val result = SiteJsonParser.parseSites(json)
        assertTrue(result.isSuccess)
        assertEquals("W", result.getOrThrow().single().name)
    }
}
