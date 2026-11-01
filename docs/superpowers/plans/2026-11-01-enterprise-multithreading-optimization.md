# Enterprise Multithreading, Concurrency, and Resilience Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Elevate WatchIt to enterprise-grade multithreading safety, high-throughput non-blocking concurrency, zero-leak resource lifecycles, and bulletproof crash resilience across repositories, parser, network fetcher, and embedded Android player.

**Architecture:**
- **Thread-safe state management**: Lock-protected memory structures and atomic CAS operations (`_tasks.update { ... }`, `AtomicLong`, synchronized collection mutations) in `SiteRepository`, `HistoryRepository`, and `DownloadRepository`.
- **Non-blocking asynchronous I/O**: Offload all disk read/write and network fetching to `Dispatchers.IO` with debounced persistence to eliminate disk thrashing and UI frame drops.
- **Resilient JSON parsing**: Enhance `SiteJsonParser` to seamlessly handle wrapped catalogs (`{"sites": [...]}`, `{"catalog": [...]}`, `{"data": [...]}`), sanitize malformed inputs, and parse heavy datasets on `Dispatchers.Default`.
- **Network timeout and retry policy**: Configure Ktor with explicit connection/request/socket timeouts and error handling in `HttpCatalogFetcher`.
- **Zero-leak WebView lifecycle**: Ensure full cleanup (`stopLoading()`, `loadUrl("about:blank")`, `destroy()`) on player teardown in `PlatformWebPlayer.android.kt`.

**Tech Stack:** Kotlin Multiplatform, Coroutines, StateFlow, Ktor Client with HttpTimeout, Android Jetpack Compose, Voyager Navigation, OkHttp.

---

### Task 1: Resilient `SiteJsonParser` Supporting Wrapped Catalogs & Sanitization

**Files:**
- Modify: `shared/src/com/ayoubzulfiqar/watchit/data/parser/SiteJsonParser.kt`
- Test: `shared/test/com/ayoubzulfiqar/watchit/data/parser/SiteJsonParserTest.kt`

**Steps:**
- [ ] Add tests in `SiteJsonParserTest.kt` for wrapped JSON objects: `{"sites": [...]}`, `{"catalog": [...]}`, `{"data": [...]}` and malformed JSON entries.
- [ ] Update `SiteJsonParser.kt` to inspect JSON elements; if an object contains `sites`, `catalog`, `data`, or `items`, unwrap and parse the array.
- [ ] Filter out empty/null items and sanitize missing fields with sensible fallbacks.
- [ ] Run `./kotlin test` to verify parser tests pass.

---

### Task 2: Atomic CAS & Concurrency in `DownloadRepository`

**Files:**
- Modify: `shared/src/com/ayoubzulfiqar/watchit/domain/download/DownloadRepository.kt`
- Test: `shared/test/com/ayoubzulfiqar/watchit/domain/download/DownloadRepositoryTest.kt`

**Steps:**
- [ ] Add concurrency tests simulating multiple simultaneous chunk updates and status changes across threads.
- [ ] Refactor `enqueue()`, `updateProgress()`, `updateStatus()`, `delete()`, `clearCompleted()`, and `clearAll()` to use atomic `_tasks.update { ... }`.
- [ ] Ensure `_activeCount` is updated atomically or derived without race conditions.
- [ ] Run `./kotlin test` to verify download repository tests pass.

---

### Task 3: Thread-Safe State & Debounced Persistence in `SiteRepository` & `HistoryRepository`

**Files:**
- Modify: `shared/src/com/ayoubzulfiqar/watchit/data/repository/SiteRepository.kt`
- Modify: `shared/src/com/ayoubzulfiqar/watchit/data/repository/HistoryRepository.kt`
- Test: `shared/test/com/ayoubzulfiqar/watchit/data/repository/SiteRepositoryPersistenceTest.kt`

**Steps:**
- [ ] Protect `customSites` and `favoriteIds` with a thread-safe lock / synchronization block.
- [ ] Cap history size in `HistoryRepository` (max 300 entries) and debounce disk persistence to avoid disk thrashing during rapid video/page events.
- [ ] Dispatch background storage writes to `Dispatchers.IO`.
- [ ] Run `./kotlin test` to verify persistence tests pass.

---

### Task 4: Threading & Disk I/O Throttling in `AppSettings`

**Files:**
- Modify: `shared/src/com/ayoubzulfiqar/watchit/domain/settings/AppSettings.kt`
- Test: `shared/test/com/ayoubzulfiqar/watchit/domain/settings/AppSettingsTest.kt`

**Steps:**
- [ ] In `AppSettings.kt`, use an atomic counter (`AtomicLong`) for blocked ad counts.
- [ ] Throttle/debounce `persistSettings()` so high-frequency ad blocking from Chromium background threads does not spam SharedPreferences writes.
- [ ] Safely post Compose state updates to the main dispatcher.
- [ ] Run `./kotlin test` to verify settings tests pass.

---

### Task 5: Network Timeout & Resilience in `HttpCatalogFetcher`

**Files:**
- Modify: `shared/src/com/ayoubzulfiqar/watchit/data/remote/HttpCatalogFetcher.kt`
- Test: `shared/test/com/ayoubzulfiqar/watchit/data/remote/HttpCatalogFetcherTest.kt`

**Steps:**
- [ ] Configure `HttpTimeout` on Ktor `HttpClient` (15s request/connect/socket timeouts).
- [ ] Ensure proper error mapping for timeouts, connection errors, and HTTP status codes.
- [ ] Run `./kotlin test` to verify fetcher tests pass.

---

### Task 6: Zero-Leak WebView Teardown & Lifecycle Protection in `PlatformWebPlayer.android.kt`

**Files:**
- Modify: `shared/src@android/com/ayoubzulfiqar/watchit/player/PlatformWebPlayer.android.kt`

**Steps:**
- [ ] Add `DisposableEffect` on the WebView to properly stop loading, clear history, pause timers, remove views, and call `destroy()` when navigating away.
- [ ] Safeguard against null views and ensure thread safety on JavaScript bridge callbacks.

---

### Task 7: Full Verification & Device Deployment

**Steps:**
- [ ] Run complete test suite `./kotlin test`.
- [ ] Build Android debug APK `./kotlin build -m androidApp -p android`.
- [ ] Deploy to connected device `TECNO CG6j` (`067542517D105145`).
- [ ] Verify UI and functionality via `adb shell screencap`.
- [ ] Commit changes with clear, structured git history.
