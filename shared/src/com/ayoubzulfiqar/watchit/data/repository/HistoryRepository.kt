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
        // Seed initial history entries; starts empty for a clean slate
        _historyFlow.value = emptyList()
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
