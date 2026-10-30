# WatchIt KMP Enterprise Architecture & 100+ Site Engine Specification

**Date:** 2026-10-30  
**Author:** Antigravity (Senior Kotlin Multiplatform Engineer, Elite System Architect, UI/UX Expert)  
**Status:** In Review  
**Target Platforms:** Android (Primary Physical Target: TECNO CG6j / Android 12), Desktop (JVM), iOS  
**Project Workspace:** `/home/sensei/Projects/multiplatform/watchit`  
**Reference Legacy:** `/home/sensei/Projects/flutter/animedives`

---

## 1. Executive Summary & Vision

WatchIt is a next-generation media streaming aggregator and enhanced browsing client built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform**. It elevates the core concept of AnimeDives into a robust, high-performance architecture capable of seamlessly indexing, organizing, and streaming from **100+ websites** (including YouTube, TikTok, Twitch, Vimeo, top anime portals, and user-defined custom providers).

The application pairs a shared multiplatform domain/state layer and an **Electric Cyber Glassmorphism** Compose design system with a specialized, hardware-accelerated Android native WebView engine. This ensures zero lag on heavy video websites, instant navigation ad-shielding, HTML5 video fullscreen capture, and persistent watch history.

---

## 2. Architectural Pillars

```
                                  ┌───────────────────────────┐
                                  │    sites_catalog.json     │
                                  │   (100+ Streaming Sites)  │
                                  └─────────────┬─────────────┘
                                                │
                                                ▼
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                                   SHARED KMP CORE                                      │
│                                                                                        │
│  ┌───────────────────────┐   ┌───────────────────────┐   ┌──────────────────────────┐  │
│  │     SiteRepository    │──▶│   Normalized Domain   │──▶│   History & Preferences  │  │
│  │   (Search / Category  │   │     Shield Engine     │   │        Repository        │  │
│  │      / Favorites)     │   │   (Trie & Matcher)    │   │      (JSON / KV Disk)    │  │
│  └───────────────────────┘   └───────────────────────┘   └──────────────────────────┘  │
│              ▲                           ▲                                             │
│              │                           │                                             │
│  ┌───────────┴───────────────────────────┴──────────────────────────────────────────┐  │
│  │                 Voyager Navigator + Compose Multiplatform UI                     │  │
│  │      HomeScreen (Hero Rail + Search + Grid)  |  HistoryScreen  |  PlayerScreen   │  │
│  └──────────────────────────────────────────────────────────────────────────────────┘  │
└───────────────────────────────────────────────┬────────────────────────────────────────┘
                                                │
                     ┌──────────────────────────┴──────────────────────────┐
                     ▼                                                     ▼
┌──────────────────────────────────────────────┐        ┌────────────────────────────────┐
│             Android Native Player            │        │     Desktop / iOS Fallback     │
│  • Hardware-accelerated WebView              │        │  • compose-webview-mp          │
│  • Custom WebChromeClient (HTML5 Fullscreen) │        │  • Basic JS bridge             │
│  • High-speed synchronous WebViewClient ad-  │        └────────────────────────────────┘
│    dropping & popup blocking                 │
│  • Native Landscape Immersive Transition     │
└──────────────────────────────────────────────┘
```

---

## 3. Site Catalog & Extensibility Engine (100+ Sites)

### 3.1 Data Model (`SiteConfig`)

```kotlin
package com.ayoubzulfiqar.watchit.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SiteCategory {
    ALL,
    ANIME,
    VIDEO_SOCIAL,
    STREAMING,
    MATURE,
    CUSTOM
}

@Serializable
enum class UserAgentType {
    MOBILE,
    DESKTOP,
    CUSTOM
}

@Serializable
data class SiteConfig(
    val id: String,
    val name: String,
    val url: String,
    val domain: String,
    val category: SiteCategory = SiteCategory.STREAMING,
    val logoUrl: String = "",
    val hideSelectors: List<String> = emptyList(),
    val safeCdnDomains: List<String> = emptyList(),
    val customCss: String = "",
    val customJs: String = "",
    val isAdBlockEnabled: Boolean = true,
    val userAgentType: UserAgentType = UserAgentType.MOBILE,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false
) {
    val effectiveFaviconUrl: String
        get() {
            if (logoUrl.isNotBlank() && !logoUrl.lowercase().endsWith(".ico")) {
                return logoUrl
            }
            val targetDomain = if (domain.isNotBlank()) domain else extractDomain(url)
            return "https://www.google.com/s2/favicons?domain=$targetDomain&sz=128"
        }

    companion object {
        fun extractDomain(rawUrl: String): String {
            return try {
                val clean = rawUrl.trim().lowercase()
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .split("/")[0]
                    .split("?")[0]
                    .removePrefix("www.")
                clean
            } catch (e: Exception) {
                ""
            }
        }
    }
}
```

### 3.2 Bundled JSON Catalog (`sites_catalog.json`)
Located in shared resources. Ships with:
* **Video & Social Platforms**: YouTube (`m.youtube.com`), TikTok (`www.tiktok.com`), Twitch (`m.twitch.tv`), Vimeo, Dailymotion.
* **Top Anime Portals**: AnimeX, HiAnime, AniWave/9Anime, KickAssAnime, Crunchyroll, GogoAnime, Zoro, AnimePahe, Kaido, etc.
* **Extensible Schema**: Allows expanding up to 100+ sites with zero code refactoring.

### 3.3 Domain Normalization & Shield Matcher
```kotlin
object DomainMatcher {
    val globalSafeCdnDomains = setOf(
        "googlevideo.com", "ytimg.com", "gstatic.com", "googleusercontent.com",
        "cloudfront.net", "akamaihd.net", "vimeocdn.com", "twimg.com",
        "jsdelivr.net", "unpkg.com", "fastly.net",
        // Anti-bot & Captcha verification infrastructure
        "cloudflare.com", "cloudflare.net", "cloudflareinsights.com",
        "cloudflarestream.com", "cf-assets.com", "turnstile.com",
        "recaptcha.net", "google.com", "hcaptcha.com", "arkoselabs.com"
    )

    fun isHostAllowed(host: String, site: SiteConfig): Boolean {
        if (host.isBlank()) return false
        val cleanHost = host.trim().lowercase().removePrefix("www.")
        val cleanDomain = site.domain.trim().lowercase().removePrefix("www.")

        if (cleanDomain.isNotBlank() && (cleanHost == cleanDomain || cleanHost.endsWith(".$cleanDomain"))) {
            return true
        }

        for (safe in site.safeCdnDomains) {
            val cleanSafe = safe.trim().lowercase().removePrefix("www.")
            if (cleanSafe.isNotBlank() && (cleanHost == cleanSafe || cleanHost.endsWith(".$cleanSafe"))) {
                return true
            }
        }

        for (safe in globalSafeCdnDomains) {
            val cleanSafe = safe.trim().lowercase().removePrefix("www.")
            if (cleanHost == cleanSafe || cleanHost.endsWith(".$cleanSafe")) {
                return true
            }
        }

        return false
    }
}
```

---

## 4. WebView Engine & Video Playback Architecture (Android)

### 4.1 Native Android WebPlayer
1. **HTML5 Fullscreen Custom View (`WebChromeClient`)**:
   * Intercepts `onShowCustomView(view: View, callback: CustomViewCallback)`.
   * Detaches the video view, docks it in a full-screen root container, hides system navigation/status bars, and rotates device orientation to sensor landscape.
   * On `onHideCustomView()`, restores portrait layout and re-enables UI chrome.
2. **Synchronous Shielding (`WebViewClient`)**:
   * `shouldOverrideUrlLoading`:
     * Blocks popups and redirect links opening unintended ad domains or intent URLs.
     * Keeps navigation strictly inside `isHostAllowed`.
   * `shouldInterceptRequest`:
     * Drops network requests targeting known ad trackers (`doubleclick`, `popads`, `adsterra`, `exoclick`, etc.) by returning an empty `WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))`.
3. **Optimized Hardware Settings**:
   * Hardware layer acceleration enabled (`LAYER_TYPE_HARDWARE`).
   * `domStorageEnabled = true` (crucial for modern SPAs, YouTube, and TikTok).
   * `mediaPlaybackRequiresUserGesture = false`.
   * `cacheMode = WebSettings.LOAD_DEFAULT`.
4. **CSS & JS Clutter Injection**:
   * Strips sticky headers, footers, pop-up overlays, and floating banners (`globalHideSelectors` + `site.hideSelectors`).
   * Exempts `input`, `textarea`, and `[contenteditable]` to prevent the form freeze bug.
   * Injects SPA URL listener (`pushState` / `replaceState` and periodic URL check) to capture deep episode URLs and document titles for the history store.

---

## 5. UI/UX Design System (Electric Cyber Glassmorphism)

### 5.1 Color Tokens & Theming
* **Obsidian OLED Canvas**: `#08080C`
* **Frosted Surface Cards**: `#12121A` with border `#1E1E2C` (1.dp)
* **Electric Cyan Accent**: `#00E5FF`
* **Cyber Purple Accent**: `#A855F7`
* **Neon Alert Accent**: `#FF2E63`
* **Shield Active Green**: `#00E676`

### 5.2 Screens & Components
1. **HomeScreen**:
   * **Hero Rail ("Continue Watching")**: Horizontal row of cards for recently watched content with 1-tap deep resume, progress indicator, and time ago.
   * **Search & Filter Bar**: Real-time query search + category filter chips (`All`, `Anime`, `Video/Social`, `Favorites ⭐`, `Custom 🌐`).
   * **Responsive Site Grid**: 2 columns in portrait mobile, 3-4 columns in landscape/tablet. Cards display high-res favicons, domain tags, category badges, and favorite toggle stars.
   * **Custom Site Modal**: Bottom sheet to add any website URL with auto-derived domain and preview.
2. **PlayerScreen**:
   * Immersive webview container.
   * Glowing top progress bar.
   * Floating frosted-glass control pill: Back, Forward, Reload, Desktop/Mobile UA toggle, Shield stats dialog, Close.
   * Wakelock keeps screen awake during playback.
3. **HistoryScreen**:
   * Chronological list of watched videos.
   * Resume playback on tap.
   * Swipe-to-delete with undo action; "Clear All" confirmation dialog.

---

## 6. End-to-End Physical Device Testing Plan

Target Device: **TECNO CG6j (Android 12)** connected via ADB (`067542517D105145`).

1. **Build & Install**:
   * Build APK with `./kotlin build` / `./kotlin run -m androidApp`.
   * Deploy to physical device via `adb install -r`.
2. **Catalog & Search Validation**:
   * Verify rendering of bundled sites (YouTube, TikTok, Anime portals).
   * Verify instant search filtering and category chip switching.
   * Test adding a custom website.
3. **Playback & Shield Validation**:
   * Open YouTube: Verify video plays smoothly without ad redirect loops; test fullscreen rotation.
   * Open TikTok: Verify mobile feed loads and scrolls smoothly.
   * Open Anime streaming portal: Verify popups and redirect ads are blocked; verify video player loads and plays.
4. **History & Resumption Validation**:
   * Navigate to an episode/video.
   * Return to Home screen: verify "Continue Watching" hero rail displays the video.
   * Tap hero card: verify it resumes directly at the video URL.
5. **Screen Captures**:
   * Capture physical device screenshots via `adb shell screencap -p` to verify UI/UX and visual fidelity.
