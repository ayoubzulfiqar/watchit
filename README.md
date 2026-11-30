# WatchIt Pro

WatchIt Pro is a video browser, media sniffer, and multi-segment download manager built with Kotlin Multiplatform and Compose Multiplatform. It combines a cyberpunk interface with stream detection, ad and pop-up defense, catalog synchronization, and durable download state.

> **Platform status:** Android is the shipping target with the embedded WebView player, shield, sniffer, and downloader. The JVM desktop and iOS targets currently build a catalog browser that hands sites to the system browser. They are experimental previews and do not include the embedded player, shield, sniffer, or download engine.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.6.11-4285F4.svg?logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/Platforms-Android_full%20%7C%20Desktop%20%26%20iOS_preview-34D399.svg)](#platform-support)
[![License](https://img.shields.io/badge/License-Proprietary-FF007F.svg)](./LICENSE)

## Contents

- [Overview](#overview)
- [Platform support](#platform-support)
- [Architecture](#architecture)
- [Core subsystems](#core-subsystems)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [Project layout](#project-layout)
- [Testing](#testing)
- [Security and contributions](#security-and-contributions)
- [License](#license)

## Overview

Mainstream video portals often combine layered redirects, forced intent-scheme hijacking, and fragmented streaming protocols. WatchIt separates browsing from playback:

1. Browse with a shield that suppresses pop-ups and filters network requests.
2. Detect HTML5 video, iframes, XHR or Fetch manifests, direct media files, HLS, and DASH.
3. Play detected streams in the in-app player, hand them to an external player, or download them.
4. Synchronize catalogs from bundled assets, remote URLs, or local files.
5. Keep catalog, favorites, history, and settings across restarts.

## Platform support

| Capability | Android | JVM desktop | iOS |
| --- | --- | --- | --- |
| Catalog, search, favorites, history, settings, backup and restore | Yes | Yes | Yes |
| Embedded WebView player, ad shield, stream sniffer | Yes | No (system browser handoff) | No (Safari handoff) |
| HLS and direct downloads, foreground service | Yes | No | No |
| File import and local playback | Yes | Yes | Experimental |

The desktop and iOS modules remain in the build as preview targets. The features that define WatchIt Pro currently ship on Android only.

## Architecture

WatchIt uses a layered Multiplatform design with `expect`/`actual` boundaries for storage, media, and web rendering.

```text
┌────────────────────────────────────────────────────────────────────────┐
│                     COMPOSE MULTIPLATFORM UI                            │
│   HomeScreen   PlayerScreen   DownloadsScreen   HistoryScreen          │
│              SettingsScreen   Voyager Navigator   CyberTheme           │
└──────────────────────────────┬─────────────────────────────────────────┘
                               │
┌──────────────────────────────▼─────────────────────────────────────────┐
│                  DOMAIN AND APPLICATION LOGIC                           │
│   SiteRepository   HistoryRepository   DownloadRepository               │
│   AppSettings   CatalogSyncManager   ShieldPolicy   DomainMatcher       │
└────────────┬──────────────────────────────────┬─────────────────────────┘
             │                                  │
┌────────────▼──────────────┐    ┌──────────────▼────────────────────────┐
│   HTTP AND PARSER LAYER   │    │   STORAGE AND MEDIA ADAPTERS           │
│   HttpCatalogFetcher      │    │   PlatformStorage (expect/actual)      │
│   SiteJsonParser          │    │   PlatformMediaHandler                 │
│   HlsPlaylistParser       │    │   PlatformWebPlayer                    │
└────────────┬──────────────┘    └──────────────┬─────────────────────────┘
             │                                  │
┌────────────▼──────────────────────────────────▼─────────────────────────┐
│                     PLATFORM NATIVE ENGINES                              │
│   Android: WebView, Ktor OkHttp engine, foreground download service      │
│   JVM: Ktor OkHttp engine, Swing picker, system browser handoff          │
│   iOS: Darwin Ktor client, Safari handoff                                │
└─────────────────────────────────────────────────────────────────────────┘
```

### Dependencies

| Library | Version | Purpose |
| --- | --- | --- |
| Kotlin | 2.0.20 | Multiplatform compilation |
| Compose Multiplatform | 1.6.11 | Shared declarative UI |
| Voyager | 1.0.1 | Navigation and screen lifecycle |
| Ktor Client | 3.0.0 | HTTP client across targets |
| Koin | 3.5.6 | Dependency injection |
| Kotlinx Serialization | 1.7.3 | JSON catalogs and persistence |
| Kotlinx Coroutines | 1.11.0 | Asynchronous I/O and state |

Room, SQLite, and compose-webview entries were removed because nothing in the codebase uses them.

## Core subsystems

### Shield engine

A layered host database combines a curated list, user rules, and downloadable filter lists. Classification precedence is: user allowlist, the opened site, blocklists, hosts declared by the catalog as CDNs, then known-safe infrastructure. A remote catalog cannot exempt a blocked host by declaring it a CDN.

Network interception drops blocked hosts, and obvious ad-delivery paths on unknown third parties are filtered. Navigation, pop-up, and download policies are unit tested as pure functions. Certificate errors are not bypassed, and cleartext traffic is disabled.

### Media sniffer

Injected JavaScript observes dynamic video, source, and iframe elements plus XHR and Fetch requests. Native request inspection recognizes direct media files, HLS manifests, and DASH manifests. Detected streams are deduplicated per page and offered through a capture sheet with download, in-app play, external play, and copy actions.

### Download manager

Downloads use HTTP Range resume, retry with back-off, a concurrency limit, Wi-Fi-only parking, and a foreground service. HLS playlists are assembled into media files with init segments, byte ranges, and AES-128 decryption where applicable. Live and DRM streams are rejected with a clear message. The queue is persisted immediately on state changes with a forced checkpoint during long transfers, and in-flight tasks return as resumable paused entries after process death.

### Catalog and backup

Catalogs load from bundled resources, remote URLs with normalization for GitHub, Google Drive, Dropbox, and Pastebin, or local files. Categories are derived from the catalog at runtime. A full backup packages sites, favorites, history, mirrors, and preferences into a versioned JSON document; restore merges rather than wipes.

### Themes

Cyber Dark, Light Matrix, and AMOLED Pitch Black palettes are exposed through a custom composition local and Material 3 color schemes.

## Getting started

### Prerequisites

- JDK 17 or newer
- Android SDK with API 34 tooling
- ADB for device deployment

The Kotlin Toolchain wrapper provisions Amper on first run and needs network access for that bootstrap.

### Build and run

```bash
./kotlin build -m androidApp -p android
```

The debug APK is written to `build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk`.

```bash
adb install -r build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk
adb shell am start -n com.ayoubzulfiqar.watchit/.MainActivity
```

Release builds are unsigned by default. `androidApp/module.yaml` does not declare signing, minification, or SDK levels, so R8 rules may not be applied. Configure those explicitly in the module settings before distributing a release.

### Load from path

On Android 10 and newer, direct path loading can only read shared-storage files WatchIt created itself. Use the Storage Access Framework picker or a remote URL for other files.

## Configuration

WatchIt accepts a JSON array or a single object. Missing fields receive defaults.

```json
[
  {
    "id": "my_anime_portal",
    "name": "Anime Hub",
    "url": "https://example.com",
    "category": "ANIME",
    "isAdBlockEnabled": true,
    "userAgentType": "MOBILE",
    "isCustom": true
  }
]
```

Supported optional fields include `hideSelectors`, `safeCdnDomains`, `customCss`, `customJs`, `userAgentType`, `logoUrl`, and `isFavorite`. Categories are free form. Known values such as `ANIME`, `VIDEO_SOCIAL`, `STREAMING`, `MATURE`, and `CUSTOM` get curated labels; other values become their own filter chip. `ALL` is reserved for the all-sites filter.

## Project layout

```text
watchit/
├── androidApp/          Android application module
├── desktopApp/          JVM desktop preview module
├── iosApp/              iOS Xcode preview module
├── shared/              KMP library
│   ├── composeResources/ Bundled images and sites.json
│   ├── src/              Common code
│   ├── src@android/      Android actuals: WebView, shield, downloader, HLS engine
│   ├── src@jvm/          Desktop actuals
│   ├── src@ios/          iOS actuals
│   └── test/             Unit tests
├── docs/                 Design and implementation notes
├── CODE_OF_CONDUCT.md
├── CONTRIBUTING.md
├── SECURITY.md
├── LICENSE
└── libs.versions.toml
```

## Testing

```bash
./kotlin test
```

The suite contains 100 test functions at the time of writing. No CI report is committed to this repository, so run the command before relying on the count. Automated coverage focuses on deterministic domain logic: JSON parsing, URL normalization, HLS parsing and byte ranges, shield policy, host blocklists, download queue state and persistence, repository behavior, history restore, settings, and formatters. WebView interception, byte transfer, AES decryption, and Compose screens require instrumentation tests that are not present yet.

## Security and contributions

Report vulnerabilities privately using GitHub Security Advisories. Do not open public issues for security problems. See [SECURITY.md](./SECURITY.md) for supported versions and response expectations.

Contributions are governed by [CONTRIBUTING.md](./CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](./CODE_OF_CONDUCT.md). This is proprietary software; external contributions require written agreement with the copyright holder.

## License

Copyright (c) 2026 Ayoub Zulfiqar. All rights reserved. This is proprietary, closed-source software. See [LICENSE](./LICENSE) for the complete terms.
