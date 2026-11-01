package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HistoryRepository {

    companion object {
        private const val KEY_HISTORY = "watchit_watch_history_list"
        private const val MAX_HISTORY_ITEMS = 300
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        private val lock = Any()

        private val _historyFlow = MutableStateFlow<List<WatchHistory>>(emptyList())
        val historyFlow: StateFlow<List<WatchHistory>> = _historyFlow.asStateFlow()

        init {
            loadPersistedHistory()
        }

        fun loadPersistedHistory() {
            try {
                val saved = PlatformStorage.loadString(KEY_HISTORY)
                if (!saved.isNullOrBlank()) {
                    val list = json.decodeFromString<List<WatchHistory>>(saved)
                    _historyFlow.value = list.take(MAX_HISTORY_ITEMS)
                }
            } catch (_: Exception) {}
        }

        fun persistHistory() {
            try {
                val listToSave = synchronized(lock) {
                    _historyFlow.value.take(MAX_HISTORY_ITEMS)
                }
                val str = json.encodeToString(listToSave)
                PlatformStorage.saveString(KEY_HISTORY, str)
            } catch (_: Exception) {}
        }
    }

    val historyFlow: StateFlow<List<WatchHistory>> = Companion.historyFlow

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
            timestamp = PlatformStorage.currentTimeMillis(),
            faviconUrl = faviconUrl,
            watchProgress = progress
        )

        _historyFlow.update { current ->
            val mutable = current.toMutableList()
            mutable.removeAll { it.videoUrl == url }
            mutable.add(0, item)
            if (mutable.size > MAX_HISTORY_ITEMS) {
                mutable.take(MAX_HISTORY_ITEMS)
            } else {
                mutable
            }
        }
        persistHistory()
    }

    fun deleteHistory(id: String) {
        _historyFlow.update { current -> current.filterNot { it.id == id } }
        persistHistory()
    }

    fun clearAll() {
        _historyFlow.update { emptyList() }
        persistHistory()
    }
}
