package com.ayoubzulfiqar.watchit.domain.shield

import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShieldPolicyTest {

    private val site = SiteConfig(
        id = "animex",
        name = "AnimeX",
        url = "https://animex.one",
        domain = "animex.one",
        safeCdnDomains = listOf("cdn.animex.one")
    )

    @Test
    fun filterListMatchesSuffixesOnly() {
        assertTrue(ShieldFilterList.isBlockedHost("popads.net"))
        assertTrue(ShieldFilterList.isBlockedHost("cdn.popads.net"))
        assertTrue(ShieldFilterList.isBlockedHost("www.doubleclick.net"))
        assertFalse(ShieldFilterList.isBlockedHost("notpopads.net"))
        assertFalse(ShieldFilterList.isBlockedHost("animex.one"))
        assertFalse(ShieldFilterList.isBlockedHost(""))
    }

    @Test
    fun navigationInsideSiteAndCdnsIsAlwaysAllowed() {
        assertTrue(ShieldPolicy.allowNavigation("animex.one", site, shieldEnabled = true, aggressive = true, hasUserGesture = false, isRedirect = false))
        assertTrue(ShieldPolicy.allowNavigation("cdn.animex.one", site, shieldEnabled = true, aggressive = true, hasUserGesture = false, isRedirect = false))
        assertTrue(ShieldPolicy.allowNavigation("kwik.cx", site, shieldEnabled = true, aggressive = true, hasUserGesture = false, isRedirect = false))
    }

    @Test
    fun aggressiveModeBlocksAllCrossOriginNavigation() {
        assertFalse(ShieldPolicy.allowNavigation("random-redirect.xyz", site, shieldEnabled = true, aggressive = true, hasUserGesture = true, isRedirect = false))
        assertFalse(ShieldPolicy.allowNavigation("random-redirect.xyz", site, shieldEnabled = true, aggressive = true, hasUserGesture = false, isRedirect = true))
    }

    @Test
    fun relaxedModeAllowsUserTapsAndRedirectsButNotSilentNavigation() {
        assertTrue(ShieldPolicy.allowNavigation("wikipedia.org", site, shieldEnabled = true, aggressive = false, hasUserGesture = true, isRedirect = false))
        assertTrue(ShieldPolicy.allowNavigation("wikipedia.org", site, shieldEnabled = true, aggressive = false, hasUserGesture = false, isRedirect = true))
        assertFalse(ShieldPolicy.allowNavigation("wikipedia.org", site, shieldEnabled = true, aggressive = false, hasUserGesture = false, isRedirect = false))
        // Ad networks are blocked even when the user tapped
        assertFalse(ShieldPolicy.allowNavigation("popads.net", site, shieldEnabled = true, aggressive = false, hasUserGesture = true, isRedirect = false))
    }

    @Test
    fun shieldOffAllowsEverything() {
        assertTrue(ShieldPolicy.allowNavigation("popads.net", site, shieldEnabled = false, aggressive = true, hasUserGesture = false, isRedirect = false))
        val unshieldedSite = site.copy(isAdBlockEnabled = false)
        assertTrue(ShieldPolicy.allowNavigation("popads.net", unshieldedSite, shieldEnabled = true, aggressive = true, hasUserGesture = false, isRedirect = false))
        assertTrue(ShieldPolicy.allowResource("doubleclick.net", site, shieldEnabled = false))
    }

    @Test
    fun popupPolicy() {
        assertFalse(ShieldPolicy.allowPopup("animex.one", site, shieldEnabled = true, aggressive = false, isUserGesture = false))
        assertTrue(ShieldPolicy.allowPopup("animex.one", site, shieldEnabled = true, aggressive = true, isUserGesture = true))
        assertFalse(ShieldPolicy.allowPopup("ads.example.net", site, shieldEnabled = true, aggressive = true, isUserGesture = true))
        assertTrue(ShieldPolicy.allowPopup("ads.example.net", site, shieldEnabled = true, aggressive = false, isUserGesture = true))
        assertFalse(ShieldPolicy.allowPopup("popads.net", site, shieldEnabled = true, aggressive = false, isUserGesture = true))
    }

    @Test
    fun resourcePolicyOnlyDropsFilterListHosts() {
        assertFalse(ShieldPolicy.allowResource("googlesyndication.com", site, shieldEnabled = true))
        assertTrue(ShieldPolicy.allowResource("images.unknown-cdn.io", site, shieldEnabled = true))
    }

    @Test
    fun siteDomainOnBlocklistIsStillTrusted() {
        ShieldFilterList.installDynamicList(HostBlocklist.fromDomains(listOf("animex.one", "cdn.animex.one")))
        try {
            assertEquals(ShieldPolicy.HostClass.TRUSTED, ShieldPolicy.classify("animex.one", site))
            assertEquals(ShieldPolicy.HostClass.TRUSTED, ShieldPolicy.classify("img.cdn.animex.one", site))
            assertTrue(ShieldPolicy.allowNavigation("animex.one", site, shieldEnabled = true, aggressive = true, hasUserGesture = false, isRedirect = false))
            assertTrue(ShieldPolicy.allowResource("cdn.animex.one", site, shieldEnabled = true, pathAndQuery = "/ads/player.js"))
        } finally {
            ShieldFilterList.installDynamicList(HostBlocklist.EMPTY)
        }
    }

    @Test
    fun blockListWinsOverGlobalSafeInfrastructure() {
        assertEquals(ShieldPolicy.HostClass.BLOCKED, ShieldPolicy.classify("adservice.google.com", site))
        assertEquals(ShieldPolicy.HostClass.SAFE_INFRA, ShieldPolicy.classify("www.google.com", site))
        assertFalse(ShieldPolicy.allowResource("adservice.google.com", site, shieldEnabled = true))
    }

    @Test
    fun thirdPartyAdPathsAreDroppedButSitePathsAreNot() {
        assertFalse(ShieldPolicy.allowResource("unknown-cdn.io", site, shieldEnabled = true, pathAndQuery = "/pagead/js/adsbygoogle.js"))
        assertFalse(ShieldPolicy.allowResource("unknown-cdn.io", site, shieldEnabled = true, pathAndQuery = "/ads/banner.html?x=1"))
        assertTrue(ShieldPolicy.allowResource("unknown-cdn.io", site, shieldEnabled = true, pathAndQuery = "/uploads/video.mp4"))
        assertTrue(ShieldPolicy.allowResource("animex.one", site, shieldEnabled = true, pathAndQuery = "/pagead/not-really.js"))
        assertTrue(ShieldPolicy.looksLikeAdPath("/popunder.js"))
        assertFalse(ShieldPolicy.looksLikeAdPath("/uploads/"))
    }

    @Test
    fun downloadPolicyBlocksSilentThirdPartyFiles() {
        assertTrue(ShieldPolicy.allowDownload("animex.one", site, shieldEnabled = true, hasUserGesture = false))
        assertTrue(ShieldPolicy.allowDownload("kwik.cx", site, shieldEnabled = true, hasUserGesture = false))
        assertTrue(ShieldPolicy.allowDownload("files.unknown.io", site, shieldEnabled = true, hasUserGesture = true))
        assertFalse(ShieldPolicy.allowDownload("files.unknown.io", site, shieldEnabled = true, hasUserGesture = false))
        assertFalse(ShieldPolicy.allowDownload("popads.net", site, shieldEnabled = true, hasUserGesture = true))
        assertTrue(ShieldPolicy.allowDownload("popads.net", site, shieldEnabled = false, hasUserGesture = false))
    }

    @Test
    fun userAllowlistUnblocksForNavigationAndResources() {
        ShieldFilterList.setUserRules(allow = listOf("popads.net"), block = listOf("evil.example.org"))
        try {
            assertEquals(ShieldPolicy.HostClass.TRUSTED, ShieldPolicy.classify("cdn.popads.net", site))
            assertTrue(ShieldPolicy.allowResource("cdn.popads.net", site, shieldEnabled = true))
            assertEquals(ShieldPolicy.HostClass.BLOCKED, ShieldPolicy.classify("evil.example.org", site))
        } finally {
            ShieldFilterList.setUserRules(emptyList(), emptyList())
        }
    }

    @Test
    fun declaredCdnCannotExemptBlockedHost() {
        ShieldFilterList.setUserRules(emptyList(), emptyList())
        try {
            val catalogSite = site.copy(safeCdnDomains = listOf("doubleclick.net", "cdn.animex.one"))
            assertEquals(ShieldPolicy.HostClass.BLOCKED, ShieldPolicy.classify("doubleclick.net", catalogSite))
            assertFalse(ShieldPolicy.allowResource("doubleclick.net", catalogSite, shieldEnabled = true))
            assertEquals(ShieldPolicy.HostClass.TRUSTED, ShieldPolicy.classify("cdn.animex.one", catalogSite))
            assertEquals(ShieldPolicy.HostClass.TRUSTED, ShieldPolicy.classify("animex.one", catalogSite))
        } finally {
            ShieldFilterList.setUserRules(emptyList(), emptyList())
        }
    }
}
