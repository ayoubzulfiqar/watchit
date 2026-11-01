package com.ayoubzulfiqar.watchit.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HttpCatalogFetcher {

    private val client by lazy {
        HttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 15000L
                connectTimeoutMillis = 10000L
                socketTimeoutMillis = 15000L
            }
            followRedirects = true
        }
    }

    /**
     * Normalizes raw URLs from GitHub, Google Drive, Dropbox, Pastebin to direct raw content download URLs.
     */
    fun normalizeUrl(rawUrl: String): String {
        var url = rawUrl.trim()
        if (url.isBlank()) return url

        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            url = "https://$url"
        }

        // 1. GitHub blob URL: https://github.com/user/repo/blob/branch/path/file.json
        // Convert to: https://raw.githubusercontent.com/user/repo/branch/path/file.json
        val githubBlobRegex = Regex("""^https?://github\.com/([^/]+)/([^/]+)/blob/(.+)$""", RegexOption.IGNORE_CASE)
        val githubMatch = githubBlobRegex.find(url)
        if (githubMatch != null) {
            val user = githubMatch.groupValues[1]
            val repo = githubMatch.groupValues[2]
            val rest = githubMatch.groupValues[3]
            return "https://raw.githubusercontent.com/$user/$repo/$rest"
        }

        // 2. Google Drive Share URL: https://drive.google.com/file/d/{FILE_ID}/view...
        // Convert to: https://drive.google.com/uc?export=download&id={FILE_ID}
        val driveRegex = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE)
        val driveMatch = driveRegex.find(url)
        if (driveMatch != null) {
            val fileId = driveMatch.groupValues[1]
            return "https://drive.google.com/uc?export=download&id=$fileId"
        }

        // 3. Dropbox share URL: https://www.dropbox.com/s/.../file.json?dl=0
        if (url.contains("dropbox.com", ignoreCase = true)) {
            if (url.contains("dl=0")) {
                return url.replace("dl=0", "dl=1")
            } else if (!url.contains("dl=1") && !url.contains("raw=1")) {
                val separator = if (url.contains("?")) "&" else "?"
                return "$url${separator}dl=1"
            }
        }

        // 4. Pastebin URL: https://pastebin.com/{ID} (not raw)
        val pastebinRegex = Regex("""^https?://pastebin\.com/([a-zA-Z0-9]+)$""", RegexOption.IGNORE_CASE)
        val pastebinMatch = pastebinRegex.find(url)
        if (pastebinMatch != null && !url.contains("/raw/", ignoreCase = true)) {
            val pasteId = pastebinMatch.groupValues[1]
            return "https://pastebin.com/raw/$pasteId"
        }

        return url
    }

    /**
     * Fetches raw JSON text from a remote URL.
     */
    suspend fun fetchJson(url: String): Result<String> = withContext(Dispatchers.Default) {
        try {
            val finalUrl = normalizeUrl(url)
            val response = client.get(finalUrl) {
                header("User-Agent", "Mozilla/5.0 (Linux; Android 10) WatchIt/2.0")
                header("Accept", "application/json, text/plain, */*")
            }
            if (response.status.isSuccess()) {
                val body = response.bodyAsText()
                if (body.isBlank()) {
                    Result.failure(IllegalArgumentException("Remote server returned an empty response."))
                } else {
                    Result.success(body)
                }
            } else {
                Result.failure(IllegalStateException("HTTP ${response.status.value}: ${response.status.description}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
