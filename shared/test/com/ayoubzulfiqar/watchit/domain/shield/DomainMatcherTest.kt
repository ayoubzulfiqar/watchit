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

        // Approved video download hosts & mirrors (e.g. for AnimeX)
        assertTrue(DomainMatcher.isHostAllowed("kwik.cx", site))
        assertTrue(DomainMatcher.isHostAllowed("cdn.kwik.cx", site))
        assertTrue(DomainMatcher.isHostAllowed("vault-01.uwucdn.top", site))
        assertTrue(DomainMatcher.isHostAllowed("mp4upload.com", site))
        assertTrue(DomainMatcher.isHostAllowed("gofile.io", site))

        // Malicious or unapproved third-party ad networks
        assertFalse(DomainMatcher.isHostAllowed("popads.net", site))
        assertFalse(DomainMatcher.isHostAllowed("adsterra.com", site))
        assertFalse(DomainMatcher.isHostAllowed("malicious-redirect.xyz", site))
        assertFalse(DomainMatcher.isHostAllowed("", site))
    }

    @Test
    fun testDownloadableUrlDetection() {
        assertTrue(DomainMatcher.isDownloadableUrl("https://animex.one/videos/episode_1.mp4"))
        assertTrue(DomainMatcher.isDownloadableUrl("https://kwik.cx/dl/file.mkv?token=12345"))
        assertTrue(DomainMatcher.isDownloadableUrl("https://storage.example.com/anime.zip#section"))
        assertTrue(DomainMatcher.isDownloadableUrl("https://site.com/clip.webm"))
        // Kwik / AnimePahe query-based and CDN URLs
        assertTrue(DomainMatcher.isDownloadableUrl("https://vault-01.uwucdn.top/mp4/01/12/22664c54020a4336a1f770e17277b7239fa0f47fed70eaec2fc4fba36b60b1eb?file=AnimePahe_Kimi_no_Na_wa._-_01_BD_720p_MTBB.mp4"))
        assertTrue(DomainMatcher.isDownloadableUrl("https://cdn.example.com/download?filename=video.mp4&token=abc"))

        assertFalse(DomainMatcher.isDownloadableUrl("https://animex.one/watch/ep1"))
        assertFalse(DomainMatcher.isDownloadableUrl("https://tiktok.com/@user"))
        assertFalse(DomainMatcher.isDownloadableUrl("https://animex.one/home.html"))
        assertFalse(DomainMatcher.isDownloadableUrl(""))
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
