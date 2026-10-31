package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class HistoryRepository {

    private val _historyFlow = MutableStateFlow<List<WatchHistory>>(emptyList())
    val historyFlow: StateFlow<List<WatchHistory>> = _historyFlow.asStateFlow()

    init {
        // Seed initial history entries for testing Continue Watching rail
        val now = 1730370000000L
        _historyFlow.value = listOf(
            WatchHistory(
                id = "hist_1",
                siteId = "youtube",
                siteName = "YouTube",
                videoTitle = "Kotlin Multiplatform in 2026",
                videoUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                timestamp = now - (25 * 60 * 1000L), // 25m ago
                faviconUrl = "https://www.google.com/s2/favicons?domain=youtube.com&sz=128",
                watchProgress = 0.65f
            ),
            WatchHistory(
                id = "hist_2",
                siteId = "animex",
                siteName = "AnimeX",
                videoTitle = "Jujutsu Kaisen Season 3 - Episode 4",
                videoUrl = "https://animex.one/watch/jjk-s3-ep4",
                timestamp = now - (3 * 3600 * 1000L), // 3h ago
                faviconUrl = "https://www.google.com/s2/favicons?domain=animex.one&sz=128",
                watchProgress = 0.82f
            ),
            WatchHistory(
                id = "hist_3",
                siteId = "tiktok",
                siteName = "TikTok",
                videoTitle = "Trending Anime Edits & Animations",
                videoUrl = "https://www.tiktok.com/@anime/video/12345",
                timestamp = now - (18 * 3600 * 1000L), // 18h ago
                faviconUrl = "https://www.google.com/s2/favicons?domain=tiktok.com&sz=128",
                watchProgress = 0.30f
            )
        )
    }

    fun getRecentHistory(limit: Int = 10): List<WatchHistory> {
        return _historyFlow.value.take(limit)
    }

    fun recordWatch(
        siteId: String,
        siteName: String,
        title: String,
        url: String,
        faviconUrl: String,
        progress: Float = 0f
    ) {
        if (url.isBlank()) return
        val cleanTitle = if (title.isNotBlank()) title else "Watching on $siteName"
        val existingId = _historyFlow.value.find { it.videoUrl == url }?.id
            ?: "hist_${url.hashCode()}"

        val item = WatchHistory(
            id = existingId,
            siteId = siteId,
            siteName = siteName,
            videoTitle = cleanTitle,
            videoUrl = url,
            timestamp = 1730370000000L, // Current timestamp
            faviconUrl = faviconUrl,
            watchProgress = progress
        )

        _historyFlow.update { current ->
            val mutable = current.toMutableList()
            mutable.removeAll { it.videoUrl == url }
            mutable.add(0, item)
            mutable
        }
    }

    fun deleteHistory(id: String) {
        _historyFlow.update { current -> current.filterNot { it.id == id } }
    }

    fun clearAll() {
        _historyFlow.update { emptyList() }
    }
}
