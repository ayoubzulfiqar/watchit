# Dedicated Downloads Subsystem & Background Media Streaming Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a complete, dedicated Downloads screen and background media streaming extraction subsystem in WatchIt, featuring live progress/speed tracking, pause/resume/cancel controls, background Foreground Service, and multi-tag/iframe/hidden JS player stream sniffing.

**Architecture:** A reactive KMP `DownloadRepository` exposing `StateFlow<List<DownloadTask>>` coupled with an Android `OkHttpClient` HTTP/2 Range-resumable download engine, an Android Foreground Service with live notification progress, an in-page/network `MediaStreamSniffer` capturing `<video>`, `<iframe>`, JS players, and MSE/HLS streams, and a Cyberpunk Material 3 `DownloadsScreen`.

**Tech Stack:** Kotlin 2.0.20, Compose Multiplatform 1.6.11, Voyager 1.1.0-beta02, OkHttp 4.12.0 (HTTP/2 + TLS 1.3), Kotlinx Serialization, Android Foreground Service & MediaScannerConnection.

**Spec:** [downloads_subsystem_spec.md](file:///home/sensei/.gemini/antigravity-cli/brain/979ff56b-4368-4771-b56f-f904f59497bb/downloads_subsystem_spec.md)

## Global Constraints

- **Platform Target**: Android (minSdk 26, targetSdk 34, tested on live physical TECNO CG6j, Android 12) with common code compiled for KMP (JVM/Android/iOS).
- **Process Isolation**: Downloads must survive app minimization and screen turn-off via an Android Foreground Service (`foregroundServiceType="dataSync"`).
- **Resumability**: Download engine must use HTTP `Range: bytes=X-` headers so paused or network-interrupted downloads resume without re-downloading existing bytes.
- **Bot/Cloudflare Clearance**: Engine must use `OkHttpClient` with HTTP/2 and modern TLS ciphers, carrying the page's cookies and `Referer` to avoid 403 Forbidden errors.
- **UI Aesthetic**: Match WatchIt's Cyberpunk Neon theme (Cyan `#00F0FF`, Magenta `#FF007F`, dark glass surfaces `#121620`, and high-tech typography).

## Review Focus

1. **Background Survival**: Android OS killing background download workers when user switches apps; expected: Android Foreground Service with persistent notification keeps the download alive.
2. **Resumption from Partial Bytes**: Pausing at 45% and resuming; expected: engine sends `Range: bytes=<downloaded>-` and appends to existing file rather than restarting from 0.
3. **Hidden / iframe Stream Sniffing**: Video played inside nested `<iframe>` or via JWPlayer/video.js without standard `<video>` tag; expected: network interceptor catches `.mp4` / `.m3u8` request and surfaces download action.
4. **Downloads Persistence Across Restarts**: Killing and reopening app; expected: active/paused/completed tasks persist from disk store without data loss.
5. **Storage and File Indexing**: Completed downloads appearing in phone file manager; expected: `MediaScannerConnection.scanFile` registers the file in public Downloads.

---

### Task 1: Domain Models, Stream Metadata & Reactive DownloadRepository

**Files:**
- Create: `shared/src/com/ayoubzulfiqar/watchit/domain/download/DownloadTask.kt`
- Create: `shared/src/com/ayoubzulfiqar/watchit/domain/download/MediaStreamInfo.kt`
- Create: `shared/src/com/ayoubzulfiqar/watchit/domain/download/DownloadRepository.kt`
- Test: `shared/test/com/ayoubzulfiqar/watchit/domain/download/DownloadRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED }`
  - `data class DownloadTask(val id: String, val url: String, val fileName: String, val fileSizeBytes: Long, val downloadedBytes: Long, val progressPercent: Int, val speedBytesPerSec: Long, val status: DownloadStatus, val errorReason: String?, val localFilePath: String?, val mimeType: String?, val referer: String?, val userAgent: String?, val createdAt: Long, val completedAt: Long?)`
  - `data class MediaStreamInfo(val url: String, val title: String, val mimeType: String?, val isSegmented: Boolean = false)`
  - `object DownloadRepository`:
    - `val tasks: StateFlow<List<DownloadTask>>`
    - `val activeCount: StateFlow<Int>`
    - `fun enqueue(url: String, fileName: String, referer: String?, userAgent: String?, mimeType: String?): DownloadTask`
    - `fun updateProgress(id: String, downloaded: Long, total: Long, speed: Long)`
    - `fun updateStatus(id: String, status: DownloadStatus, error: String? = null, localPath: String? = null)`
    - `fun pause(id: String)`
    - `fun resume(id: String)`
    - `fun cancel(id: String)`
    - `fun delete(id: String, deleteFile: Boolean = true)`
    - `fun clearCompleted()`

- [ ] **Step 1: Write failing unit tests in `DownloadRepositoryTest.kt`**
  Verify task creation, initial state `QUEUED`, progress percentage calculation, speed recording, status transitions (DOWNLOADING -> PAUSED -> DOWNLOADING -> COMPLETED), and completed clearing.

- [ ] **Step 2: Run test to verify it fails**
  Run: `./kotlin test`
  Expected: Missing classes or compilation failure.

- [ ] **Step 3: Implement `DownloadTask.kt`, `MediaStreamInfo.kt`, and `DownloadRepository.kt`**
  Implement models with `@Serializable`, and implement `DownloadRepository` with a thread-safe `MutableStateFlow` and JSON serialization for persistence.

- [ ] **Step 4: Run test to verify it passes**
  Run: `./kotlin test`
  Expected: PASS (all tests pass).

---

### Task 2: Android HTTP/2 Range Streaming Engine & Foreground Service

**Files:**
- Create: `androidApp/src/com/ayoubzulfiqar/watchit/service/WatchItDownloadService.kt`
- Modify: `androidApp/src/AndroidManifest.xml`
- Modify: `shared/src@android/com/ayoubzulfiqar/watchit/player/PlatformDownloader.kt`

**Interfaces:**
- Produces:
  - `WatchItDownloadService`: Android Foreground Service managing ongoing download notifications with real-time progress bars, speed text, and action intents (`ACTION_PAUSE`, `ACTION_CANCEL`).
  - `PlatformDownloader.startDownloadTask(task: DownloadTask)`: Streams with `OkHttpClient` using HTTP/2, handles `Range: bytes=<existing>-` for pause/resume, writes directly to `/sdcard/Download/<fileName>`, updates `DownloadRepository` at 500ms throttle, and triggers `MediaScannerConnection`.

- [ ] **Step 1: Declare Service and Permissions in `AndroidManifest.xml`**
  Add `<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />`, `<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />`, and register `WatchItDownloadService` with `foregroundServiceType="dataSync"`.

- [ ] **Step 2: Implement `WatchItDownloadService.kt`**
  Build notification channel `watchit_downloads` (Low importance / no sound alert for progress updates), create ongoing notification with `setProgress(100, percent, false)`, action buttons for Pause and Cancel, and stopForeground when all downloads finish.

- [ ] **Step 3: Update `PlatformDownloader.kt` with Resumable Range Engine**
  Update `PlatformDownloader` to:
  1. Enqueue task in `DownloadRepository`.
  2. Start `WatchItDownloadService` in foreground.
  3. Execute `OkHttpClient` call with `Range: bytes=${existingFile.length()}-` if file already exists partially.
  4. Stream in 64 KB chunks, updating `DownloadRepository.updateProgress` with real-time downloaded bytes, total bytes, and calculated download speed (`speedBytesPerSec`).
  5. On completion, scan file via `MediaScannerConnection` and mark status as `COMPLETED`.
  6. Support pause and cancel cancellation tokens.

- [ ] **Step 4: Verify Compilation**
  Run: `./kotlin build -m androidApp -p android`
  Expected: Build successful.

---

### Task 3: Multi-Target Media Stream Sniffer (HTML5, Embeds, iframes, JS Players & MSE)

**Files:**
- Modify: `shared/src@android/com/ayoubzulfiqar/watchit/player/ShieldWebViewClient.kt`
- Modify: `shared/src@android/com/ayoubzulfiqar/watchit/player/PlatformWebPlayer.android.kt`
- Modify: `shared/src/com/ayoubzulfiqar/watchit/presentation/screens/player/PlayerScreen.kt`

**Interfaces:**
- Produces:
  - `WatchItJsBridge.onMediaDetected(url: String, title: String, mimeType: String, isSegmented: Boolean)`
  - JS Injected Sniffer: Hooks `HTMLMediaElement.prototype.play`, `MediaSource.prototype.addSourceBuffer`, scans for `video`, `iframe`, and JS player globals (JWPlayer, VideoJS, Clappr).
  - Network Interceptor in `ShieldWebViewClient.shouldInterceptRequest`: Detects `.mp4`, `.m3u8`, `.mpd`, `.webm`, and calls back to notify detected streams.
  - `PlayerScreen`: Glowing neon "Download Video" FAB that illuminates when a stream is detected, opening a sheet to confirm download.

- [ ] **Step 1: Implement Comprehensive Media Sniffer in `ShieldWebViewClient.kt`**
  Add early injection script hooking media events and element mutations, as well as `shouldInterceptRequest` inspection for media URLs and video MIME types.

- [ ] **Step 2: Connect Bridge to Player State in `PlatformWebPlayer.android.kt`**
  Add `@JavascriptInterface fun onMediaDetected(...)` in `WatchItJsBridge` and pass callback to `PlatformWebPlayer`.

- [ ] **Step 3: Add Stream Download Button & Sheet to `PlayerScreen.kt`**
  When a stream is detected, show a pulsing Cyberpunk download button in the toolbar. Tapping it opens a bottom sheet showing video title, stream URL, resolution/mime, and a prominent "Download Now" button which invokes `DownloadRepository.enqueue(...)`.

- [ ] **Step 4: Verify Compilation**
  Run: `./kotlin build -m shared -p android`
  Expected: Build successful.

---

### Task 4: Dedicated Downloads Screen (`DownloadsScreen.kt`) & Navigation

**Files:**
- Create: `shared/src/com/ayoubzulfiqar/watchit/presentation/screens/downloads/DownloadsScreen.kt`
- Modify: `shared/src/com/ayoubzulfiqar/watchit/presentation/screens/home/HomeScreen.kt`
- Modify: `shared/src/com/ayoubzulfiqar/watchit/presentation/screens/player/PlayerScreen.kt`
- Modify: `shared/src/com/ayoubzulfiqar/watchit/presentation/theme/CyberIcons.kt`

**Interfaces:**
- Produces:
  - `class DownloadsScreen : Screen`:
    - Top App Bar with back navigation, "DOWNLOADS" title, active badge, and "Clear Completed" action.
    - Two Cyberpunk tabs: **ACTIVE (`tasks.filter { !it.status.isTerminal }`)** and **COMPLETED (`tasks.filter { it.status == COMPLETED }`)**.
    - **Active Task Card**: Clean file name, file size / downloaded amount (`145 MB / 434 MB`), animated Cyber progress bar, speed badge (`3.8 MB/s`), Pause/Resume icon button, and Cancel icon button.
    - **Completed Task Card**: Media icon, clean file name, final file size, completion time, Play action (launches file via Android `ACTION_VIEW`), Share action (`ACTION_SEND`), and Delete action (with confirmation dialog).
    - Cyberpunk empty state cards when tabs have no items.
  - `HomeScreen`: Top Bar has Downloads button with neon badge indicating active download count.
  - `PlayerScreen`: Top Bar has Downloads button with badge.

- [ ] **Step 1: Ensure Icons in `CyberIcons.kt`**
  Add or verify `Download`, `Pause`, `Play`, `Share`, `Delete`, `CheckCircle`, and `Warning` icons.

- [ ] **Step 2: Implement `DownloadsScreen.kt`**
  Build the complete Compose Multiplatform screen using `CyberTheme`, observing `DownloadRepository.tasks.collectAsState()`, with tab navigation, progress animations, speed formatters (`formatBytes`, `formatSpeed`), and platform actions for Play/Share/Delete.

- [ ] **Step 3: Wire Navigation in `HomeScreen.kt` and `PlayerScreen.kt`**
  Add the badged Downloads icon to `HomeScreen` actions (`navigator.push(DownloadsScreen())`) and `PlayerScreen` actions.

- [ ] **Step 4: Verify Unit Tests & App Build**
  Run: `./kotlin test && ./kotlin build -m androidApp -p android`
  Expected: All tests pass, APK builds cleanly.

---

### Task 5: End-to-End Device Verification

- [ ] **Step 1: Install Updated APK on Physical Phone (`TECNO CG6j`)**
  Run: `adb install -r build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk`
  Expected: `Success`.

- [ ] **Step 2: Launch App & Verify Downloads Navigation**
  Open app, verify Downloads button on `HomeScreen` with badge, tap to open `DownloadsScreen()`, inspect empty states.

- [ ] **Step 3: Trigger a Download & Verify Live Progress**
  Navigate to a video page (e.g. AnimeX / Kwik or streaming video), trigger download:
  - Verify active download appears in `DownloadsScreen` with animated progress bar, downloaded MB, total MB, and speed (`MB/s`).
  - Verify Foreground Service notification in Android notification drawer.
  - Test pause and resume.

- [ ] **Step 4: Verify Completion & Local Media Access**
  Verify task moves to "COMPLETED" tab upon reaching 100%, verify toast/notification, tap "Play" to ensure it launches playback, and verify file is in `/sdcard/Download/`.
