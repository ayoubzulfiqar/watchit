package com.ayoubzulfiqar.watchit.domain.shield

import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DomainMatcherTest {

    @Test
    fun testDomainExtraction() {
        assertEquals("youtube.com", SiteConfig.extractDomain("https://m.youtube.com/watch?v=123"))
        assertEquals("tiktok.com", SiteConfig.extractDomain("https://www.tiktok.com/@user"))
        assertEquals("animex.one", SiteConfig.extractDomain("https://animex.one/home"))
        assertEquals("crunchyroll.com", SiteConfig.extractDomain("http://crunchyroll.com/"))
    }

    @Test
    fun testHostAllowedWithSubdomainsAndCdns() {
        val site = SiteConfig(
            id = "animex",
            name = "AnimeX",
            url = "https://animex.one",
            domain = "animex.one",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.animex.one", "img.animex.one"),
            userAgentType = UserAgentType.MOBILE
        )

        // Exact domain & subdomains
        assertTrue(DomainMatcher.isHostAllowed("animex.one", site))
        assertTrue(DomainMatcher.isHostAllowed("www.animex.one", site))
        assertTrue(DomainMatcher.isHostAllowed("cdn.animex.one", site))
        assertTrue(DomainMatcher.isHostAllowed("sub.img.animex.one", site))

        // Global safe CDNs & verification infrastructure
        assertTrue(DomainMatcher.isHostAllowed("challenges.cloudflare.com", site))
        assertTrue(DomainMatcher.isHostAllowed("www.google.com", site))
        assertTrue(DomainMatcher.isHostAllowed("www.recaptcha.net", site))
        assertTrue(DomainMatcher.isHostAllowed("googlevideo.com", site))

        // Malicious or unapproved third-party ad networks
        assertFalse(DomainMatcher.isHostAllowed("popads.net", site))
        assertFalse(DomainMatcher.isHostAllowed("adsterra.com", site))
        assertFalse(DomainMatcher.isHostAllowed("malicious-redirect.xyz", site))
        assertFalse(DomainMatcher.isHostAllowed("", site))
    }

    @Test
    fun testFaviconUrlFallback() {
        val siteWithoutLogo = SiteConfig(
            id = "yt",
            name = "YouTube",
            url = "https://m.youtube.com",
            domain = "youtube.com"
        )
        assertEquals(
            "https://www.google.com/s2/favicons?domain=youtube.com&sz=128",
            siteWithoutLogo.effectiveFaviconUrl
        )

        val siteWithPngLogo = SiteConfig(
            id = "yt",
            name = "YouTube",
            url = "https://m.youtube.com",
            domain = "youtube.com",
            logoUrl = "https://youtube.com/logo.png"
        )
        assertEquals("https://youtube.com/logo.png", siteWithPngLogo.effectiveFaviconUrl)
    }
}
