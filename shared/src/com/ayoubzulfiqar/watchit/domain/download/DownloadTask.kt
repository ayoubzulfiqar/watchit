package com.ayoubzulfiqar.watchit.domain.download

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import kotlinx.serialization.Serializable

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED;

    val isTerminal: Boolean
        get() = this == COMPLETED || this == FAILED || this == CANCELLED

    /** Tasks a user can act on to resume or retry. */
    val isResumable: Boolean
        get() = this == PAUSED || this == FAILED || this == CANCELLED
}

@Serializable
data class DownloadTask(
    val id: String,
    val url: String,
    val fileName: String,
    val fileSizeBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val progressPercent: Int = 0,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorReason: String? = null,
    val localFilePath: String? = null,
    val mimeType: String? = null,
    val referer: String? = null,
    val userAgent: String? = null,
    val createdAt: Long = PlatformStorage.currentTimeMillis(),
    val completedAt: Long? = null
) {
    val title: String
        get() = fileName.substringBeforeLast(".")

    val filePath: String
        get() = localFilePath ?: ""

    val totalBytes: Long
        get() = fileSizeBytes

    val progressFraction: Float
        get() = if (fileSizeBytes > 0) (downloadedBytes.toFloat() / fileSizeBytes.toFloat()).coerceIn(0f, 1f) else 0f

    /** True when the source is an HLS playlist that must be assembled from segments. */
    val isHlsStream: Boolean
        get() {
            val lowerUrl = url.lowercase().substringBefore('?')
            val lowerMime = mimeType?.lowercase() ?: ""
            return lowerUrl.endsWith(".m3u8") || lowerUrl.contains(".m3u8") || lowerMime.contains("mpegurl")
        }

    /** True when the source is a DASH manifest (not downloadable as a single file). */
    val isDashStream: Boolean
        get() {
            val lowerUrl = url.lowercase().substringBefore('?')
            val lowerMime = mimeType?.lowercase() ?: ""
            return lowerUrl.endsWith(".mpd") || lowerMime.contains("dash+xml")
        }

    /** Estimated remaining seconds, or -1 when unknown. */
    val etaSeconds: Long
        get() {
            if (fileSizeBytes <= 0 || speedBytesPerSec <= 0 || downloadedBytes >= fileSizeBytes) return -1L
            return (fileSizeBytes - downloadedBytes) / speedBytesPerSec
        }
}
