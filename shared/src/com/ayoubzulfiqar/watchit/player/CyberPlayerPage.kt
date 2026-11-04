package com.ayoubzulfiqar.watchit.player

import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo

/**
 * Generates the clutter-free in-app player page ("CyberPlayer") shown when the user opens a
 * detected stream directly. It is loaded into the WebView with the originating site as base URL so
 * the stream request carries the right Referer / cookies.
 */
object CyberPlayerPage {

    private fun escapeAttr(value: String): String = value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun escapeText(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    fun build(stream: MediaStreamInfo, accentHex: String = "#00E5FF"): String {
        val safeUrl = escapeAttr(stream.url)
        val safeTitle = escapeText(stream.title.ifBlank { "WatchIt Stream" })
        val mime = stream.mimeType?.takeIf { it.isNotBlank() && !it.contains("mpegurl", ignoreCase = true) }
        val sourceTag = if (mime != null) {
            "<source src=\"$safeUrl\" type=\"${escapeAttr(mime)}\">"
        } else {
            "<source src=\"$safeUrl\">"
        }
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>$safeTitle</title>
<style>
  html, body { margin: 0; height: 100%; background: #050507; color: #f0f2f8; font-family: -apple-system, Roboto, "Segoe UI", sans-serif; }
  .wrap { display: flex; flex-direction: column; height: 100%; }
  .stage { flex: 1; display: flex; align-items: center; justify-content: center; background: #000; }
  video { width: 100%; max-height: 100%; outline: none; background: #000; }
  .bar { padding: 10px 14px calc(10px + env(safe-area-inset-bottom)); border-top: 1px solid #1c1c26; background: #0a0a0f; }
  .title { font-size: 14px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .meta { margin-top: 4px; font-size: 11px; color: #8a8fa3; display: flex; gap: 8px; align-items: center; }
  .badge { color: $accentHex; border: 1px solid $accentHex; border-radius: 6px; padding: 1px 6px; font-weight: 700; letter-spacing: .5px; }
  .err { display: none; padding: 16px; text-align: center; color: #ff2e63; font-size: 13px; }
</style>
</head>
<body>
<div class="wrap">
  <div class="stage">
    <video id="v" controls autoplay playsinline preload="auto" controlsList="nodownload">
      $sourceTag
    </video>
  </div>
  <div id="err" class="err">This stream could not be played in the CyberPlayer. Try the external player or download it.</div>
  <div class="bar">
    <div class="title">$safeTitle</div>
    <div class="meta"><span class="badge">${stream.formatLabel}</span><span>WatchIt CyberPlayer</span></div>
  </div>
</div>
<script>
  (function () {
    var v = document.getElementById('v');
    var err = document.getElementById('err');
    v.addEventListener('error', function () { err.style.display = 'block'; });
    v.addEventListener('timeupdate', function () {
      if (window.WatchItBridge && window.WatchItBridge.onPlaybackProgress && v.duration > 0) {
        if (!v._lastReport || Date.now() - v._lastReport > 5000) {
          v._lastReport = Date.now();
          try { window.WatchItBridge.onPlaybackProgress(v.currentTime, v.duration); } catch (e) {}
        }
      }
    });
    var p = v.play();
    if (p && p.catch) { p.catch(function () {}); }
  })();
</script>
</body>
</html>
""".trimIndent()
    }
}
