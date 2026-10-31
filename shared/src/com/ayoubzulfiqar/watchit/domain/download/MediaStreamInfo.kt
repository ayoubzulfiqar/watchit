package com.ayoubzulfiqar.watchit.domain.download

import kotlinx.serialization.Serializable

@Serializable
data class MediaStreamInfo(
    val url: String,
    val title: String,
    val mimeType: String? = null,
    val isSegmented: Boolean = false,
    val detectedAt: Long = System.currentTimeMillis()
)
