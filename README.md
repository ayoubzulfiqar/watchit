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
- **Network Level Blocking**: Intercepts requests via `ShieldWebViewClient.shouldInterceptRequest`, matching hosts against known ad, tracker, and telemetric networks.
- **Intent & Popup Defense**: Intercepts `shouldOverrideUrlLoading` to neutralize malicious third-party redirect campaigns (`intent://`, `market://`, `tel:`, popunder redirects).
- **Cosmetic Clutter Cleaning**: Injects client-side cleanup scripts targeting full-screen anti-adblock modals, opaque overlays, and fraudulent play buttons.
- **Auditing & Threat Counter**: Tracks blocked threats in real time with an inspectable blocked-threat audit counter.

### 2. Deep Media Sniffer & Stream Extractor
- **Multimodal Stream Discovery**:
  - **DOM Mutation Traversal**: Injected JavaScript monitors dynamically spawned `<video>`, `<source>`, and `<iframe>` elements.
  - **XHR / Fetch Hooking**: Intercepts asynchronous media buffer requests in single-page applications (SPAs).
  - **Chromium Request Sniffing**: Inspects native network requests for direct `.mp4`, `.m4v`, `.webm`, `.mkv`, `.m3u8` (HLS), and `.mpd` (DASH) content.
- **Translucent Floating Sniffer Bar**: Displays detected streams non-obtrusively, letting users download or switch player modes without obstructing the background video.

### 3. Resilient Multi-Segment Download Manager
- **HTTP Range Multi-Chunking**: Splits downloads into sequential chunks using HTTP `Range: bytes=X-` headers, resuming interrupted transfers without data corruption.
- **Foreground Service Survivability**: Backed by `WatchItDownloadService`, ensuring multi-hour file transfers persist when the app is backgrounded.
- **Data Cap Protection**: Configurable "Download over Wi-Fi only" to prevent accidental mobile data consumption.
- **Concurrent Queue Coordinator**: Regulates parallel active downloads (1, 2, 3, or 5 connections) to prevent bandwidth saturation.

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
- **Full App Backup**: Packages catalog sites, custom user additions, favorites, complete watch history, and remote mirror configurations into a single, versioned JSON backup document.
- **One-Tap Restore**: Restores the complete configuration across devices with audit validation and error recovery.

### 6. Multi-Palette Cyberpunk & AMOLED Engine
- **Cyber Dark**: High-contrast dark violet surfaces with neon cyan (`#00F0FF`) and hot pink (`#FF007F`) accents.
- **Light Matrix**: Clean slate surfaces optimized for daylight environments.
- **AMOLED Pitch Black**: Pure `#000000` true-black surfaces designed specifically for power conservation on modern OLED displays.

---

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
│   │       │   ├── manager/CatalogSyncManager.kt# Remote sync coordinator
│   │       │   ├── parser/SiteJsonParser.kt     # Resilient JSON deserializer
│   │       │   ├── remote/HttpCatalogFetcher.kt # Ktor remote client & URL normalizer
│   │       │   └── repository/                  # SiteRepository & HistoryRepository
│   │       ├── domain/
│   │       │   ├── download/                    # DownloadRepository, DownloadTask, MediaStreamInfo
│   │       │   ├── model/SiteConfig.kt          # Immutable site domain entity
│   │       │   ├── settings/AppSettings.kt      # Central reactive preferences engine
│   │       │   └── shield/DomainMatcher.kt      # Whitelist, blacklist & domain extraction
│   │       ├── player/                          # WebPlayerController & PlatformMediaHandler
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
│   │           ├── FullscreenWebChromeClient.kt # Custom video view & fullscreen coordinator
│   │           ├── PlatformDownloader.kt        # OkHttp chunked downloader & foreground service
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
*Current test suite: **46 passing automated tests** verifying JSON parsing, URL normalization, state transitions, domain matching, and backup/restore integrity.*

### Compiling Production & Debug Builds
To build the Android Debug APK:
```bash
./kotlin build -m androidApp -p android
```
The compiled APK will be generated at:
`build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk`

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
- `ALL`
- `VIDEO_SOCIAL`
- `ANIME`
- `STREAMING`
- `CUSTOM`

---

## Proprietary License & Terms

Copyright (c) 2026 Ayoub Zulfiqar. All Rights Reserved.

**PROPRIETARY & CLOSED SOURCE SOFTWARE.**  
This software, including its source code, UI designs, documentation, and compiled binaries, is the private and confidential property of Ayoub Zulfiqar. Unauthorized copying, distribution, decompilation, modification, or commercial exploitation is strictly prohibited without explicit written permission from the copyright holder.

For complete terms, review the [LICENSE](./LICENSE) document.
