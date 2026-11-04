package com.ayoubzulfiqar.watchit.domain.shield

/**
 * Host-level shield database.
 *
 * Three layers are consulted, in this order of precedence:
 * 1. the user's allowlist (never blocked),
 * 2. the user's blocklist, the curated built-in suffix list, and the dynamically loaded
 *    filter lists (EasyList/AdGuard/hosts style, see `FilterListManager`),
 * 3. nothing matched: the host is neutral and the navigation / resource policy decides.
 */
object ShieldFilterList {

    /** Curated, always-on list of advertising, pop-under, push-spam, mining and tracking apex domains. */
    val blockedHostSuffixes: Set<String> = setOf(
        // Google / major ad exchanges
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "adnxs.com", "adsrvr.org", "rubiconproject.com", "pubmatic.com", "openx.net", "criteo.com", "criteo.net",
        "casalemedia.com", "indexww.com", "lijit.com", "sovrn.com", "bidswitch.net", "smartadserver.com",
        "33across.com", "sharethrough.com", "teads.tv", "yieldmo.com", "undertone.com", "conversantmedia.com",
        "contextweb.com", "districtm.io", "gumgum.com", "media.net", "amazon-adsystem.com", "adform.net",
        "adroll.com", "advertising.com", "adtechus.com", "atdmt.com", "serving-sys.com", "flashtalking.com",
        "sizmek.com", "innovid.com", "tremorhub.com", "spotxchange.com", "spotx.tv", "springserve.com",
        "beachfront.com", "yieldlab.net", "adblade.com", "adbutler.com", "adkernel.com", "adsafeprotected.com",
        // Native / content-recommendation widgets
        "taboola.com", "outbrain.com", "mgid.com", "revcontent.com", "adskeeper.com", "zergnet.com",
        "content-ad.net", "contentad.net",
        // Pop-under, redirect and "onclick" networks common on streaming sites
        "popads.net", "popcash.net", "popunder.net", "popmyads.com", "poptm.com", "propellerads.com",
        "propellerclick.com", "propu.sh", "onclickads.net", "onclkds.com", "onclickmax.com", "onclickperformance.com",
        "oclasrv.com", "oclaserver.com", "adsterra.com", "adsterratech.com", "exoclick.com", "exosrv.com",
        "exdynsrv.com", "realsrv.com", "trafficjunky.net", "trafficjunky.com", "juicyads.com", "tsyndicate.com",
        "hilltopads.com", "hilltopads.net", "monetag.com", "clickadu.com", "adcash.com", "adf.ly",
        "bidvertiser.com", "zeropark.com", "richpush.co", "evadav.com", "admaven.com", "ad-maven.com",
        "a-ads.com", "cpmstar.com", "trafficstars.com", "dtscout.com", "adnium.com", "plugrush.com",
        "ero-advertising.com", "adspyglass.com", "adtng.com", "tsyndicate.net", "mobtyb.com",
        "shopeeads.com", "clickaine.com", "clicksgear.com", "inpagepush.com", "pushground.com",
        "adsco.re", "adcolony.com", "mopub.com", "startapp.com", "appnext.com", "pubnative.net", "smaato.net",
        "inmobi.com", "applovin.com", "chartboost.com", "vungle.com", "ironsrc.com", "supersonicads.com",
        "tapjoy.com", "unityads.unity3d.com",
        // Push notification spam
        "onesignal.com", "pushengage.com", "pushcrew.com", "webpushr.com", "izooto.com", "pushnami.com",
        "truepush.com", "gravitec.net", "pushalert.co", "notix.io", "sendpulse.com", "pushwoosh.com",
        // Crypto mining
        "coinhive.com", "coin-hive.com", "cryptoloot.pro", "jsecoin.com", "minero.cc", "webminepool.com",
        "authedmine.com", "crypto-loot.com", "coinimp.com",
        // Analytics & session recording trackers that are safe to drop
        "google-analytics.com", "scorecardresearch.com", "quantserve.com", "hotjar.com", "mouseflow.com",
        "histats.com", "statcounter.com", "clicky.com", "luckyorange.com", "crazyegg.com", "fullstory.com",
        "mc.yandex.ru", "chartbeat.com", "chartbeat.net", "newrelic.com", "nr-data.net",
        "bugsnag.com", "amplitude.com", "mixpanel.com", "segment.io", "branch.io", "appsflyer.com", "adjust.com",
        "kochava.com", "singular.net", "tune.com", "inner-active.mobi", "yieldoptimizer.com"
    )

    @Volatile
    private var dynamicList: HostBlocklist = HostBlocklist.EMPTY

    @Volatile
    private var userBlockList: HostBlocklist = HostBlocklist.EMPTY

    @Volatile
    private var userAllowList: List<String> = emptyList()

    /** Number of hosts contributed by downloaded filter lists. */
    val dynamicEntryCount: Int
        get() = dynamicList.size

    val curatedEntryCount: Int
        get() = blockedHostSuffixes.size

    val userBlockCount: Int
        get() = userBlockList.size

    val userAllowCount: Int
        get() = userAllowList.size

    fun installDynamicList(list: HostBlocklist) {
        dynamicList = list
    }

    fun setUserRules(allow: Collection<String>, block: Collection<String>) {
        userAllowList = allow.mapNotNull { HostBlocklist.normalizeHost(it) }.distinct()
        userBlockList = HostBlocklist.fromDomains(block)
    }

    private fun suffixMatches(host: String, suffix: String): Boolean =
        host == suffix || host.endsWith(".$suffix")

    /** True when the user explicitly allowed [host] (or a parent domain). Overrides every block. */
    fun isAllowlisted(host: String): Boolean {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isBlank()) return false
        val allow = userAllowList
        if (allow.isEmpty()) return false
        for (suffix in allow) {
            if (suffixMatches(clean, suffix)) return true
        }
        return false
    }

    /** Which layer blocks [host], or null when it is not blocked. */
    fun blockSource(host: String): String? {
        if (host.isBlank()) return null
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isBlank()) return null
        if (isAllowlisted(clean)) return null
        if (userBlockList.matches(clean)) return "Custom rule"
        for (suffix in blockedHostSuffixes) {
            if (suffixMatches(clean, suffix)) return "Built-in list"
        }
        if (dynamicList.matches(clean)) return "Filter list"
        return null
    }

    /**
     * Returns true when [host] equals or is a subdomain of any blocked entry and is not allowlisted.
     */
    fun isBlockedHost(host: String): Boolean = blockSource(host) != null
}
