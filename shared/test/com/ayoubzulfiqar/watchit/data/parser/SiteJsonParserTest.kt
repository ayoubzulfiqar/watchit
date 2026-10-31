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
}
