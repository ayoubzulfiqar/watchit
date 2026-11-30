package com.ayoubzulfiqar.watchit.data.manager

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.data.shield.FilterListManager
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * One-time application start-up work. Runs exactly once per process regardless of how many times
 * the home screen enters composition (navigating back home must not re-sync or re-import).
 */
object AppBootstrap {

    private const val KEY_BUNDLED_CATALOG_HASH = "watchit_bundled_catalog_hash"

    private val lock = Any()
    private var started = false
    private var running = false

    /** True once [runOnce] has been invoked in this process. */
    val hasStarted: Boolean
        get() = synchronized(lock) { started || running }

    @OptIn(ExperimentalResourceApi::class)
    suspend fun runOnce() {
        synchronized(lock) {
            if (started || running) return
            running = true
        }
        try {
            // 0. Shield: user rules, cached filter lists, then a background refresh when stale.
            try {
                AppSettings.applyShieldRules()
            } catch (_: Exception) {
            }
            try {
                FilterListManager.initialize()
            } catch (_: Exception) {
            }

            // 1. Bundled catalog: imported only when its content changed since the last import so sites
            //    the user deleted do not resurrect on every launch.
            try {
                val bytes = Res.readBytes("files/sites.json")
                val json = bytes.decodeToString()
                val trimmed = json.trim()
                if (trimmed.isNotBlank() && trimmed != "[]") {
                    val hash = trimmed.hashCode().toString()
                    val previous = PlatformStorage.loadString(KEY_BUNDLED_CATALOG_HASH)
                    if (previous != hash) {
                        val res = SiteRepository().importJson(json)
                        if (res.isSuccess) {
                            PlatformStorage.saveString(KEY_BUNDLED_CATALOG_HASH, hash)
                        }
                    }
                }
            } catch (_: Exception) {
                // Missing or unreadable bundled catalog is fine.
            }

            // 2. Remote auto-sync (explicit URL or primary mirror)
            try {
                if (CatalogSyncManager.autoSyncOnLaunch) {
                    val url = CatalogSyncManager.effectiveAutoSyncUrl
                    if (url.isNotBlank()) {
                        CatalogSyncManager.syncFromRemote(url)
                    }
                }
            } catch (_: Exception) {
            }
        } finally {
            synchronized(lock) {
                running = false
                started = true
            }
        }
    }
}
