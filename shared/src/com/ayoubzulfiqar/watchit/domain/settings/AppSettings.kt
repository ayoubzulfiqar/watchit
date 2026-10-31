package com.ayoubzulfiqar.watchit.domain.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ayoubzulfiqar.watchit.data.parser.SiteJsonParser
import com.ayoubzulfiqar.watchit.data.remote.HttpCatalogFetcher
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.TimeSource

enum class PlayerMode {
    IN_APP_CYBER,
    WEBVIEW_EMBEDDED,
    EXTERNAL_APP
}

enum class FloatingButtonMode {
    ALWAYS,
    ONLY_WHEN_STREAM_FOUND,
    HIDDEN
}

enum class ThemeMode {
    DARK,
    LIGHT,
    AMOLED
}

@Serializable
data class RemoteCatalogMirror(
    val id: String,
    val name: String,
    val url: String,
    val isPrimary: Boolean = false,
    val lastSyncedTime: Long = 0L,
    val siteCount: Int = 0
)

@Serializable
data class FullBackupPayload(
    val version: Int = 2,
    val exportTimestamp: Long = 0L,
    val sites: List<SiteConfig> = emptyList(),
    val history: List<WatchHistory> = emptyList(),
    val mirrors: List<RemoteCatalogMirror> = emptyList()
)

data class BackupRestoreStats(
    val sitesRestored: Int,
    val historyRestored: Int,
    val mirrorsRestored: Int
)

object AppSettings {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val siteRepository = SiteRepository()
    private val historyRepository = HistoryRepository()

    // 1. SHIELD & PRIVACY SETTINGS
    var isGlobalShieldEnabled by mutableStateOf(true)
    var isAggressivePopupBlocking by mutableStateOf(true)
    var isCosmeticFiltering by mutableStateOf(true)
    var totalBlockedCounter by mutableLongStateOf(0L)

    fun incrementBlockedCounter(count: Long = 1) {
        totalBlockedCounter += count
    }

    fun resetBlockedCounter() {
        totalBlockedCounter = 0L
    }

    // 2. VIDEO SNIFFER & STREAM PLAYER
    var isAutoSniffEnabled by mutableStateOf(true)
    var defaultPlayerMode by mutableStateOf(PlayerMode.IN_APP_CYBER)
    var isBackgroundAudioEnabled by mutableStateOf(false)
    var floatingSnifferButton by mutableStateOf(FloatingButtonMode.ONLY_WHEN_STREAM_FOUND)
    var autoPlayVideos by mutableStateOf(true)

    // 3. DOWNLOAD MANAGER SETTINGS
    var downloadOverWifiOnly by mutableStateOf(false)
    var maxConcurrentDownloads by mutableIntStateOf(3)
    var customDownloadDirectory by mutableStateOf("/sdcard/Download/WatchIt")
    var notifyOnCompletion by mutableStateOf(true)
    var autoRetryFailedDownloads by mutableStateOf(true)

    // 4. BROWSER & ENGINE TWEAKS
    var defaultUserAgentMode by mutableStateOf(UserAgentType.MOBILE)
    var isHardwareAccelerationEnabled by mutableStateOf(true)
    var isJavaScriptEnabled by mutableStateOf(true)

    // 5. APPEARANCE & THEME
    var themeMode by mutableStateOf(ThemeMode.DARK)
    var homeGridColumns by mutableIntStateOf(2)

    // 6. MULTI-MIRROR REMOTE CATALOGS
    var savedMirrors by mutableStateOf<List<RemoteCatalogMirror>>(
        listOf(
            RemoteCatalogMirror(
                id = "mirror_github_default",
                name = "GitHub Raw Catalog",
                url = "https://raw.githubusercontent.com/ayoubzulfiqar/watchit/main/shared/composeResources/files/sites.json",
                isPrimary = true
            )
        )
    )

    fun addMirror(name: String, url: String) {
        val cleanName = name.trim().ifBlank { "Remote Mirror ${savedMirrors.size + 1}" }
        val cleanUrl = url.trim()
        val id = "mirror_${cleanUrl.hashCode()}_${System.currentTimeMillis()}"
        val newMirror = RemoteCatalogMirror(
            id = id,
            name = cleanName,
            url = cleanUrl,
            isPrimary = savedMirrors.isEmpty()
        )
        savedMirrors = savedMirrors + newMirror
    }

    fun deleteMirror(id: String) {
        savedMirrors = savedMirrors.filterNot { it.id == id }
    }

    fun setPrimaryMirror(id: String) {
        savedMirrors = savedMirrors.map {
            it.copy(isPrimary = (it.id == id))
        }
    }

    fun updateMirrorSyncInfo(id: String, count: Int) {
        savedMirrors = savedMirrors.map {
            if (it.id == id) {
                it.copy(lastSyncedTime = 1730370000000L, siteCount = count)
            } else it
        }
    }

    // 7. DIAGNOSTIC NETWORK LATENCY TEST
    suspend fun testLatency(url: String): Result<Long> {
        val normalized = HttpCatalogFetcher.normalizeUrl(url)
        val timeSource = TimeSource.Monotonic
        val mark = timeSource.markNow()
        return try {
            val result = HttpCatalogFetcher.fetchJson(normalized)
            val elapsed = mark.elapsedNow().inWholeMilliseconds
            if (result.isSuccess) {
                Result.success(elapsed)
            } else {
                Result.failure(result.exceptionOrNull() ?: Exception("Failed connection"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 8. UNIFIED BACKUP & RESTORE
    fun exportFullBackupJson(): String {
        val payload = FullBackupPayload(
            version = 2,
            exportTimestamp = 1730370000000L,
            sites = siteRepository.getAllSites(),
            history = historyRepository.getRecentHistory(100),
            mirrors = savedMirrors
        )
        return json.encodeToString(payload)
    }

    fun restoreFullBackupJson(jsonString: String): Result<BackupRestoreStats> {
        return try {
            val payload = json.decodeFromString<FullBackupPayload>(jsonString)
            var sitesRestored = 0
            if (payload.sites.isNotEmpty()) {
                val siteJson = SiteJsonParser.serializeSites(payload.sites)
                val res = siteRepository.importJson(siteJson)
                sitesRestored = res.getOrNull() ?: payload.sites.size
            }

            var historyRestored = 0
            for (h in payload.history) {
                historyRepository.recordWatch(
                    siteId = h.siteId,
                    siteName = h.siteName,
                    title = h.videoTitle,
                    url = h.videoUrl,
                    faviconUrl = h.faviconUrl,
                    progress = h.watchProgress
                )
                historyRestored++
            }

            var mirrorsRestored = 0
            if (payload.mirrors.isNotEmpty()) {
                savedMirrors = payload.mirrors
                mirrorsRestored = payload.mirrors.size
            }

            Result.success(
                BackupRestoreStats(
                    sitesRestored = sitesRestored,
                    historyRestored = historyRestored,
                    mirrorsRestored = mirrorsRestored
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
