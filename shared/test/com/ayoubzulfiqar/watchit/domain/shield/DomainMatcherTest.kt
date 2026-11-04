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
        // Multi-label public suffixes, ports, credentials, fragments and IPs
        assertEquals("bbc.co.uk", SiteConfig.extractDomain("https://www.bbc.co.uk/iplayer"))
        assertEquals("abc.net.au", SiteConfig.extractDomain("https://iview.abc.net.au/"))
        assertEquals("example.com", SiteConfig.extractDomain("https://user:pw@video.example.com:8443/path#frag"))
        assertEquals("192.168.1.10", SiteConfig.extractDomain("http://192.168.1.10:8080/stream"))
        assertEquals("localhost", SiteConfig.extractDomain("localhost:3000"))
        assertEquals("", SiteConfig.extractDomain("   "))
    }

    @Test
    fun testNormalizedUrlKey() {
        assertEquals(SiteConfig.normalizedUrlKey("https://Example.com/"), SiteConfig.normalizedUrlKey("http://www.example.com"))
        assertEquals("example.com/watch", SiteConfig.normalizedUrlKey("https://example.com/watch/#top"))
    }

    @Test
    fun testPercentDecoding() {
        assertEquals("My Video Ep 1.mp4", DomainMatcher.decodePercentEncoding("My%20Video+Ep%201.mp4"))
        assertEquals("日本.mp4", DomainMatcher.decodePercentEncoding("%E6%97%A5%E6%9C%AC.mp4"))
        assertEquals("100%zz", DomainMatcher.decodePercentEncoding("100%zz"))
        assertEquals("plain.mkv", DomainMatcher.decodePercentEncoding("plain.mkv"))
        assertEquals("AnimePahe Kimi no Na wa 01.mp4", DomainMatcher.extractFileNameFromUrl("https://cdn/x?file=AnimePahe%20Kimi%20no%20Na%20wa%2001.mp4"))
    }

    @Test
    fun testMediaMimeDetection() {
        assertEquals("application/x-mpegURL", DomainMatcher.mediaMimeTypeForUrl("https://cdn.example.com/live/index.m3u8?token=1"))
        assertEquals("application/dash+xml", DomainMatcher.mediaMimeTypeForUrl("https://cdn.example.com/manifest.mpd"))
        assertEquals("video/mp4", DomainMatcher.mediaMimeTypeForUrl("https://cdn.example.com/a.MP4"))
        assertEquals(null, DomainMatcher.mediaMimeTypeForUrl("https://cdn.example.com/seg-001.ts"))
        assertEquals(null, DomainMatcher.mediaMimeTypeForUrl("https://cdn.example.com/page.html"))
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
