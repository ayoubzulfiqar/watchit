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

        private val _historyFlow = MutableStateFlow<List<WatchHistory>>(emptyList())
        val historyFlow: StateFlow<List<WatchHistory>> = _historyFlow.asStateFlow()
        private var initialized = false

        init {
            if (!initialized) {
                initialized = true
                loadPersistedHistory()
            }
        }

        fun loadPersistedHistory() {
            try {
                val saved = PlatformStorage.loadString(KEY_HISTORY)
                if (!saved.isNullOrBlank()) {
                    val list = json.decodeFromString<List<WatchHistory>>(saved)
                    _historyFlow.value = list.sortedByDescending { it.timestamp }.take(MAX_HISTORY_ITEMS)
                }
            } catch (_: Exception) {
            }
        }

        fun persistHistory() {
            try {
                val listToSave = _historyFlow.value.take(MAX_HISTORY_ITEMS)
                val str = json.encodeToString(listToSave)
                PlatformStorage.saveString(KEY_HISTORY, str)
            } catch (_: Exception) {
            }
        }

        /** Only real web pages are worth remembering; blank/data/blob/about URLs are noise. */
        fun isRecordableUrl(url: String): Boolean {
            val lower = url.trim().lowercase()
            if (lower.isBlank()) return false
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
            if (lower == "about:blank") return false
            return true
        }
    }

    val historyFlow: StateFlow<List<WatchHistory>> = Companion.historyFlow

    fun getRecentHistory(limit: Int = 10): List<WatchHistory> {
        return _historyFlow.value.take(limit)
    }

    fun findByUrl(url: String): WatchHistory? = _historyFlow.value.find { it.videoUrl == url }

    /**
     * Records (or refreshes) a watch entry.
     *
     * @param progress playback fraction 0..1, or null to keep the previously stored progress.
     */
    fun recordWatch(
        siteId: String,
        siteName: String,
        title: String,
        url: String,
        faviconUrl: String,
        progress: Float? = null
    ) {
        if (!isRecordableUrl(url)) return
        val existing = _historyFlow.value.find { it.videoUrl == url }
        val existingId = existing?.id ?: "hist_${url.hashCode()}"
        val cleanTitle = when {
            title.isNotBlank() -> title
            existing != null && existing.videoTitle.isNotBlank() -> existing.videoTitle
            else -> "Watching on $siteName"
        }
        val effectiveProgress = (progress ?: existing?.watchProgress ?: 0f).coerceIn(0f, 1f)

        val item = WatchHistory(
            id = existingId,
            siteId = siteId,
            siteName = siteName,
            videoTitle = cleanTitle,
            videoUrl = url,
            timestamp = PlatformStorage.currentTimeMillis(),
            faviconUrl = faviconUrl,
            watchProgress = effectiveProgress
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

    /** Updates only the playback progress of an existing entry (no-op when the URL is unknown). */
    fun updateProgress(url: String, progress: Float) {
        if (!isRecordableUrl(url)) return
        val clamped = progress.coerceIn(0f, 1f)
        var changed = false
        _historyFlow.update { current ->
            val idx = current.indexOfFirst { it.videoUrl == url }
            if (idx == -1) return@update current
            val item = current[idx]
            if (kotlin.math.abs(item.watchProgress - clamped) < 0.005f) return@update current
            changed = true
            val mutable = current.toMutableList()
            mutable[idx] = item.copy(watchProgress = clamped)
            mutable
        }
        if (changed) persistHistory()
    }

    /**
     * Merges a backup list into the current history keeping original timestamps. For duplicate URLs
     * the newest entry wins. Returns the number of entries taken from [items].
     */
    fun restoreAll(items: List<WatchHistory>): Int {
        val valid = items.filter { isRecordableUrl(it.videoUrl) }
        if (valid.isEmpty()) return 0
        _historyFlow.update { current ->
            val byUrl = LinkedHashMap<String, WatchHistory>()
            for (item in current + valid) {
                val prev = byUrl[item.videoUrl]
                if (prev == null || item.timestamp >= prev.timestamp) {
                    byUrl[item.videoUrl] = item
                }
            }
            byUrl.values.sortedByDescending { it.timestamp }.take(MAX_HISTORY_ITEMS)
        }
        persistHistory()
        return valid.size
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
