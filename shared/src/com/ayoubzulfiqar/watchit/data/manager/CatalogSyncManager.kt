package com.ayoubzulfiqar.watchit.data.manager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.remote.HttpCatalogFetcher
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CatalogSyncManager {

    private const val KEY_SYNC_URL = "watchit_sync_remote_url"
    private const val KEY_AUTO_SYNC = "watchit_auto_sync_on_launch"
    private const val KEY_LAST_SYNC_TIME = "watchit_last_remote_sync_time"

    private val siteRepository = SiteRepository()

    var remoteUrl by mutableStateOf(PlatformStorage.loadString(KEY_SYNC_URL) ?: "")
    var autoSyncOnLaunch by mutableStateOf(PlatformStorage.loadString(KEY_AUTO_SYNC)?.toBooleanStrictOrNull() ?: false)
    var lastRemoteSyncTime by mutableStateOf(PlatformStorage.loadString(KEY_LAST_SYNC_TIME)?.toLongOrNull() ?: 0L)
    var isSyncing by mutableStateOf(false)
    var lastSyncMessage by mutableStateOf<String?>(null)
    var lastSyncIsError by mutableStateOf(false)

    fun updateRemoteUrl(url: String) {
        remoteUrl = url
        PlatformStorage.saveString(KEY_SYNC_URL, url)
    }

    fun updateAutoSync(enabled: Boolean) {
        autoSyncOnLaunch = enabled
        PlatformStorage.saveString(KEY_AUTO_SYNC, enabled.toString())
    }

    fun clearMessage() {
        lastSyncMessage = null
        lastSyncIsError = false
    }

    fun postMessage(message: String, isError: Boolean = false) {
        lastSyncMessage = message
        lastSyncIsError = isError
    }

    /** The URL used for automatic sync on launch: the explicit remote URL, else the primary mirror. */
    val effectiveAutoSyncUrl: String
        get() = remoteUrl.ifBlank { AppSettings.primaryMirror?.url ?: "" }

    /**
     * Synchronizes the site catalog from a remote JSON URL (GitHub, Google Drive, direct HTTP).
     * On success the matching mirror entry is updated (or created) with the sync time and count.
     */
    suspend fun syncFromRemote(url: String): Result<Int> {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            val err = "Please enter a valid remote JSON URL"
            postMessage(err, isError = true)
            return Result.failure(IllegalArgumentException(err))
        }
        if (isSyncing) {
            return Result.failure(IllegalStateException("A sync is already in progress"))
        }

        isSyncing = true
        postMessage("Fetching remote catalog...")

        try {
            val fetchResult = HttpCatalogFetcher.fetchJson(cleanUrl)
            if (fetchResult.isFailure) {
                val err = fetchResult.exceptionOrNull()?.message ?: "Failed to download remote JSON"
                postMessage(err, isError = true)
                return Result.failure(IllegalStateException(err))
            }

            val jsonString = fetchResult.getOrThrow()
            val importResult = withContext(Dispatchers.Default) { siteRepository.importJson(jsonString) }

            if (importResult.isSuccess) {
                val count = importResult.getOrNull() ?: 0
                updateRemoteUrl(cleanUrl)
                lastRemoteSyncTime = PlatformStorage.currentTimeMillis()
                PlatformStorage.saveString(KEY_LAST_SYNC_TIME, lastRemoteSyncTime.toString())
                AppSettings.recordMirrorSync(cleanUrl, count)
                postMessage("Successfully synced $count websites from remote!")
            } else {
                val err = importResult.exceptionOrNull()?.message ?: "Failed to parse remote JSON"
                postMessage(err, isError = true)
            }
            return importResult
        } finally {
            isSyncing = false
        }
    }

    /**
     * Imports site catalog from file content provided by the device file picker.
     */
    fun importFromFileContent(fileName: String, content: String): Result<Int> {
        if (content.isBlank()) {
            val err = "Selected file '$fileName' is empty."
            postMessage(err, isError = true)
            return Result.failure(IllegalArgumentException(err))
        }

        val result = siteRepository.importJson(content)
        if (result.isSuccess) {
            val count = result.getOrNull() ?: 0
            postMessage("Successfully loaded $count sites from '$fileName'!")
        } else {
            val err = result.exceptionOrNull()?.message ?: "Failed to parse JSON from '$fileName'"
            postMessage(err, isError = true)
        }
        return result
    }

    /**
     * Loads site catalog from a direct local device file path.
     */
    fun importFromLocalPath(path: String): Result<Int> {
        val cleanPath = path.trim()
        if (cleanPath.isBlank()) {
            val err = "Please specify a local file path"
            postMessage(err, isError = true)
            return Result.failure(IllegalArgumentException(err))
        }

        val fileResult = PlatformStorage.readTextFromFile(cleanPath)
        if (fileResult.isFailure) {
            val err = fileResult.exceptionOrNull()?.message ?: "Could not read file at: $cleanPath"
            postMessage(err, isError = true)
            return Result.failure(fileResult.exceptionOrNull() ?: Exception(err))
        }

        val content = fileResult.getOrThrow()
        val importResult = siteRepository.importJson(content)
        if (importResult.isSuccess) {
            val count = importResult.getOrNull() ?: 0
            postMessage("Loaded $count sites from local path: $cleanPath")
        } else {
            val err = importResult.exceptionOrNull()?.message ?: "Failed to parse JSON from: $cleanPath"
            postMessage(err, isError = true)
        }
        return importResult
    }

    /**
     * Clears all custom sites from the catalog.
     */
    fun clearCatalog() {
        siteRepository.clearAllCustomSites()
        postMessage("Catalog cleared.")
    }
}
