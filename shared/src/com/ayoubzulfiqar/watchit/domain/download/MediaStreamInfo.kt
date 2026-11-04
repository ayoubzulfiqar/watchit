package com.ayoubzulfiqar.watchit.domain.download

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import kotlinx.serialization.Serializable

@Serializable
data class MediaStreamInfo(
    val url: String,
    val title: String,
    val mimeType: String? = null,
    val isSegmented: Boolean = false,
    val detectedAt: Long = PlatformStorage.currentTimeMillis()
) {
    /** Short human label of the container / protocol for badges. */
    val formatLabel: String
        get() {
            val lowerUrl = url.lowercase().substringBefore('?')
            val mime = mimeType?.lowercase() ?: ""
            return when {
                lowerUrl.endsWith(".m3u8") || mime.contains("mpegurl") -> "HLS"
                lowerUrl.endsWith(".mpd") || mime.contains("dash") -> "DASH"
                lowerUrl.endsWith(".webm") || mime.contains("webm") -> "WEBM"
                lowerUrl.endsWith(".mkv") || mime.contains("matroska") -> "MKV"
                lowerUrl.endsWith(".ogg") || lowerUrl.endsWith(".ogv") || mime.contains("ogg") -> "OGG"
                lowerUrl.endsWith(".mov") || mime.contains("quicktime") -> "MOV"
                lowerUrl.endsWith(".m4v") -> "M4V"
                else -> "MP4"
            }
        }

    /** Best-effort file extension for saving this stream (HLS is assembled into .ts by the engine). */
    val suggestedExtension: String
        get() {
            val path = url.lowercase().substringBefore('?').substringBefore('#')
            val fromPath = path.substringAfterLast('/', "").substringAfterLast('.', "")
            if (fromPath.length in 2..4 && fromPath.all { it.isLetterOrDigit() } && fromPath != "m3u8" && fromPath != "mpd") {
                return if (fromPath == "ogg") "ogv" else fromPath
            }
            val mime = mimeType?.lowercase() ?: ""
            return when {
                mime.contains("mpegurl") || path.endsWith(".m3u8") -> "ts"
                mime.contains("webm") -> "webm"
                mime.contains("matroska") -> "mkv"
                mime.contains("ogg") -> "ogv"
                mime.contains("quicktime") -> "mov"
                else -> "mp4"
            }
        }

    val isDash: Boolean
        get() = url.lowercase().substringBefore('?').endsWith(".mpd") || (mimeType?.lowercase()?.contains("dash") == true)

    val host: String
        get() {
            var s = url.lowercase()
            val idx = s.indexOf("://")
            if (idx != -1) s = s.substring(idx + 3)
            return s.takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@').substringBefore(':')
        }
}
