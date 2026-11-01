package com.ayoubzulfiqar.watchit.domain.model

import androidx.compose.runtime.Immutable
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class WatchHistory(
    val id: String,
    val siteId: String,
    val siteName: String,
    val videoTitle: String,
    val videoUrl: String,
    val timestamp: Long,
    val faviconUrl: String = "",
    val watchProgress: Float = 0f
) {
    fun getRelativeTime(currentTimeMillis: Long = PlatformStorage.currentTimeMillis()): String {
        val diff = kotlin.math.max(0L, currentTimeMillis - timestamp)
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> "${days / 7}w ago"
        }
    }
}
