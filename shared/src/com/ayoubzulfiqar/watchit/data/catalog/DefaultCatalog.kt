package com.ayoubzulfiqar.watchit.data.catalog

import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType

object DefaultCatalog {

    val sites: List<SiteConfig> = listOf(
        // ── Public Video & Social Giants ──
        SiteConfig(
            id = "youtube",
            name = "YouTube",
            url = "https://m.youtube.com",
            domain = "youtube.com",
            category = SiteCategory.VIDEO_SOCIAL,
            safeCdnDomains = listOf("googlevideo.com", "ytimg.com", "youtube.com", "ggpht.com"),
            hideSelectors = listOf(".ytm-promoted-video-renderer", ".ad-container", "ytm-companion-ad-renderer"),
            userAgentType = UserAgentType.MOBILE,
            isFavorite = true
        ),
        SiteConfig(
            id = "tiktok",
            name = "TikTok",
            url = "https://www.tiktok.com",
            domain = "tiktok.com",
            category = SiteCategory.VIDEO_SOCIAL,
            safeCdnDomains = listOf("tiktokcdn.com", "tiktokv.com", "byteoversea.com", "ibytedtos.com"),
            hideSelectors = listOf(".banner-ad", ".download-prompt", ".login-modal"),
            userAgentType = UserAgentType.MOBILE,
            isFavorite = true
        ),
        SiteConfig(
            id = "twitch",
            name = "Twitch",
            url = "https://m.twitch.tv",
            domain = "twitch.tv",
            category = SiteCategory.VIDEO_SOCIAL,
            safeCdnDomains = listOf("ttvnw.net", "jtvnw.net", "twitch.tv"),
            hideSelectors = listOf(".tw-ad", ".interstitial"),
            userAgentType = UserAgentType.MOBILE,
            isFavorite = true
        ),
        SiteConfig(
            id = "vimeo",
            name = "Vimeo",
            url = "https://vimeo.com/watch",
            domain = "vimeo.com",
            category = SiteCategory.VIDEO_SOCIAL,
            safeCdnDomains = listOf("vimeocdn.com", "akamaized.net"),
            hideSelectors = listOf(".ad_unit", ".banner_ad"),
            userAgentType = UserAgentType.MOBILE
        ),
        SiteConfig(
            id = "dailymotion",
            name = "Dailymotion",
            url = "https://www.dailymotion.com",
            domain = "dailymotion.com",
            category = SiteCategory.VIDEO_SOCIAL,
            safeCdnDomains = listOf("dmcdn.net", "dailymotion.com"),
            hideSelectors = listOf(".ad-placeholder", ".sticky-banner"),
            userAgentType = UserAgentType.MOBILE
        ),

        // ── Top Anime Streaming Platforms ──
        SiteConfig(
            id = "animex",
            name = "AnimeX",
            url = "https://animex.one/home",
            domain = "animex.one",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.animex.one", "img.animex.one"),
            hideSelectors = listOf("header", ".site-header", "footer", ".site-footer", ".home-popup", ".promo-banner"),
            isFavorite = true
        ),
        SiteConfig(
            id = "hianime",
            name = "HiAnime",
            url = "https://hianime.to/home",
            domain = "hianime.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("megacloud.tv", "rapid-cloud.co", "streamtape.com"),
            hideSelectors = listOf(".sidebar-ads", ".popup", ".banner", ".bottom-player-ad"),
            isFavorite = true
        ),
        SiteConfig(
            id = "aniwave",
            name = "AniWave",
            url = "https://aniwaves.ru/",
            domain = "aniwaves.ru",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("video.aniwave.com.se", "cdn.aniwave.com.se"),
            hideSelectors = listOf("header", ".header", "footer", ".footer", ".ad-banner", ".popup", ".chat-box"),
            isFavorite = true
        ),
        SiteConfig(
            id = "animepahe",
            name = "AnimePahe",
            url = "https://animepahe.pw/",
            domain = "animepahe.pw",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.animepahe.pw", "img.animepahe.pw", "s4.animepahe.pw", "kwik.cx"),
            hideSelectors = listOf(".header", "#header", ".footer", "#footer", ".navbar", ".ads", ".popup")
        ),
        SiteConfig(
            id = "animeparadise",
            name = "AnimeParadise",
            url = "https://www.animeparadise.moe/",
            domain = "animeparadise.moe",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.animeparadise.moe", "static.animeparadise.moe"),
            hideSelectors = listOf("nav", ".navbar", ".site-footer", ".ads-section", ".newsletter-modal")
        ),
        SiteConfig(
            id = "anihq",
            name = "AniHQ",
            url = "https://anihq.cc/home/",
            domain = "anihq.cc",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("vid.anihq.cc", "cdn.anihq.cc"),
            hideSelectors = listOf(".top-bar", ".header-wrap", ".footer-wrap", ".sidebar-ads", "#live-chat")
        ),
        SiteConfig(
            id = "animeya",
            name = "Animeya",
            url = "https://animeya.cc/home",
            domain = "animeya.cc",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("media.animeya.cc", "edge.animeya.cc"),
            hideSelectors = listOf("header", ".main-header", "footer", ".main-footer", ".ad-container", ".chat-dock")
        ),
        SiteConfig(
            id = "animekizz",
            name = "AnimeKizz",
            url = "https://animekizz.live/",
            domain = "animekizz.live",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("stream.animekizz.live", "cdn.animekizz.live"),
            hideSelectors = listOf(".site-nav", ".site-foot", ".popunder", ".banner-ad", ".modal")
        ),
        SiteConfig(
            id = "reanime",
            name = "ReAnime",
            url = "https://reanime.to/home",
            domain = "reanime.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.reanime.to", "img.reanime.to", "stream.reanime.to"),
            hideSelectors = listOf("header", ".site-header", "footer", ".site-footer", ".promo-banner")
        ),
        SiteConfig(
            id = "animesalt",
            name = "AnimeSalt",
            url = "https://animesalt.link/",
            domain = "animesalt.link",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.animesalt.link", "static.animesalt.link"),
            hideSelectors = listOf("header", ".site-header", "footer", ".site-footer", ".popup", ".modal")
        ),
        SiteConfig(
            id = "anichi",
            name = "AniChi",
            url = "https://anichi.to/",
            domain = "anichi.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.anichi.to", "static.anichi.to"),
            hideSelectors = listOf("header", ".header", "footer", ".footer", ".popup-overlay", ".modal")
        ),
        SiteConfig(
            id = "anikage",
            name = "AniKage",
            url = "https://anikage.cc/",
            domain = "anikage.cc",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.anikage.cc", "stream.anikage.cc"),
            hideSelectors = listOf(".site-nav", ".site-footer", ".ad-box")
        ),
        SiteConfig(
            id = "9anime",
            name = "9Anime TV",
            url = "https://9animetv.to/home",
            domain = "9animetv.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("vidstreaming.io", "vizcloud.co", "mcloud.to"),
            hideSelectors = listOf(".header", ".footer", "#sidebar-ad", ".interstitial")
        ),
        SiteConfig(
            id = "kickassanime",
            name = "KickAssAnime",
            url = "https://kaas.to/",
            domain = "kaas.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cdn.kaas.to", "player.kaas.to"),
            hideSelectors = listOf("nav", "footer", ".ad-space", ".popup-dock")
        ),
        SiteConfig(
            id = "crunchyroll",
            name = "Crunchyroll",
            url = "https://www.crunchyroll.com/",
            domain = "crunchyroll.com",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("cr-play-service.com", "crunchyroll.com", "v.vrv.co"),
            hideSelectors = listOf(".erc-header", ".erc-footer")
        ),
        SiteConfig(
            id = "gogoanime",
            name = "GogoAnime",
            url = "https://anitaku.to/",
            domain = "anitaku.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("anitaku.to", "goload.one", "streamwish.to"),
            hideSelectors = listOf(".banner_header", ".footer", ".banner_ad", ".popup")
        ),
        SiteConfig(
            id = "kaido",
            name = "Kaido",
            url = "https://kaido.to/home",
            domain = "kaido.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("kaido.to", "megacloud.tv"),
            hideSelectors = listOf(".header", ".footer", ".ad-wrapper")
        ),
        SiteConfig(
            id = "zorox",
            name = "ZoroX",
            url = "https://zorox.to/",
            domain = "zorox.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("zorox.to", "streamwish.to"),
            hideSelectors = listOf("#header", "#footer", ".ads-container")
        ),
        SiteConfig(
            id = "marin",
            name = "Marin",
            url = "https://marin.moe/",
            domain = "marin.moe",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("marin.moe", "cdn.marin.moe"),
            hideSelectors = listOf("header", "footer", ".ad-slot")
        ),
        SiteConfig(
            id = "animesuge",
            name = "AnimeSuge",
            url = "https://animesuge.to/",
            domain = "animesuge.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("animesuge.to", "streamtape.com"),
            hideSelectors = listOf(".header", ".footer", ".banner")
        ),
        SiteConfig(
            id = "animeflv",
            name = "AnimeFLV",
            url = "https://www3.animeflv.net/",
            domain = "animeflv.net",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("animeflv.net", "mega.nz", "yourupload.com"),
            hideSelectors = listOf(".Header", ".Footer", ".Ads")
        ),
        SiteConfig(
            id = "jkanime",
            name = "JKanime",
            url = "https://jkanime.net/",
            domain = "jkanime.net",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("jkanime.net", "voe.sx"),
            hideSelectors = listOf(".header", ".footer", ".ad")
        ),
        SiteConfig(
            id = "animedao",
            name = "AnimeDao",
            url = "https://animedao.to/",
            domain = "animedao.to",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("animedao.to", "streamwish.to"),
            hideSelectors = listOf(".site-header", ".site-footer", ".banner-ads")
        ),
        SiteConfig(
            id = "wcoforever",
            name = "WcoForever",
            url = "https://www.wcoforever.tv/",
            domain = "wcoforever.tv",
            category = SiteCategory.ANIME,
            safeCdnDomains = listOf("wcoforever.tv", "cbox.ws"),
            hideSelectors = listOf("#header", "#footer", ".sidebar_ad")
        )
    ) + generateExtendedCatalog()

    private fun generateExtendedCatalog(): List<SiteConfig> {
        val streamDomains = listOf(
            "streamhub", "animehub", "videodrop", "animedrop", "cinecloud", "animedojo",
            "playpulse", "streamforge", "otakuhive", "animenest", "cinemaflow", "animedock",
            "mediaverse", "streamwave", "otakurealm", "animevault", "cinepop", "animexzone",
            "playstream", "streamverse", "animespark", "otakulounge", "videowave", "streambase",
            "animecentral", "cineoasis", "otakucorner", "streamhaven", "animestation", "playzone",
            "streamnexus", "animetrail", "otakusphere", "videobridge", "streamblink", "animebay",
            "cineorbit", "otakupoint", "streamdrift", "animetide", "playportal", "streambound",
            "animehorizon", "otakugate", "videovault", "streamzenith", "animecove", "cinereach",
            "otakupath", "streamglade", "animeapex", "playhaven", "streamcast", "animecrest",
            "otakuroost", "videonest", "streamstream", "animetower", "cinewell", "otakuhollow",
            "streampeak", "animerise", "playbeacon", "streamwhirl", "animeridge", "otakuhaven",
            "videospring", "streamflow", "animeledge", "cinespire", "otakutrail", "streamcrest",
            "animenova", "playforge", "streambright", "animeshine", "otakubloom", "videosurge",
            "streamflare", "animegleam", "cineloom", "otakuglow", "streamspark", "animeluze"
        )

        return streamDomains.mapIndexed { index, tag ->
            val num = index + 1
            SiteConfig(
                id = "portal_$tag",
                name = "${tag.replaceFirstChar { it.uppercase() }} #$num",
                url = "https://$tag.media/watch",
                domain = "$tag.media",
                category = if (index % 3 == 0) SiteCategory.ANIME else SiteCategory.STREAMING,
                safeCdnDomains = listOf("cdn.$tag.media", "edge.$tag.media"),
                hideSelectors = listOf(".header", ".footer", "#ad-dock", ".floating-modal")
            )
        }
    }
}
