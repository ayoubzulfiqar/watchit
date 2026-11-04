package com.ayoubzulfiqar.watchit.domain.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.parser.SiteJsonParser
import com.ayoubzulfiqar.watchit.data.remote.HttpCatalogFetcher
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.TimeSource

/** Static build metadata surfaced in the UI. */
object AppInfo {
    const val NAME = "WatchIt Pro"
    const val VERSION = "2.5.0"
    const val ENGINE = "Chromium WebView + OkHttp Engine"
}

enum class PlayerMode {
    /** Load detected streams in the clutter-free in-app HTML5 player page. */
    IN_APP_CYBER,

    /** Keep playback inside the site's own embedded player. */
    WEBVIEW_EMBEDDED,

    /** Hand detected streams to an external player app (VLC, MX Player, ...). */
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
    val mirrors: List<RemoteCatalogMirror> = emptyList(),
    val preferences: SavedPreferences? = null
)

data class BackupRestoreStats(
    val sitesRestored: Int,
    val historyRestored: Int,
    val mirrorsRestored: Int,
    val preferencesRestored: Boolean = false
)

@Serializable
data class SavedPreferences(
    val isGlobalShieldEnabled: Boolean = true,
    val isAggressivePopupBlocking: Boolean = true,
    val isCosmeticFiltering: Boolean = true,
    val totalBlockedCounter: Long = 0L,
    val isAutoSniffEnabled: Boolean = true,
    val defaultPlayerMode: PlayerMode = PlayerMode.IN_APP_CYBER,
    val isBackgroundAudioEnabled: Boolean = false,
    val floatingSnifferButton: FloatingButtonMode = FloatingButtonMode.ONLY_WHEN_STREAM_FOUND,
    val autoPlayVideos: Boolean = true,
    val downloadOverWifiOnly: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val notifyOnCompletion: Boolean = true,
    val autoRetryFailedDownloads: Boolean = true,
    val customDownloadDirectory: String = "",
    val defaultUserAgentMode: UserAgentType = UserAgentType.MOBILE,
    val isHardwareAccelerationEnabled: Boolean = true,
    val isJavaScriptEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val shieldAllowlist: List<String> = emptyList(),
    val shieldBlocklist: List<String> = emptyList()
)

object AppSettings {

    private const val KEY_PREFS = "watchit_saved_preferences_payload"
    private const val KEY_MIRRORS = "watchit_saved_mirrors_payload"
    private const val PERSIST_DEBOUNCE_MS = 1500L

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

    private val lock = Any()
    private var pendingPersistJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun incrementBlockedCounter(count: Long = 1) {
        synchronized(lock) {
            totalBlockedCounter += count
            pendingPersistJob?.cancel()
            pendingPersistJob = scope.launch {
                delay(PERSIST_DEBOUNCE_MS)
                persistSettings()
            }
        }
    }

    fun resetBlockedCounter() {
        synchronized(lock) {
            totalBlockedCounter = 0L
            pendingPersistJob?.cancel()
        }
        persistSettings()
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

    /** Resolved by the platform download engine once it knows where files land. Informational. */
    var customDownloadDirectory by mutableStateOf("")
    var notifyOnCompletion by mutableStateOf(true)
    var autoRetryFailedDownloads by mutableStateOf(true)

    // 4. BROWSER & ENGINE TWEAKS
    var defaultUserAgentMode by mutableStateOf(UserAgentType.MOBILE)
    var isHardwareAccelerationEnabled by mutableStateOf(true)
    var isJavaScriptEnabled by mutableStateOf(true)

    // 5. APPEARANCE & THEME
    var themeMode by mutableStateOf(ThemeMode.LIGHT)

    // 5b. SHIELD CUSTOM RULES (hosts; suffix matched)
    var shieldAllowlist by mutableStateOf<List<String>>(emptyList())
        private set
    var shieldBlocklist by mutableStateOf<List<String>>(emptyList())
        private set

    /** Pushes the user's allow / block rules into the shield engine. */
    fun applyShieldRules() {
        com.ayoubzulfiqar.watchit.domain.shield.ShieldFilterList.setUserRules(shieldAllowlist, shieldBlocklist)
    }

    private fun cleanHostRules(raw: Collection<String>): List<String> =
        raw.map { it.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore('/').removePrefix("www.") }
            .filter { it.isNotBlank() && it.contains('.') }
            .distinct()

    fun setShieldRules(allow: Collection<String>, block: Collection<String>) {
        shieldAllowlist = cleanHostRules(allow)
        shieldBlocklist = cleanHostRules(block)
        applyShieldRules()
        persistSettings()
    }

    fun allowlistHost(host: String) {
        val clean = cleanHostRules(listOf(host))
        if (clean.isEmpty()) return
        setShieldRules(shieldAllowlist + clean, shieldBlocklist - clean.toSet())
    }

    fun blocklistHost(host: String) {
        val clean = cleanHostRules(listOf(host))
        if (clean.isEmpty()) return
        setShieldRules(shieldAllowlist - clean.toSet(), shieldBlocklist + clean)
    }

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

    val primaryMirror: RemoteCatalogMirror?
        get() = savedMirrors.firstOrNull { it.isPrimary } ?: savedMirrors.firstOrNull()

    init {
        loadPersistedSettings()
    }

    fun loadPersistedSettings() {
        try {
            val prefsStr = PlatformStorage.loadString(KEY_PREFS)
            if (!prefsStr.isNullOrBlank()) {
                val p = json.decodeFromString<SavedPreferences>(prefsStr)
                applyPreferences(p)
            }

            val mirrorsStr = PlatformStorage.loadString(KEY_MIRRORS)
            if (!mirrorsStr.isNullOrBlank()) {
                val m = json.decodeFromString<List<RemoteCatalogMirror>>(mirrorsStr)
                if (m.isNotEmpty()) {
                    savedMirrors = m
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun applyPreferences(p: SavedPreferences) {
        isGlobalShieldEnabled = p.isGlobalShieldEnabled
        isAggressivePopupBlocking = p.isAggressivePopupBlocking
        isCosmeticFiltering = p.isCosmeticFiltering
        totalBlockedCounter = p.totalBlockedCounter
        isAutoSniffEnabled = p.isAutoSniffEnabled
        defaultPlayerMode = p.defaultPlayerMode
        isBackgroundAudioEnabled = p.isBackgroundAudioEnabled
        floatingSnifferButton = p.floatingSnifferButton
        autoPlayVideos = p.autoPlayVideos
        downloadOverWifiOnly = p.downloadOverWifiOnly
        maxConcurrentDownloads = p.maxConcurrentDownloads.coerceIn(1, 8)
        customDownloadDirectory = p.customDownloadDirectory
        notifyOnCompletion = p.notifyOnCompletion
        autoRetryFailedDownloads = p.autoRetryFailedDownloads
        defaultUserAgentMode = p.defaultUserAgentMode
        isHardwareAccelerationEnabled = p.isHardwareAccelerationEnabled
        isJavaScriptEnabled = p.isJavaScriptEnabled
        themeMode = p.themeMode
        shieldAllowlist = cleanHostRules(p.shieldAllowlist)
        shieldBlocklist = cleanHostRules(p.shieldBlocklist)
        applyShieldRules()
        com.ayoubzulfiqar.watchit.presentation.theme.ThemeManager.themeMode = p.themeMode
    }

    private fun snapshotPreferences(): SavedPreferences = SavedPreferences(
        isGlobalShieldEnabled = isGlobalShieldEnabled,
        isAggressivePopupBlocking = isAggressivePopupBlocking,
        isCosmeticFiltering = isCosmeticFiltering,
        totalBlockedCounter = totalBlockedCounter,
        isAutoSniffEnabled = isAutoSniffEnabled,
        defaultPlayerMode = defaultPlayerMode,
        isBackgroundAudioEnabled = isBackgroundAudioEnabled,
        floatingSnifferButton = floatingSnifferButton,
        autoPlayVideos = autoPlayVideos,
        downloadOverWifiOnly = downloadOverWifiOnly,
        maxConcurrentDownloads = maxConcurrentDownloads,
        notifyOnCompletion = notifyOnCompletion,
        autoRetryFailedDownloads = autoRetryFailedDownloads,
        customDownloadDirectory = customDownloadDirectory,
        defaultUserAgentMode = defaultUserAgentMode,
        isHardwareAccelerationEnabled = isHardwareAccelerationEnabled,
        isJavaScriptEnabled = isJavaScriptEnabled,
        themeMode = themeMode,
        shieldAllowlist = shieldAllowlist,
        shieldBlocklist = shieldBlocklist
    )

    fun persistSettings() {
        try {
            val (payload, mirrorsToSave) = synchronized(lock) {
                Pair(snapshotPreferences(), savedMirrors)
            }
            PlatformStorage.saveString(KEY_PREFS, json.encodeToString(payload))
            PlatformStorage.saveString(KEY_MIRRORS, json.encodeToString(mirrorsToSave))
        } catch (_: Exception) {
        }
    }

    /** Applies the theme everywhere and persists it. */
    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        com.ayoubzulfiqar.watchit.presentation.theme.ThemeManager.themeMode = mode
        persistSettings()
    }

    // ---- Mirrors ------------------------------------------------------------------------------

    private fun mirrorKey(url: String): String = SiteConfig.normalizedUrlKey(HttpCatalogFetcher.normalizeUrl(url))

    fun findMirrorByUrl(url: String): RemoteCatalogMirror? {
        val key = mirrorKey(url)
        if (key.isBlank()) return null
        return savedMirrors.firstOrNull { mirrorKey(it.url) == key }
    }

    /**
     * Adds a mirror. If a mirror with the same (normalized) URL already exists it is returned
     * unchanged so repeated syncs never create duplicates.
     */
    fun addMirror(name: String, url: String): RemoteCatalogMirror? {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return null
        findMirrorByUrl(cleanUrl)?.let { return it }

        val cleanName = name.trim().ifBlank { suggestMirrorName(cleanUrl) }
        val id = "mirror_${cleanUrl.hashCode()}_${PlatformStorage.currentTimeMillis()}"
        val newMirror = RemoteCatalogMirror(
            id = id,
            name = cleanName,
            url = cleanUrl,
            isPrimary = savedMirrors.isEmpty()
        )
        savedMirrors = savedMirrors + newMirror
        persistSettings()
        return newMirror
    }

    private fun suggestMirrorName(url: String): String {
        val domain = SiteConfig.extractDomain(HttpCatalogFetcher.normalizeUrl(url))
        val file = url.substringBefore('?').substringAfterLast('/').ifBlank { "catalog" }
        return if (domain.isNotBlank()) "$domain / $file" else "Remote Mirror ${savedMirrors.size + 1}"
    }

    fun deleteMirror(id: String) {
        val removedPrimary = savedMirrors.firstOrNull { it.id == id }?.isPrimary == true
        var remaining = savedMirrors.filterNot { it.id == id }
        if (removedPrimary && remaining.isNotEmpty() && remaining.none { it.isPrimary }) {
            remaining = remaining.mapIndexed { index, m -> if (index == 0) m.copy(isPrimary = true) else m }
        }
        savedMirrors = remaining
        persistSettings()
    }

    fun setPrimaryMirror(id: String) {
        savedMirrors = savedMirrors.map {
            it.copy(isPrimary = (it.id == id))
        }
        persistSettings()
    }

    fun updateMirrorSyncInfo(id: String, count: Int) {
        val now = PlatformStorage.currentTimeMillis()
        savedMirrors = savedMirrors.map {
            if (it.id == id) {
                it.copy(lastSyncedTime = now, siteCount = count)
            } else it
        }
        persistSettings()
    }

    /**
     * Records a successful sync for [url]: updates the matching mirror's stats or creates a mirror
     * entry when the URL is new. Returns the mirror that now represents the URL.
     */
    fun recordMirrorSync(url: String, siteCount: Int): RemoteCatalogMirror? {
        val existing = findMirrorByUrl(url) ?: addMirror("", url) ?: return null
        updateMirrorSyncInfo(existing.id, siteCount)
        return savedMirrors.firstOrNull { it.id == existing.id }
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
            exportTimestamp = PlatformStorage.currentTimeMillis(),
            sites = siteRepository.getAllSites(),
            history = historyRepository.historyFlow.value,
            mirrors = savedMirrors,
            preferences = snapshotPreferences()
        )
        return json.encodeToString(payload)
    }

    fun restoreFullBackupJson(jsonString: String): Result<BackupRestoreStats> {
        return try {
            val payload = json.decodeFromString<FullBackupPayload>(jsonString.trim())
            var sitesRestored = 0
            if (payload.sites.isNotEmpty()) {
                val siteJson = SiteJsonParser.serializeSites(payload.sites)
                val res = siteRepository.importJson(siteJson)
                sitesRestored = res.getOrNull() ?: payload.sites.size
                // Favorites travel inside the site payload; re-apply them after import.
                payload.sites.filter { it.isFavorite }.forEach { site ->
                    val current = siteRepository.getSiteById(site.id)
                    if (current != null && !current.isFavorite) siteRepository.toggleFavorite(site.id)
                }
            }

            // History keeps its original timestamps and ordering (newest first).
            val historyRestored = if (payload.history.isNotEmpty()) {
                historyRepository.restoreAll(payload.history)
            } else 0

            var mirrorsRestored = 0
            if (payload.mirrors.isNotEmpty()) {
                val merged = savedMirrors.toMutableList()
                for (mirror in payload.mirrors) {
                    val key = mirrorKey(mirror.url)
                    val idx = merged.indexOfFirst { mirrorKey(it.url) == key }
                    if (idx == -1) merged.add(mirror.copy(isPrimary = false)) else merged[idx] = merged[idx].copy(
                        name = mirror.name,
                        lastSyncedTime = maxOf(merged[idx].lastSyncedTime, mirror.lastSyncedTime),
                        siteCount = if (mirror.lastSyncedTime > merged[idx].lastSyncedTime) mirror.siteCount else merged[idx].siteCount
                    )
                    mirrorsRestored++
                }
                if (merged.none { it.isPrimary } && merged.isNotEmpty()) {
                    merged[0] = merged[0].copy(isPrimary = true)
                }
                savedMirrors = merged
            }

            val prefs = payload.preferences
            if (prefs != null) {
                // Keep the running blocked-counter if it is larger than the backup's.
                applyPreferences(prefs.copy(totalBlockedCounter = maxOf(prefs.totalBlockedCounter, totalBlockedCounter)))
            }
            persistSettings()

            Result.success(
                BackupRestoreStats(
                    sitesRestored = sitesRestored,
                    historyRestored = historyRestored,
                    mirrorsRestored = mirrorsRestored,
                    preferencesRestored = prefs != null
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
