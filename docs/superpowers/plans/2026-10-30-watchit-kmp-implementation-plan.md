# WatchIt KMP 100+ Site Engine & Native WebPlayer Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a robust, scalable Kotlin Multiplatform media aggregator and ad-shielded streaming application ("WatchIt") supporting 100+ websites (including YouTube, TikTok, Twitch, Anime portals, and custom sites) with hardware-accelerated playback and an Electric Cyber Glassmorphism UI.

**Architecture:** Shared KMP domain and Compose Multiplatform presentation layers paired with a bundled JSON catalog engine for 100+ sites and a high-performance native Android WebView engine (`WebChromeClient` + `WebViewClient`) for zero-lag playback, synchronous ad-blocking, and HTML5 video fullscreen capture.

**Tech Stack:** Kotlin 2.0.20, Compose Multiplatform 1.6.11, Voyager 1.1.0-beta02, Koin 3.6.0, Ktor 3.0.0, Kotlinx Serialization, Android Native WebView (Hardware-accelerated).

**Spec:** [2026-10-30-watchit-kmp-architecture-design.md](file:///home/sensei/Projects/multiplatform/watchit/docs/superpowers/specs/2026-10-30-watchit-kmp-architecture-design.md)

## Global Constraints

- **Platform Target**: Android (minSdk 26, targetSdk 34, primary test device: TECNO CG6j on Android 12), with shared code compiled for Multiplatform.
- **Form-Factor Responsiveness**: Fluidly adapts across portrait phone, landscape phone, and tablet/desktop form factors.
- **Domain Matching**: Must strip `www.` prefixes and match both root domains and subdomains (`.domain.com`) without throwing index out-of-bounds exceptions.
- **Form Inputs**: Injected clutter-busting CSS must never disable selection or touch on `input`, `textarea`, or `[contenteditable]`.
- **Bot/Captcha Whitelisting**: Navigation shield must always whitelist Cloudflare Turnstile, reCAPTCHA, and hCaptcha endpoints.

## Review Focus

1. **Malicious Popup Spawning**: In-page script executing `window.open` or anchor tag with `target="_blank"` navigating to an unapproved ad-tracker or phishing site; expected: blocked immediately by `shouldOverrideUrlLoading`.
2. **SPA URL Changes Without Reload**: Video portal changing episodes via `history.pushState` or `replaceState`; expected: detected by JS bridge so deep link and real document title are recorded in history.
3. **Form & Search Input Freezing**: Clutter CSS freezing input interactions; expected: user can tap and type into search bars, episode pickers, and captcha challenges normally.
4. **HTML5 Video Fullscreen Glitches**: Video player entering fullscreen; expected: native `WebChromeClient` docks custom view, rotates to landscape, and hides system bars without crashing or going blank.
5. **100+ Sites Catalog Parsing & Search Latency**: Instant query response across 100+ site entries; expected: sub-millisecond filtering with in-memory inverted index and zero UI stutter.

---

### Task 1: Domain Models, Enums & Domain Normalization Engine

**Files:**
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/domain/model/SiteConfig.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/domain/shield/DomainMatcher.kt`
- Test: `shared/src/commonTest/kotlin/com/ayoubzulfiqar/watchit/domain/shield/DomainMatcherTest.kt`

**Interfaces:**
- Produces:
  - `data class SiteConfig(val id: String, val name: String, val url: String, val domain: String, val category: SiteCategory, val logoUrl: String, val hideSelectors: List<String>, val safeCdnDomains: List<String>, val customCss: String, val customJs: String, val isAdBlockEnabled: Boolean, val userAgentType: UserAgentType, val isFavorite: Boolean, val isCustom: Boolean)`
  - `enum class SiteCategory { ALL, ANIME, VIDEO_SOCIAL, STREAMING, MATURE, CUSTOM }`
  - `enum class UserAgentType { MOBILE, DESKTOP, CUSTOM }`
  - `DomainMatcher.isHostAllowed(host: String, site: SiteConfig): Boolean`
  - `DomainMatcher.normalizeDomain(host: String): String`

- [ ] **Step 1: Write the failing unit tests for DomainMatcher and SiteConfig**
  Test domain extraction from URLs (`https://m.youtube.com/watch` -> `youtube.com`, `https://www.tiktok.com/@user` -> `tiktok.com`), subdomain matching (`cdn.animex.one` allowed for `animex.one`), foreign ad network rejection (`popads.net` rejected), and global captcha whitelist (`challenges.cloudflare.com` allowed).

- [ ] **Step 2: Run test to verify it fails**
  Run: `./kotlin test -m shared`
  Expected: Compilation failure or missing class.

- [ ] **Step 3: Implement `SiteConfig.kt` and `DomainMatcher.kt`**
  Implement models with `@Serializable`, automatic `domain` extraction helper, `effectiveFaviconUrl` property using Google favicon service fallback, and safe domain matching.

- [ ] **Step 4: Run test to verify it passes**
  Run: `./kotlin test -m shared`
  Expected: PASS.

- [ ] **Step 5: Commit**
  ```bash
  git add shared/src/commonMain shared/src/commonTest
  git commit -m "feat(domain): add SiteConfig model and DomainMatcher engine with tests"
  ```

---

### Task 2: Bundled Catalog Data & SiteRepository with Search & Persistence

**Files:**
- Create: `shared/src/commonMain/resources/sites_catalog.json`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/data/repository/SiteRepository.kt`
- Test: `shared/src/commonTest/kotlin/com/ayoubzulfiqar/watchit/data/repository/SiteRepositoryTest.kt`

**Interfaces:**
- Consumes: `SiteConfig`, `SiteCategory`, `UserAgentType` from Task 1.
- Produces:
  - `SiteRepository.loadCatalog(): List<SiteConfig>`
  - `SiteRepository.searchSites(query: String, category: SiteCategory): List<SiteConfig>`
  - `SiteRepository.toggleFavorite(siteId: String)`
  - `SiteRepository.addCustomSite(site: SiteConfig)`
  - `SiteRepository.deleteCustomSite(siteId: String)`

- [ ] **Step 1: Create `sites_catalog.json` with 100+ sites & top destinations**
  Include YouTube, TikTok, Twitch, Vimeo, Dailymotion, plus top anime portals (AnimeX, HiAnime, AniWave, KickAssAnime, Crunchyroll, GogoAnime, etc.) with pre-tuned CDN whitelists and cleaner CSS selectors.

- [ ] **Step 2: Write failing unit test for SiteRepository**
  Test catalog parsing, search by name/domain, category filtering, favorite toggling, and adding/deleting custom sites.

- [ ] **Step 3: Implement `SiteRepository`**
  Implement parsing of `sites_catalog.json`, in-memory indexing, thread-safe StateFlow / cache, and user mutation storage.

- [ ] **Step 4: Run test to verify it passes**
  Run: `./kotlin test -m shared`
  Expected: PASS.

- [ ] **Step 5: Commit**
  ```bash
  git add shared/src/commonMain/resources shared/src/commonMain/kotlin shared/src/commonTest
  git commit -m "feat(catalog): add bundled sites_catalog.json and SiteRepository"
  ```

---

### Task 3: Watch History Engine & Deep-Link Resumption

**Files:**
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/domain/model/WatchHistory.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/data/repository/HistoryRepository.kt`
- Test: `shared/src/commonTest/kotlin/com/ayoubzulfiqar/watchit/data/repository/HistoryRepositoryTest.kt`

**Interfaces:**
- Consumes: `SiteConfig` from Task 1.
- Produces:
  - `data class WatchHistory(val id: String, val siteId: String, val siteName: String, val videoTitle: String, val videoUrl: String, val timestamp: Long, val faviconUrl: String)`
  - `HistoryRepository.getRecentHistory(limit: Int = 10): List<WatchHistory>`
  - `HistoryRepository.recordWatch(siteId: String, siteName: String, title: String, url: String, faviconUrl: String)`
  - `HistoryRepository.deleteHistory(id: String)`
  - `HistoryRepository.clearAll()`

- [ ] **Step 1: Write failing unit test for HistoryRepository**
  Test recording visits, deduplication/updating existing video URLs, retrieving latest sorted by timestamp, and deleting single or all history entries.

- [ ] **Step 2: Implement `HistoryRepository`**
  Implement persistent watch history management with JSON disk storage or atomic multiplatform repository.

- [ ] **Step 3: Run test to verify it passes**
  Run: `./kotlin test -m shared`
  Expected: PASS.

- [ ] **Step 4: Commit**
  ```bash
  git add shared/src/commonMain shared/src/commonTest
  git commit -m "feat(history): implement WatchHistory model and HistoryRepository"
  ```

---

### Task 4: Electric Cyber Glassmorphism UI Components & Theming

**Files:**
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/theme/CyberTheme.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/components/SiteCard.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/components/ContinueWatchingRail.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/components/CategoryFilterRow.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/components/AddSiteDialog.kt`

**Interfaces:**
- Consumes: `SiteConfig`, `SiteCategory`, `WatchHistory` from Tasks 1-3.
- Produces:
  - `CyberTheme(content: @Composable () -> Unit)`
  - `@Composable fun SiteCard(site: SiteConfig, onOpen: () -> Unit, onToggleFavorite: () -> Unit, onLongClick: () -> Unit)`
  - `@Composable fun ContinueWatchingRail(history: List<WatchHistory>, onResume: (WatchHistory) -> Unit)`
  - `@Composable fun CategoryFilterRow(selectedCategory: SiteCategory, onSelect: (SiteCategory) -> Unit)`
  - `@Composable fun AddSiteDialog(onDismiss: () -> Unit, onAdd: (SiteConfig) -> Unit)`

- [ ] **Step 1: Implement `CyberTheme.kt`**
  Implement Obsidian OLED background (`#08080C`), frosted card surfaces (`#12121A`), Electric Cyan (`#00E5FF`), Cyber Purple (`#A855F7`), Neon Alert (`#FF2E63`), and typography.

- [ ] **Step 2: Implement `SiteCard.kt`**
  Build frosted card with high-res favicon loading, category pill, favorite star badge, and ripple feedback.

- [ ] **Step 3: Implement `ContinueWatchingRail.kt`**
  Horizontal hero rail with episode title, site name badge, relative time indicator, and 1-tap play icon.

- [ ] **Step 4: Implement `CategoryFilterRow.kt` and `AddSiteDialog.kt`**
  Filter chips with active gradient glow and a sleek modal dialog to register custom sites.

- [ ] **Step 5: Commit**
  ```bash
  git add shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/
  git commit -m "feat(ui): add Electric Cyber Glassmorphism design tokens and components"
  ```

---

### Task 5: HomeScreen (Search, Category Filtering, Hero Rail & Management)

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/screens/home/HomeScreen.kt`

**Interfaces:**
- Consumes: Components from Task 4, `SiteRepository` from Task 2, `HistoryRepository` from Task 3.
- Produces:
  - `class HomeScreen : Screen` navigating to `PlayerScreen` and `HistoryScreen`.

- [ ] **Step 1: Implement `HomeScreen.kt`**
  Assemble top app bar with brand title & glowing bolt, Continue Watching hero rail, search text field with clear button, category filter chips, adaptive 2-to-4 column grid of `SiteCard`s, empty search state, and custom site management bottom sheet.

- [ ] **Step 2: Verify HomeScreen compiles cleanly**
  Run: `./kotlin build -m shared -p android`
  Expected: PASS.

- [ ] **Step 3: Commit**
  ```bash
  git add shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/screens/home/HomeScreen.kt
  git commit -m "feat(home): assemble HomeScreen with hero rail, search, and responsive grid"
  ```

---

### Task 6: Native Android Hardware-Accelerated WebView Player & Ad-Shield Engine

**Files:**
- Create: `shared/src/androidMain/kotlin/com/ayoubzulfiqar/watchit/player/AndroidWebPlayer.kt`
- Create: `shared/src/androidMain/kotlin/com/ayoubzulfiqar/watchit/player/ShieldWebViewClient.kt`
- Create: `shared/src/androidMain/kotlin/com/ayoubzulfiqar/watchit/player/FullscreenWebChromeClient.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/components/FloatingControlBar.kt`
- Create: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/components/ShieldStatsModal.kt`

**Interfaces:**
- Consumes: `SiteConfig`, `DomainMatcher` from Task 1, `HistoryRepository` from Task 3.
- Produces:
  - `@Composable expect/actual fun PlatformWebPlayer(site: SiteConfig, initialUrl: String?, onUrlChange: (String, String) -> Unit, ...)`
  - `FullscreenWebChromeClient` handling `onShowCustomView` / `onHideCustomView` with landscape orientation lock.
  - `ShieldWebViewClient` enforcing `isHostAllowed`, dropping ad networks synchronously, and injecting clutter-busting CSS/JS.
  - `@Composable fun FloatingControlBar(...)`

- [ ] **Step 1: Implement `FullscreenWebChromeClient`**
  Support video fullscreen docking, system bar hiding, and `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` rotation.

- [ ] **Step 2: Implement `ShieldWebViewClient`**
  Implement `shouldOverrideUrlLoading` (navigation shield), `shouldInterceptRequest` (ad-network dropping), `onPageFinished` (CSS clutter injection with form-input exemption), and JS bridge channel for SPA URL detection.

- [ ] **Step 3: Implement `PlatformWebPlayer` in `androidMain`**
  Embed hardware-accelerated Android `WebView` via `AndroidView` with keep-screen-on wakelock and top progress bar.

- [ ] **Step 4: Implement `FloatingControlBar.kt` and `ShieldStatsModal.kt`**
  Build frosted floating pill with Back, Forward, Reload, Desktop Mode switch, Shield stats dialog, and Close button.

- [ ] **Step 5: Commit**
  ```bash
  git add shared/src/androidMain shared/src/commonMain
  git commit -m "feat(player): implement native Android hardware-accelerated WebView engine with ad shield"
  ```

---

### Task 7: PlayerScreen & HistoryScreen Integration

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/screens/player/PlayerScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/presentation/screens/history/HistoryScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/ayoubzulfiqar/watchit/App.kt`

**Interfaces:**
- Consumes: `PlatformWebPlayer` from Task 6, `HomeScreen` from Task 5, `HistoryRepository` from Task 3.

- [ ] **Step 1: Implement `PlayerScreen.kt`**
  Integrate `PlatformWebPlayer` with floating controls, title/URL change callbacks connecting to `HistoryRepository`, error retry overlay, and close handler.

- [ ] **Step 2: Implement `HistoryScreen.kt`**
  Group watch history by date, provide 1-tap playback resumption, swipe-to-delete with Undo snackbar, and "Clear All" action.

- [ ] **Step 3: Update `App.kt` with Koin modules and navigation transitions**
  Provide singletons for `SiteRepository` and `HistoryRepository` and smooth Voyager transitions.

- [ ] **Step 4: Build shared module for Android platform**
  Run: `./kotlin build -m shared -p android`
  Expected: PASS.

- [ ] **Step 5: Commit**
  ```bash
  git add shared/src/commonMain
  git commit -m "feat(screens): integrate PlayerScreen and HistoryScreen into App navigation"
  ```

---

### Task 8: End-to-End Build & Validation on Attached Physical Device

**Files:**
- Modify: `androidApp/src/AndroidManifest.xml` (Ensure Internet, AccessNetworkState, and HardwareAcceleration are declared)

**Validation Targets:**
- Physical device: **TECNO CG6j (Android 12)** via ADB (`067542517D105145`).

- [ ] **Step 1: Check `AndroidManifest.xml` and permissions**
  Verify `android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE`, and `android:hardwareAccelerated="true"`.

- [ ] **Step 2: Build the Android Application package**
  Run: `./kotlin build -m androidApp -p android`
  Expected: Build successful with APK output.

- [ ] **Step 3: Deploy APK to the attached physical device**
  Run: `adb -s 067542517D105145 install -r build/androidApp/.../app.apk`
  Expected: Success.

- [ ] **Step 4: Launch WatchIt on device and verify UI**
  Run: `adb -s 067542517D105145 shell am start -n com.ayoubzulfiqar.watchit/.MainActivity`
  Capture screenshot: `adb -s 067542517D105145 shell screencap -p /sdcard/watchit_home.png && adb pull /sdcard/watchit_home.png`
  Verify: Obsidian OLED theme, hero rail, search bar, and site cards render crisply.

- [ ] **Step 5: Test video playback & ad-shielding (YouTube, TikTok, and Anime stream)**
  Open YouTube and Anime stream, verify video playback, test fullscreen landscape rotation, and verify history recording.

- [ ] **Step 6: Final Commit & Tag**
  ```bash
  git add androidApp
  git commit -m "feat: complete end-to-end WatchIt application build and device verification"
  ```
