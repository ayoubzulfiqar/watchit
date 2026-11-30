package com.ayoubzulfiqar.watchit.data.shield

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.remote.HttpCatalogFetcher
import com.ayoubzulfiqar.watchit.domain.shield.HostBlocklist
import com.ayoubzulfiqar.watchit.domain.shield.ShieldFilterList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FilterListSource(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val lastUpdated: Long = 0L,
    val entryCount: Int = 0,
    val lastError: String? = null
)

/**
 * Downloads, caches and compiles host filter lists (hosts / AdBlock / plain formats) into the
 * [ShieldFilterList] dynamic layer. Lists are cached as private app files and refreshed weekly.
 */
object FilterListManager {

    private const val KEY_SOURCES = "watchit_shield_filter_sources_v1"
    private const val KEY_AUTO_UPDATE = "watchit_shield_filter_auto_update"
    private const val REFRESH_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000
    private const val MAX_LIST_BYTES = 12L * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val updateMutex = Mutex()

    val defaultSources: List<FilterListSource> = listOf(
        FilterListSource(
            id = "peter_lowe",
            name = "Peter Lowe's Ad & Tracking Servers",
            url = "https://pgl.yoyo.org/adservers/serverlist.php?hosttype=hosts&showintro=0&mimetype=plaintext",
            enabled = true,
            builtIn = true
        ),
        FilterListSource(
            id = "adguard_dns",
            name = "AdGuard DNS Filter",
            url = "https://raw.githubusercontent.com/AdguardTeam/AdGuardSDNSFilter/master/Filters/filter.txt",
            enabled = true,
            builtIn = true
        ),
        FilterListSource(
            id = "stevenblack_unified",
            name = "StevenBlack Unified Hosts (ads + malware)",
            url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            enabled = false,
            builtIn = true
        )
    )

    var sources by mutableStateOf(loadSources())
        private set
    var autoUpdate by mutableStateOf(PlatformStorage.loadString(KEY_AUTO_UPDATE)?.toBooleanStrictOrNull() ?: true)
        private set
    var isUpdating by mutableStateOf(false)
        private set
    var activeEntryCount by mutableIntStateOf(0)
        private set
    var statusMessage by mutableStateOf<String?>(null)
        private set

    @Volatile
    private var cacheLoaded = false

    private fun cacheFileName(id: String) = "shield_list_$id.txt"

    private fun loadSources(): List<FilterListSource> {
        val saved = try {
            PlatformStorage.loadString(KEY_SOURCES)?.takeIf { it.isNotBlank() }?.let { json.decodeFromString<List<FilterListSource>>(it) }
        } catch (_: Exception) {
            null
        } ?: return defaultSources
        // Keep built-ins present (merge in any added in a newer version) while honouring saved state.
        val byId = saved.associateBy { it.id }.toMutableMap()
        for (d in defaultSources) {
            if (!byId.containsKey(d.id)) byId[d.id] = d
        }
        return byId.values.toList()
    }

    private fun persistSources() {
        try {
            PlatformStorage.saveString(KEY_SOURCES, json.encodeToString(sources))
        } catch (_: Exception) {
        }
    }

    fun updateAutoUpdate(enabled: Boolean) {
        autoUpdate = enabled
        PlatformStorage.saveString(KEY_AUTO_UPDATE, enabled.toString())
    }

    fun setSourceEnabled(id: String, enabled: Boolean) {
        sources = sources.map { if (it.id == id) it.copy(enabled = enabled) else it }
        persistSources()
        scope.launch {
            rebuildFromCache()
            if (enabled && sources.firstOrNull { it.id == id }?.lastUpdated == 0L) updateSource(id)
        }
    }

    fun addSource(name: String, url: String): FilterListSource? {
        val cleanUrl = HttpCatalogFetcher.normalizeUrl(url.trim())
        if (cleanUrl.isBlank()) return null
        sources.firstOrNull { it.url.equals(cleanUrl, ignoreCase = true) }?.let { return it }
        val id = "custom_${cleanUrl.hashCode()}_${PlatformStorage.currentTimeMillis()}"
        val source = FilterListSource(
            id = id,
            name = name.trim().ifBlank { cleanUrl.substringAfter("://").take(48) },
            url = cleanUrl,
            enabled = true,
            builtIn = false
        )
        sources = sources + source
        persistSources()
        scope.launch { updateSource(id) }
        return source
    }

    fun removeSource(id: String) {
        val source = sources.firstOrNull { it.id == id } ?: return
        if (source.builtIn) {
            setSourceEnabled(id, false)
            return
        }
        sources = sources.filterNot { it.id == id }
        persistSources()
        PlatformStorage.deleteAppFile(cacheFileName(id))
        scope.launch { rebuildFromCache() }
    }

    fun clearStatus() {
        statusMessage = null
    }

    /** Loads cached lists into memory (fast) and schedules a refresh when stale. Safe to call repeatedly. */
    fun initialize() {
        scope.launch {
            if (!cacheLoaded) {
                rebuildFromCache()
                cacheLoaded = true
            }
            if (autoUpdate) {
                val now = PlatformStorage.currentTimeMillis()
                val stale = sources.any { it.enabled && (now - it.lastUpdated) > REFRESH_INTERVAL_MS }
                if (stale) updateAll(force = false)
            }
        }
    }

    /** Re-reads every enabled cache file and installs the combined list. */
    suspend fun rebuildFromCache() = withContext(Dispatchers.Default) {
        val combined = HashSet<String>(65_536)
        for (source in sources) {
            if (!source.enabled) continue
            val cached = PlatformStorage.readAppFile(cacheFileName(source.id)) ?: continue
            for (line in cached.lineSequence()) {
                if (line.isNotEmpty()) combined.add(line)
            }
        }
        val list = HostBlocklist.fromDomains(combined)
        ShieldFilterList.installDynamicList(list)
        activeEntryCount = list.size
    }

    suspend fun updateAll(force: Boolean): Int {
        if (!updateMutex.tryLock()) return 0
        isUpdating = true
        var updated = 0
        val failed = mutableListOf<String>()
        try {
            val now = PlatformStorage.currentTimeMillis()
            for (source in sources.filter { it.enabled }) {
                if (!force && (now - source.lastUpdated) < REFRESH_INTERVAL_MS && source.entryCount > 0) continue
                if (fetchAndCache(source)) {
                    updated++
                } else {
                    val error = sources.firstOrNull { it.id == source.id }?.lastError ?: "update failed"
                    failed += "${source.name}: $error"
                }
            }
            rebuildFromCache()
            statusMessage = when {
                failed.isNotEmpty() -> failed.joinToString("; ")
                updated > 0 -> "Updated $updated filter list${if (updated == 1) "" else "s"} • ${activeEntryCount} hosts active"
                else -> "Filter lists are up to date • ${activeEntryCount} hosts active"
            }
        } finally {
            isUpdating = false
            updateMutex.unlock()
        }
        return updated
    }

    suspend fun updateSource(id: String): Boolean {
        val source = sources.firstOrNull { it.id == id } ?: return false
        if (!updateMutex.tryLock()) return false
        isUpdating = true
        try {
            val ok = fetchAndCache(source)
            rebuildFromCache()
            statusMessage = if (ok) "${source.name}: updated • ${activeEntryCount} hosts active" else "${source.name}: ${sources.firstOrNull { it.id == id }?.lastError ?: "update failed"}"
            return ok
        } finally {
            isUpdating = false
            updateMutex.unlock()
        }
    }

    private suspend fun fetchAndCache(source: FilterListSource): Boolean {
        val result = HttpCatalogFetcher.fetchText(source.url, maxBytes = MAX_LIST_BYTES)
        if (result.isFailure) {
            val err = result.exceptionOrNull()?.message ?: "download failed"
            sources = sources.map { if (it.id == source.id) it.copy(lastError = err) else it }
            persistSources()
            return false
        }
        val domains = withContext(Dispatchers.Default) { HostBlocklist.parseDomains(result.getOrThrow()) }
        if (domains.isEmpty()) {
            sources = sources.map { if (it.id == source.id) it.copy(lastError = "No host rules found in list") else it }
            persistSources()
            return false
        }
        val stored = PlatformStorage.writeAppFile(cacheFileName(source.id), domains.joinToString("\n"))
        sources = sources.map {
            if (it.id == source.id) it.copy(
                lastUpdated = if (stored) PlatformStorage.currentTimeMillis() else source.lastUpdated,
                entryCount = if (stored) domains.size else source.entryCount,
                lastError = if (stored) null else "Could not cache list on disk"
            ) else it
        }
        persistSources()
        return stored
    }
}
