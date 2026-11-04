package com.ayoubzulfiqar.watchit.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HttpCatalogFetcher {

    /** A site catalog is text; anything beyond this is not a catalog and would only exhaust memory. */
    private const val MAX_CATALOG_BYTES = 20L * 1024 * 1024

    private val client by lazy {
        HttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 20000L
                connectTimeoutMillis = 10000L
                socketTimeoutMillis = 20000L
            }
            followRedirects = true
            expectSuccess = false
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
            val rest = githubMatch.groupValues[3].substringBefore('?').substringBefore('#')
            return "https://raw.githubusercontent.com/$user/$repo/$rest"
        }

        // 1b. GitHub Gist page URL: https://gist.github.com/user/{id} -> raw endpoint
        val gistRegex = Regex("""^https?://gist\.github\.com/([^/]+)/([a-f0-9]+)/?$""", RegexOption.IGNORE_CASE)
        val gistMatch = gistRegex.find(url)
        if (gistMatch != null) {
            val user = gistMatch.groupValues[1]
            val id = gistMatch.groupValues[2]
            return "https://gist.githubusercontent.com/$user/$id/raw"
        }

        // 2. Google Drive Share URL: https://drive.google.com/file/d/{FILE_ID}/view...
        // Convert to: https://drive.google.com/uc?export=download&id={FILE_ID}
        val driveRegex = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE)
        val driveMatch = driveRegex.find(url)
        if (driveMatch != null) {
            val fileId = driveMatch.groupValues[1]
            return "https://drive.google.com/uc?export=download&id=$fileId"
        }
        val driveOpenRegex = Regex("""drive\.google\.com/open\?id=([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE)
        val driveOpenMatch = driveOpenRegex.find(url)
        if (driveOpenMatch != null) {
            return "https://drive.google.com/uc?export=download&id=${driveOpenMatch.groupValues[1]}"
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
     * Fetches a text resource with a hard size cap and user-facing error messages.
     */
    suspend fun fetchText(url: String, maxBytes: Long = MAX_CATALOG_BYTES): Result<String> = withContext(Dispatchers.Default) {
        try {
            val finalUrl = normalizeUrl(url)
            val response = client.get(finalUrl) {
                header("User-Agent", "Mozilla/5.0 (Linux; Android 10) WatchIt/2.5")
                header("Accept", "text/plain, application/json, */*")
            }
            if (!response.status.isSuccess()) {
                return@withContext Result.failure(
                    IllegalStateException("HTTP ${response.status.value}: ${response.status.description.ifBlank { "request failed" }}")
                )
            }

            val declaredLength = response.contentLength() ?: -1L
            if (declaredLength > maxBytes) {
                return@withContext Result.failure(IllegalStateException("Remote file is too large (${declaredLength / (1024 * 1024)} MB)."))
            }

            val body = response.bodyAsText()
            if (body.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Remote server returned an empty response."))
            }
            if (body.length > maxBytes) {
                return@withContext Result.failure(IllegalStateException("Remote file is too large."))
            }
            Result.success(body)
        } catch (e: Exception) {
            val msg = e.message ?: e::class.simpleName ?: "Network error"
            Result.failure(Exception(humanizeError(msg), e))
        }
    }

    /**
     * Fetches raw JSON text from a remote URL, rejecting HTML pages (non-raw links).
     */
    suspend fun fetchJson(url: String): Result<String> {
        val result = fetchText(url, MAX_CATALOG_BYTES)
        val body = result.getOrElse { return result }
        val head = body.trimStart().take(64).lowercase()
        if (head.startsWith("<!doctype") || head.startsWith("<html") || head.startsWith("<head")) {
            return Result.failure(
                IllegalArgumentException("The link returned a web page instead of JSON. Use a RAW / direct download link.")
            )
        }
        return Result.success(body)
    }

    private fun humanizeError(message: String): String {
        val lower = message.lowercase()
        return when {
            lower.contains("timeout") || lower.contains("timed out") -> "Connection timed out. Check your network and try again."
            lower.contains("unable to resolve host") || lower.contains("unresolvedaddress") || lower.contains("nodename") -> "Could not resolve the host. Check the URL."
            lower.contains("connection refused") -> "Connection refused by the server."
            lower.contains("ssl") || lower.contains("certificate") -> "Secure connection failed (SSL/TLS)."
            else -> message
        }
    }
}
