package com.ayoubzulfiqar.watchit.domain.download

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
    val createdAt: Long = System.currentTimeMillis(),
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
}
