package com.ayoubzulfiqar.watchit.domain.shield

import com.ayoubzulfiqar.watchit.domain.model.SiteConfig

/**
 * Pure decision logic for the navigation / popup / resource / download shield so it can be unit
 * tested without a WebView.
 */
object ShieldPolicy {

    enum class HostClass {
        /** The site itself, its declared CDNs, or a host the user allowlisted. */
        TRUSTED,

        /** On a block list (user, curated or downloaded). */
        BLOCKED,

        /** Globally known-safe infrastructure (video CDNs, captcha providers, download hosts). */
        SAFE_INFRA,

        /** Unknown third party. */
        NEUTRAL
    }

    /**
     * Precedence: user allowlist, then the opened site, then block lists, then declared CDNs,
     * then known-safe infrastructure. A remote catalog cannot declare a blocked host as a CDN.
     */
    fun classify(host: String, site: SiteConfig): HostClass {
        if (host.isBlank()) return HostClass.NEUTRAL
        val clean = DomainMatcher.normalizeDomain(host)
        if (ShieldFilterList.isAllowlisted(clean)) return HostClass.TRUSTED
        if (DomainMatcher.isSiteHost(clean, site)) return HostClass.TRUSTED
        if (ShieldFilterList.isBlockedHost(clean)) return HostClass.BLOCKED
        if (DomainMatcher.isDeclaredCdn(clean, site)) return HostClass.TRUSTED
        if (DomainMatcher.isHostAllowed(clean, site)) return HostClass.SAFE_INFRA
        return HostClass.NEUTRAL
    }

    /** URL path fragments that are overwhelmingly ad delivery when served by an unknown third party. */
    private val thirdPartyAdPathMarkers = listOf(
        "/pagead/", "/adserver/", "/adsbygoogle", "/adframe", "/adsense/", "/popunder", "/pop-under", "/popads",
        "/prebid", "/advertising/", "/advertisement", "/ad-manager/", "/ads/", "/ads.js", "/advert.js", "/pop.js",
        "/popunder.js", "/adsbygoogle.js", "/banner-ad", "/ad_banner", "/adtag", "/openx/", "/vast?", "/vast/", "/vpaid"
    )

    fun looksLikeAdPath(pathAndQuery: String): Boolean {
        if (pathAndQuery.isBlank()) return false
        val lower = pathAndQuery.lowercase()
        return thirdPartyAdPathMarkers.any { lower.contains(it) }
    }

    /**
     * Decides whether a top-level navigation to [host] should be allowed.
     *
     * - Trusted hosts (site, its CDNs, allowlisted) are always allowed.
     * - Blocked hosts are never allowed while the shield is on.
     * - In aggressive mode every other cross-origin navigation is dropped (pop-unders, redirect chains).
     * - In relaxed mode cross-origin navigation is allowed when the user initiated it (tap) or it is a
     *   server redirect that followed a user action; silent script-driven navigations are still dropped.
     */
    fun allowNavigation(
        host: String,
        site: SiteConfig,
        shieldEnabled: Boolean,
        aggressive: Boolean,
        hasUserGesture: Boolean,
        isRedirect: Boolean
    ): Boolean {
        val effectiveShield = shieldEnabled && site.isAdBlockEnabled
        if (!effectiveShield) return true
        return when (classify(host, site)) {
            HostClass.TRUSTED, HostClass.SAFE_INFRA -> true
            HostClass.BLOCKED -> false
            HostClass.NEUTRAL -> if (aggressive) false else (hasUserGesture || isRedirect)
        }
    }

    /**
     * Decides whether a `window.open` popup targeting [host] may replace the current page.
     * Popups without a user gesture are always dropped while the shield is on.
     */
    fun allowPopup(
        host: String,
        site: SiteConfig,
        shieldEnabled: Boolean,
        aggressive: Boolean,
        isUserGesture: Boolean
    ): Boolean {
        val effectiveShield = shieldEnabled && site.isAdBlockEnabled
        if (!effectiveShield) return true
        if (!isUserGesture) return false
        return when (classify(host, site)) {
            HostClass.TRUSTED, HostClass.SAFE_INFRA -> true
            HostClass.BLOCKED -> false
            HostClass.NEUTRAL -> !aggressive
        }
    }

    /**
     * Resource requests (scripts, images, XHR, iframes). Blocked hosts are dropped; unknown third
     * parties are also dropped when the path is an obvious ad-delivery endpoint.
     */
    fun allowResource(host: String, site: SiteConfig, shieldEnabled: Boolean, pathAndQuery: String = ""): Boolean {
        val effectiveShield = shieldEnabled && site.isAdBlockEnabled
        if (!effectiveShield) return true
        return when (classify(host, site)) {
            HostClass.TRUSTED, HostClass.SAFE_INFRA -> true
            HostClass.BLOCKED -> false
            HostClass.NEUTRAL -> !looksLikeAdPath(pathAndQuery)
        }
    }

    /**
     * File downloads triggered by navigation. Silent third-party downloads (drive-by APKs) are
     * dropped; anything the user tapped, or that comes from the site / known download hosts, passes.
     */
    fun allowDownload(host: String, site: SiteConfig, shieldEnabled: Boolean, hasUserGesture: Boolean): Boolean {
        val effectiveShield = shieldEnabled && site.isAdBlockEnabled
        if (!effectiveShield) return true
        return when (classify(host, site)) {
            HostClass.TRUSTED, HostClass.SAFE_INFRA -> true
            HostClass.BLOCKED -> false
            HostClass.NEUTRAL -> hasUserGesture
        }
    }
}
