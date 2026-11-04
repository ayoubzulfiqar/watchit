# WatchIt Pro — Enterprise Video Streaming, Sniffer & Download Browser

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.6.11-4285F4.svg?logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Platform Targets](https://img.shields.io/badge/Platforms-Android%20%7C%20JVM%20%7C%20iOS-34D399.svg)](#architecture--platform-support)
[![Shield Engine](https://img.shields.io/badge/Shield_Engine-Ad_%26_Tracker_Defense-00F0FF.svg)](#ad--tracker-shield-engine)
[![License](https://img.shields.io/badge/License-Proprietary_%2F_Closed_Source-FF007F.svg)](./LICENSE)

**WatchIt Pro** is a high-performance, cross-platform video browser, media sniffer, and resilient multi-segment download manager built with **Compose Multiplatform** and **Kotlin 2.0**. Engineered from the ground up for power users, it combines a cyberpunk UI, real-time video stream detection, aggressive ad and pop-up defense, and enterprise catalog synchronization.

---

## Table of Contents
- [Executive Overview](#executive-overview)
- [Architecture & Multiplatform Stack](#architecture--multiplatform-stack)
- [Core Engineering Subsystems](#core-engineering-subsystems)
  - [1. Ad & Tracker Shield Engine](#1-ad--tracker-shield-engine)
  - [2. Deep Media Sniffer & Stream Extractor](#2-deep-media-sniffer--stream-extractor)
  - [3. Resilient Multi-Segment Download Manager](#3-resilient-multi-segment-download-manager)
  - [4. Dynamic Catalog Engine & Cloud Synchronization](#4-dynamic-catalog-engine--cloud-synchronization)
  - [5. Unified Backup & Disaster Recovery](#5-unified-backup--disaster-recovery)
  - [6. Multi-Palette Cyberpunk & AMOLED Engine](#6-multi-palette-cyberpunk--amoled-engine)
- [Project Directory Topology](#project-directory-topology)
- [Enterprise Development & Toolchain Guide](#enterprise-development--toolchain-guide)
  - [Prerequisites](#prerequisites)
  - [Running Unit & Architecture Tests](#running-unit--architecture-tests)
  - [Compiling Production & Debug Builds](#compiling-production--debug-builds)
  - [Deploying to Connected Android Hardware](#deploying-to-connected-android-hardware)
- [Configuration & JSON Catalog Specification](#configuration--json-catalog-specification)
- [Proprietary License & Terms](#proprietary-license--terms)

---

## Executive Overview

Modern video streaming web portals are cluttered with multi-layer redirect ads, concealed web miners, forced intent-scheme hijacking (`intent://`, `market://`), and fragmented streaming protocols. Traditional browsers either break video playback or succumb to aggressive anti-adblock curtains.

WatchIt solves this challenge by decoupling web presentation from video streaming:
1. **Browse with Clutter-Free Shield**: Navigates video sites with pop-up suppression, network-level URL filtering, and cosmetic DOM filtering.
2. **Sniff Any Stream**: Automatically detects HTML5 `<video>`, `<iframe>` embeddings, background XHR/Fetch API requests, direct MP4 URLs, and HLS (`.m3u8`) or DASH (`.mpd`) video manifests.
3. **Stream or Download**: Play detected streams in the hardware-accelerated In-App CyberPlayer, route to external media centers (VLC, MX Player), or download multi-gigabyte files with HTTP Range chunking and background services.
4. **Synchronize Anywhere**: Sync custom streaming catalogs from GitHub raw repositories, Google Drive direct shares, or local device storage.

---

## Architecture & Multiplatform Stack

WatchIt employs a decoupled layered architecture utilizing Kotlin Multiplatform's `expect`/`actual` pattern to maintain maximal code sharing with native performance:

```
┌────────────────────────────────────────────────────────────────────────┐
│                        COMPOSE MULTIPLATFORM UI                        │
│     HomeScreen  •  PlayerScreen  •  DownloadsScreen  •  SettingsScreen │
│            Voyager Navigator  •  Cyberpunk Design System               │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │
┌───────────────────────────────────▼────────────────────────────────────┐
│                       DOMAIN & APPLICATION LOGIC                       │
│    SiteRepository  •  DownloadRepository  •  HistoryRepository         │
│          AppSettings  •  CatalogSyncManager  •  DomainMatcher          │
└───────────────────┬────────────────────────────────┬───────────────────┘
                    │                                │
┌───────────────────▼───────────────┐  ┌─────────────▼───────────────────┐
│     HTTP & PARSER SUBSYSTEMS      │  │      STORAGE & MEDIA ADAPTER    │
│  HttpCatalogFetcher (Ktor 3.0)    │  │  PlatformStorage (Android/JVM)  │
│  SiteJsonParser (Kotlinx.Ser)     │  │  PlatformMediaHandler           │
└───────────────────┬───────────────┘  └─────────────┬───────────────────┘
                    │                                │
┌───────────────────▼────────────────────────────────▼───────────────────┐
│                     PLATFORM NATIVE ENGINES (ACTUAL)                   │
│   Android: Chromium WebView + OkHttp 4 + Android Foreground Service    │
│   Desktop (JVM): OkHttp Client + Swing FileChoosers + JCEF             │
│   iOS: Darwin Ktor Client + Apple AVFoundation Stubs                   │
└────────────────────────────────────────────────────────────────────────┘
```

### Core Libraries & Frameworks
| Dependency | Version | Enterprise Purpose |
|---|---|---|
| **Kotlin** | `2.0.20` | Multiplatform compilation across JVM, Android, and iOS |
| **Compose Multiplatform** | `1.6.11` | Declarative UI rendering 60 FPS interfaces across targets |
| **Voyager** | `1.1.0-beta02` | Multiplatform Screen & Stack navigation with lifecycle management |
| **Ktor Client** | `3.0.0` | Asynchronous multiplatform HTTP requests & remote catalog fetching |
| **OkHttp** | `4.12.0` | High-throughput streaming chunk downloader with Range header support |
| **Kotlinx Serialization** | `1.7.3` | Polymorphic, resilient JSON parsing with schema defaults |
| **Kotlinx Coroutines** | `1.11.0` | Non-blocking asynchronous I/O and reactive `StateFlow` state |

---

## Core Engineering Subsystems

### 1. Ad & Tracker Shield Engine
- **Layered host database** (`ShieldFilterList`): a curated built-in list of 170+ ad / pop-under / push-spam / mining / tracker apex domains **plus downloadable filter lists** (`FilterListManager`): Peter Lowe's ad servers and the AdGuard DNS filter are enabled by default, StevenBlack's unified hosts is optional, and any hosts-file, AdBlock (`||host^`) or plain-domain URL can be added. Lists are cached as private files, refreshed weekly in the background and compiled into a sorted 64-bit-hash table (`HostBlocklist`), so 100k hosts cost under 1 MB and each lookup is a few binary searches.
- **Precedence that never breaks the site you opened** (`ShieldPolicy.classify`): user allowlist → the site itself and its declared CDNs → block lists → known-safe infrastructure (video CDNs, captchas, download hosts) → unknown third parties.
- **Network level**: `shouldInterceptRequest` drops blocked hosts and, for unknown third parties, obvious ad-delivery paths (`/pagead/`, `/adserver/`, `/popunder`, `/vast`, …). Main documents are governed by the navigation policy instead.
- **Navigation / popup / download policy** (unit tested): *Aggressive* mode drops every cross-origin navigation, `window.open` pop-under, `intent://` hijack and silent third-party file download; *Relaxed* mode allows user-tapped links and server redirects. Popups are captured in a throw-away WebView so they can never bypass the shield.
- **In-page hardening**: `window.open` to blocked hosts and programmatic clicks on hidden anchors are neutralised; alert/confirm/prompt spam is auto-dismissed; EME protected-media permission is granted so licensed players work.
- **DOM cleaner**: hides iframes from blocked hosts and standard ad-sized third-party iframes (300x250, 728x90, 320x50, …), removes anti-adblock walls (and unlocks scrolling), and strips transparent full-screen click-jacking layers; it re-runs on DOM mutations and after taps.
- **Per-page report**: the shield pill opens a report with blocked / cleaned / lifetime counters and every blocked host with its source; **Allow** unblocks a host (e.g. a video CDN caught by a list) and reloads. Custom allow / block rules are editable in Settings.
- **Strict TLS**: certificate errors are never bypassed; load failures show an in-app error card with Retry / Open in browser.

### 2. Deep Media Sniffer & Stream Extractor
- **Multimodal Stream Discovery**:
  - **DOM Mutation Traversal**: Injected JavaScript monitors dynamically spawned `<video>`, `<source>`, and `<iframe>` elements plus JW Player, Video.js and hls.js instances.
  - **XHR / Fetch Hooking**: Intercepts asynchronous manifest requests in single-page applications (SPAs).
  - **Chromium Request Sniffing**: Inspects native network requests for direct `.mp4`, `.m4v`, `.webm`, `.mkv`, `.mov`, `.m3u8` (HLS), and `.mpd` (DASH) content; ad-network hosts are excluded so pre-roll ads never pollute the list.
- **Stream Capture Sheet**: Every stream found on the current page is listed (deduplicated, cleared on navigation) with per-stream **Download**, **CyberPlayer**, **External player** (VLC / MX Player via `ACTION_VIEW` with Referer headers) and **Copy URL** actions. The primary action follows the user's default player mode.
- **CyberPlayer**: A clutter-free in-app HTML5 player page loaded with the originating site as base URL so protected CDNs still receive the right Referer and cookies.
- **Watch Progress Tracking**: A throttled `timeupdate` hook reports playback position so "Continue Watching" shows real progress.

### 3. Resilient Multi-Segment Download Manager
- **HTTP Range Resume**: Partial files are resumed with `Range: bytes=X-` headers; the target path is pinned when the transfer starts so a resume never appends to the wrong file.
- **HLS Assembly Engine**: `.m3u8` streams are downloaded as real media files. Master playlists pick the highest-bandwidth rendition; `EXT-X-MAP` init segments, `EXT-X-BYTERANGE` and AES-128 encrypted segments (explicit or sequence-derived IV) are supported. Live and DRM (SAMPLE-AES) streams are rejected with a clear message.
- **Auto-Retry with Back-off**: Network errors and 5xx responses retry up to three times; 4xx errors fail fast with the HTTP status.
- **Foreground Service Survivability**: `WatchItDownloadService` keeps transfers alive in the background, shows speed / ETA / queue depth, and only notifies for downloads that completed in the current session.
- **Persisted Queue**: Task records survive process death; in-flight transfers come back as resumable PAUSED entries. Failed and cancelled downloads live in their own tab with one-tap retry.
- **Data Cap Protection**: "Download over Wi-Fi only" parks transfers on metered networks and auto-resumes them when Wi-Fi returns.
- **Concurrent Queue Coordinator**: Enforces the configured limit (1, 2, 3, or 5) and starts queued tasks as slots free up.
- **Writable Directory Resolution**: Files land in `Downloads/WatchIt` when the OS allows it, with automatic fallback to app-scoped storage; the resolved folder is shown in Settings.

### 4. Dynamic Catalog Engine & Cloud Synchronization
- **Multi-Source Ingestion**:
  1. **Bundled Asset**: Packaged `shared/composeResources/files/sites.json` loaded via Compose Resource API.
  2. **Remote Cloud URLs**: Fetches remote catalogs from GitHub, Google Drive, Pastebin, or REST endpoints.
  3. **Local Device Storage**: Native Android system document picker (`ActivityResultContracts.GetContent()`) and direct path loader (`/sdcard/Download/sites.json`).
- **URL Auto-Normalization**:
  - Automatically converts GitHub blob URLs (`github.com/.../blob/...`) to raw links (`raw.githubusercontent.com/...`).
  - Converts Google Drive sharing links (`drive.google.com/file/d/ID/view`) into direct download links (`drive.google.com/uc?export=download&id=ID`).
  - Converts Dropbox share links (`dl=0`) to direct streams (`dl=1`).
- **Multi-Mirror Management**: Stores multiple catalog sources with individual sync, set-primary, and delete actions.
- **Diagnostic Network Latency Ping**: Tests round-trip latency to remote servers before syncing.

### 5. Unified Backup & Disaster Recovery
- **Full App Backup**: Packages catalog sites, favorites, complete watch history (with original timestamps and progress), remote mirrors and all preferences into a single, versioned JSON document.
- **Merge Restore**: Restoring merges into existing data (newest history entry wins per URL, mirrors deduplicated by URL) instead of wiping it.

### 6. Multi-Palette Cyberpunk & AMOLED Engine
- **Cyber Dark**: High-contrast dark violet surfaces with neon cyan (`#00F0FF`) and hot pink (`#FF007F`) accents.
- **Light Matrix**: Clean slate surfaces optimized for daylight environments.
- **AMOLED Pitch Black**: Pure `#000000` true-black surfaces designed specifically for power conservation on modern OLED displays.

---

## What's New in 2.5

- **Shield engine rewrite**: downloadable filter lists (hashed, weekly refresh), precedence rules that protect the opened site, third-party ad-path blocking, in-page pop-under hardening, DOM cleaner for ad frames / anti-adblock walls / click-jacking layers, per-page blocked-host report with one-tap Allow, custom allow/block rules.
- **Large catalogs**: O(N) import/dedupe, single-pass category aggregation, debounced search, sort modes (Favorites first / A→Z / Catalog order), background parsing for remote and pasted JSON. Verified with a 154-site, 20-category catalog on device with no dropped frames.

- **Fixed**: hard-coded timestamps in backups and mirror sync info, history restore inverting order and losing timestamps, download records lost on restart, `clearAll` leaving transfers running, delete never removing files, settings (autoplay, JavaScript, hardware acceleration, download folder) not persisted, duplicate mirrors created on every sync, auto-sync and bundled import re-running every time the home screen appeared, pop-ups bypassing the shield through `window.open`, SSL errors being silently accepted, stream sheet dismissing on inner taps, `bbc.co.uk`-style domains collapsing to `co.uk`, naive percent-decoding, iOS-incompatible `System.currentTimeMillis()` in shared code, desktop storage being in-memory only, document-picker file names showing opaque ids, Android 13+ notifications never requested.
- **New**: HLS downloader, CyberPlayer, external player hand-off, multi-stream capture sheet, Failed tab with retry, Wi-Fi-only parking + auto resume, concurrency limit enforcement, auto-retry, continue-watching rail with real progress, favorites filter, edit site (long-press), undo on delete, bookmark current page as a site, player "more" menu (copy / share / open in browser / rescan), history search and grouping, paste / pick-file import, theme-aware colors in light mode, persisted desktop storage.

## Project Directory Topology

```
watchit/
├── androidApp/                                  # Android Application Binary
│   ├── res/                                     # Launcher icons, adaptive vector drawables, XML configs
│   ├── src/                                     # Android Manifest & MainActivity entry point
│   └── module.yaml                              # Amper / Kotlin Toolchain module descriptor
├── desktopApp/                                  # JVM Desktop Application Target
├── iosApp/                                      # iOS Xcode Target
├── shared/                                      # Core Multiplatform Library
│   ├── composeResources/                        # Bundled drawables, vectors, and files/sites.json
│   ├── src/                                     # Common Kotlin Multiplatform Code (All Platforms)
│   │   └── com/ayoubzulfiqar/watchit/
│   │       ├── data/
│   │       │   ├── catalog/DefaultCatalog.kt    # Default clean catalog baseline
│   │       │   ├── local/PlatformStorage.kt     # Expect declarations for device file I/O
│   │       │   ├── manager/AppBootstrap.kt      # One-time startup (shield rules, filter lists, bundled import, auto-sync)
│   │       │   ├── shield/FilterListManager.kt  # Downloads, caches and compiles host filter lists
│   │       │   ├── manager/CatalogSyncManager.kt# Remote sync coordinator
│   │       │   ├── parser/SiteJsonParser.kt     # Resilient JSON deserializer
│   │       │   ├── remote/HttpCatalogFetcher.kt # Ktor remote client & URL normalizer
│   │       │   └── repository/                  # SiteRepository & HistoryRepository
│   │       ├── domain/
│   │       │   ├── download/                    # DownloadRepository (persisted), DownloadTask, MediaStreamInfo
│   │       │   ├── download/hls/                # Dependency-free HLS playlist parser
│   │       │   ├── model/SiteConfig.kt          # Immutable site domain entity
│   │       │   ├── settings/AppSettings.kt      # Central reactive preferences engine
│   │       │   └── shield/                      # DomainMatcher, HostBlocklist, ShieldFilterList, ShieldPolicy
│   │       ├── player/                          # WebPlayerController, PlatformMediaHandler, CyberPlayerPage
│   │       └── presentation/
│   │           ├── components/                  # Cyberpunk UI widgets, dialogs, SiteCard, FloatingBar
│   │           ├── screens/
│   │           │   ├── downloads/               # DownloadsScreen & active task monitor
│   │           │   ├── history/                 # HistoryScreen
│   │           │   ├── home/                    # HomeScreen & LazyVerticalGrid catalog
│   │           │   ├── player/                  # PlayerScreen & video player container
│   │           │   └── settings/                # SettingsScreen & categorized settings hub
│   │           └── theme/                       # CyberTheme, CyberIcons, WatchItTheme, ThemeManager
│   ├── src@android/                             # Android Platform Implementations (Actual)
│   │   └── com/ayoubzulfiqar/watchit/
│   │       ├── data/local/PlatformStorage.kt    # Android Storage & ActivityResultContracts picker
│   │       └── player/
│   │           ├── FullscreenWebChromeClient.kt # Fullscreen, popup interception, JS dialogs, DRM
│   │           ├── HlsDownloadEngine.kt         # Segment assembler with AES-128 decryption
│   │           ├── PlatformDownloader.kt        # OkHttp engine: queue, Wi-Fi gating, retry, resume
│   │           ├── PlatformWebPlayer.android.kt # Android WebView & JS bridge integration
│   │           └── ShieldWebViewClient.kt       # Ad blocker & media sniffer client
│   ├── src@jvm/                                 # Desktop JVM Platform Implementations
│   ├── src@ios/                                 # iOS Platform Implementations
│   └── test/                                    # Enterprise Unit & Subsystem Test Suite
│       └── com/ayoubzulfiqar/watchit/
│           ├── data/
│           │   ├── parser/SiteJsonParserTest.kt # JSON array, minimal object, and round-trip tests
│           │   └── remote/HttpCatalogFetcherTest.kt # URL normalization & remote resolution tests
│           ├── domain/
│           │   ├── download/DownloadRepositoryTest.kt # Queue, state transition, and byte tests
│           │   ├── settings/AppSettingsTest.kt  # Backup/restore, mirror, and shield counter tests
│           │   └── shield/DomainMatcherTest.kt  # Apex domain & whitelist tests
├── LICENSE                                      # Proprietary Closed Source License Agreement
├── README.md                                    # Enterprise Technical Documentation
├── libs.versions.toml                           # Pinned dependency catalog
└── project.yaml                                 # Multi-module Amper project definition
```

---

## Enterprise Development & Toolchain Guide

The project utilizes the self-bootstrapping **Kotlin Toolchain** wrapper (`./kotlin` on Linux/macOS, `kotlin.bat` on Windows).

### Prerequisites
- **JDK 17 or higher** (OpenJDK / Temurin recommended)
- **Android SDK** (API 34 / Build-Tools 34.0.0 installed automatically via toolchain)
- **ADB** (Android Debug Bridge for device deployment)

### Running Unit & Architecture Tests
Execute the full test suite across JVM and Android target configurations:
```bash
./kotlin test
```
*Current test suite: **92 passing automated tests** covering JSON parsing (including malformed-entry recovery), URL normalization, HLS playlist parsing, filter-list parsing and hashed host matching, shield precedence / navigation / popup / download policy, large-catalog import performance, download queue state transitions, history restore ordering, formatters, domain extraction and backup/restore integrity.*

### Compiling Production & Debug Builds
To build the Android Debug APK:
```bash
./kotlin build -m androidApp -p android
```
The compiled APK will be generated at:
`build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk`

To build the R8-minified release APK (unsigned) and sign it:
```bash
./kotlin build -m androidApp -p android --variant=release
BT=$ANDROID_HOME/build-tools/37.0.0
$BT/zipalign -p -f 4 build/tasks/_androidApp_buildAndroidRelease/gradle-project-release-unsigned.apk WatchIt-release-aligned.apk
$BT/apksigner sign --ks <your.keystore> --ks-key-alias <alias> --out WatchIt-release.apk WatchIt-release-aligned.apk
```
Amper can also sign automatically via `settings.android.signing` with a `keystore.properties` file. ProGuard/R8 keep rules live in `androidApp/proguard-rules.pro`.

> **Note on "Load from path"**: on Android 10+ the file API can only read shared-storage files WatchIt created itself. For other files use **Pick JSON file from device** (Storage Access Framework) or a remote URL.

### Deploying to Connected Android Hardware
1. Connect target device via USB or Wi-Fi with USB debugging enabled.
2. Install the compiled package:
```bash
adb install -r build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk
```
3. Launch the application:
```bash
adb shell am start -n com.ayoubzulfiqar.watchit/.MainActivity
```

---

## Configuration & JSON Catalog Specification

WatchIt accepts site catalogs as standard JSON arrays or single objects. Default fields are automatically populated if omitted.

### Catalog Schema
```json
[
  {
    "id": "my_anime_portal",
    "name": "Anime Hub",
    "url": "https://animex.one",
    "category": "ANIME",
    "isAdBlockEnabled": true,
    "userAgentType": "MOBILE",
    "isCustom": true
  },
  {
    "name": "Live Video Feed",
    "url": "https://www.tiktok.com",
    "category": "VIDEO_SOCIAL"
  }
]
```

### Supported Categories
Categories are free-form. `VIDEO_SOCIAL`, `ANIME`, `STREAMING`, `MATURE` and `CUSTOM` get curated labels; any other value (e.g. `"Korean Drama"`) becomes its own filter chip automatically. `ALL` is reserved for the "All Sites" filter.

### Optional Per-Site Fields
`hideSelectors` (extra CSS selectors to hide), `safeCdnDomains` (hosts the shield must never block), `customCss`, `customJs` (run after every page load), `userAgentType` (`MOBILE` / `DESKTOP`), `isAdBlockEnabled`, `logoUrl`.

---

## Proprietary License & Terms

Copyright (c) 2026 Ayoub Zulfiqar. All Rights Reserved.

**PROPRIETARY & CLOSED SOURCE SOFTWARE.**  
This software, including its source code, UI designs, documentation, and compiled binaries, is the private and confidential property of Ayoub Zulfiqar. Unauthorized copying, distribution, decompilation, modification, or commercial exploitation is strictly prohibited without explicit written permission from the copyright holder.

For complete terms, review the [LICENSE](./LICENSE) document.
