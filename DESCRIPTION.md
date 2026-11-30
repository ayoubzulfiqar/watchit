# WatchIt Pro

WatchIt Pro is a Kotlin Multiplatform video browser that combines a clutter-reducing web shield, a media stream sniffer, and a resilient multi-segment downloader in one Compose Multiplatform interface.

## What it does

- Browses streaming sites through a WebView with host-level ad and tracker filtering, pop-up suppression, and per-page blocking reports.
- Detects HTML5 video, iframe embeds, XHR and Fetch manifests, direct media files, HLS, and DASH streams.
- Plays streams in an in-app CyberPlayer or hands them to an external player such as VLC or MX Player.
- Downloads media with HTTP Range resume, retry and back-off, a concurrency limit, Wi-Fi-only parking, and HLS assembly with AES-128 support.
- Synchronizes catalogs from bundled assets, remote URLs, or local files, with deduplication and runtime category chips.
- Persists catalog, favorites, watch history, and settings across restarts, with full JSON backup and merge restore.

## Platform status

Android is the shipping platform with the full feature set. The JVM desktop and iOS targets are experimental catalog browsers that open sites in the system browser. They do not include the embedded player, shield, sniffer, or download engine.

## Built with

Kotlin 2.0.20, Compose Multiplatform 1.6.11, Voyager, Ktor 3.0.0, Koin 3.5.6, Kotlinx Serialization, and Kotlinx Coroutines.

## License

Proprietary and closed source. Copyright (c) 2026 Ayoub Zulfiqar. See [LICENSE](./LICENSE).
