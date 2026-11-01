package com.ayoubzulfiqar.watchit.data.manager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.remote.HttpCatalogFetcher
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository

object CatalogSyncManager {

    private const val KEY_SYNC_URL = "watchit_sync_remote_url"
    private const val KEY_AUTO_SYNC = "watchit_auto_sync_on_launch"

    private val siteRepository = SiteRepository()

    var remoteUrl by mutableStateOf(PlatformStorage.loadString(KEY_SYNC_URL) ?: "")
    var autoSyncOnLaunch by mutableStateOf(PlatformStorage.loadString(KEY_AUTO_SYNC)?.toBooleanStrictOrNull() ?: false)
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

    /**
     * Synchronizes the site catalog from a remote JSON URL (GitHub, Google Drive, direct HTTP).
     */
    suspend fun syncFromRemote(url: String): Result<Int> {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            val err = "Please enter a valid remote JSON URL"
            lastSyncMessage = err
            lastSyncIsError = true
            return Result.failure(IllegalArgumentException(err))
        }

        isSyncing = true
        lastSyncMessage = "Fetching remote catalog..."
        lastSyncIsError = false

        val fetchResult = HttpCatalogFetcher.fetchJson(cleanUrl)
        if (fetchResult.isFailure) {
            val err = fetchResult.exceptionOrNull()?.message ?: "Failed to download remote JSON"
            isSyncing = false
            lastSyncMessage = err
            lastSyncIsError = true
            return Result.failure(IllegalStateException(err))
        }

        val jsonString = fetchResult.getOrThrow()
        val importResult = siteRepository.importJson(jsonString)
        isSyncing = false

        if (importResult.isSuccess) {
            val count = importResult.getOrNull() ?: 0
            updateRemoteUrl(cleanUrl)
            lastSyncMessage = "Successfully synced $count websites from remote!"
            lastSyncIsError = false
        } else {
            val err = importResult.exceptionOrNull()?.message ?: "Failed to parse remote JSON"
            lastSyncMessage = err
            lastSyncIsError = true
        }

        return importResult
    }

    /**
     * Imports site catalog from file content provided by the device file picker.
     */
    fun importFromFileContent(fileName: String, content: String): Result<Int> {
        if (content.isBlank()) {
            val err = "Selected file '$fileName' is empty."
            lastSyncMessage = err
            lastSyncIsError = true
            return Result.failure(IllegalArgumentException(err))
        }

        val result = siteRepository.importJson(content)
        if (result.isSuccess) {
            val count = result.getOrNull() ?: 0
            lastSyncMessage = "Successfully loaded $count sites from '$fileName'!"
            lastSyncIsError = false
        } else {
            val err = result.exceptionOrNull()?.message ?: "Failed to parse JSON from '$fileName'"
            lastSyncMessage = err
            lastSyncIsError = true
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
            lastSyncMessage = err
            lastSyncIsError = true
            return Result.failure(IllegalArgumentException(err))
        }

        val fileResult = PlatformStorage.readTextFromFile(cleanPath)
        if (fileResult.isFailure) {
            val err = fileResult.exceptionOrNull()?.message ?: "Could not read file at: $cleanPath"
            lastSyncMessage = err
            lastSyncIsError = true
            return Result.failure(fileResult.exceptionOrNull() ?: Exception(err))
        }

        val content = fileResult.getOrThrow()
        val importResult = siteRepository.importJson(content)
        if (importResult.isSuccess) {
            val count = importResult.getOrNull() ?: 0
            lastSyncMessage = "Loaded $count sites from local path: $cleanPath"
            lastSyncIsError = false
        } else {
            val err = importResult.exceptionOrNull()?.message ?: "Failed to parse JSON from: $cleanPath"
            lastSyncMessage = err
            lastSyncIsError = true
        }
        return importResult
    }

    /**
     * Clears all custom sites from the catalog.
     */
    fun clearCatalog() {
        siteRepository.clearAllCustomSites()
        lastSyncMessage = "Catalog cleared."
        lastSyncIsError = false
    }
}
