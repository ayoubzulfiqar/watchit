package com.ayoubzulfiqar.watchit.player

import com.ayoubzulfiqar.watchit.domain.download.DownloadTask
import com.ayoubzulfiqar.watchit.domain.download.hls.HlsKey
import com.ayoubzulfiqar.watchit.domain.download.hls.HlsPlaylistParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Assembles an HLS stream (master or media playlist) into a single local file.
 *
 * Supports: master -> best rendition selection, relative URIs, `EXT-X-MAP` init segments (fMP4),
 * `EXT-X-BYTERANGE`, AES-128 segment encryption (explicit or sequence-derived IV) and per-segment
 * retries. Live playlists (no `EXT-X-ENDLIST`) and SAMPLE-AES/DRM streams are rejected up front.
 */
object HlsDownloadEngine {

    class HlsException(message: String) : IOException(message)

    private const val SEGMENT_ATTEMPTS = 4
    private const val PROGRESS_INTERVAL_MS = 600L

    suspend fun download(
        task: DownloadTask,
        directory: File,
        client: OkHttpClient,
        headers: Map<String, String>,
        onOutputDecided: (File) -> Unit,
        onProgress: (downloadedBytes: Long, estimatedTotalBytes: Long, speedBytesPerSec: Long) -> Unit
    ): File {
        val playlistText = fetchText(client, task.url, headers)
            ?: throw HlsException("Could not fetch the HLS playlist.")
        if (!HlsPlaylistParser.isPlaylist(playlistText)) {
            throw HlsException("The URL did not return an HLS playlist (#EXTM3U missing).")
        }

        var mediaUrl = task.url
        var mediaText = playlistText
        if (HlsPlaylistParser.isMasterPlaylist(playlistText)) {
            val variants = HlsPlaylistParser.parseMaster(playlistText, task.url)
            val best = HlsPlaylistParser.pickBestVariant(variants)
                ?: throw HlsException("The master playlist lists no renditions.")
            mediaUrl = best.url
            mediaText = fetchText(client, mediaUrl, headers)
                ?: throw HlsException("Could not fetch the selected rendition playlist.")
        }

        val playlist = HlsPlaylistParser.parseMedia(mediaText, mediaUrl)
        if (playlist.segments.isEmpty()) throw HlsException("The playlist contains no media segments.")
        if (playlist.isLive) throw HlsException("Live streams cannot be downloaded (playlist has no end marker).")
        if (playlist.hasUnsupportedEncryption) throw HlsException("This stream uses DRM / SAMPLE-AES encryption which cannot be saved.")

        val extension = if (playlist.isFragmentedMp4) "mp4" else "ts"
        val rawBaseName = task.fileName.substringBeforeLast('.').ifBlank { "stream" }
        val baseName = PlatformDownloader.sanitizeFileName(rawBaseName)
        val output = resolveOutputFile(directory, baseName, extension, task.localFilePath)
        onOutputDecided(output)

        val keyCache = HashMap<String, ByteArray>()
        val byteRangeCursor = HashMap<String, Long>()
        val totalSegments = playlist.segments.size
        var written = 0L
        var bytesSinceTick = 0L
        var lastTick = System.currentTimeMillis()

        FileOutputStream(output, false).buffered(256 * 1024).use { out ->
            playlist.initSegmentUrl?.let { initUrl ->
                currentCoroutineContext().ensureActive()
                val bytes = fetchBytesWithRetry(
                    client, initUrl, headers,
                    playlist.initSegmentByteRangeLength,
                    playlist.initSegmentByteRangeOffset
                )
                out.write(bytes)
                written += bytes.size
            }

            playlist.segments.forEachIndexed { index, segment ->
                currentCoroutineContext().ensureActive()

                val rangeOffset = segment.byteRangeLength?.let { length ->
                    val offset = segment.byteRangeOffset ?: (byteRangeCursor[segment.url] ?: 0L)
                    byteRangeCursor[segment.url] = offset + length
                    offset
                }
                var bytes = fetchBytesWithRetry(client, segment.url, headers, segment.byteRangeLength, rangeOffset)

                val key = segment.key
                if (key != null && key.isAes128) {
                    val keyBytes = resolveKey(client, key, headers, keyCache)
                    bytes = decryptAes128Cbc(bytes, keyBytes, resolveIv(key, segment.sequence))
                }

                out.write(bytes)
                written += bytes.size
                bytesSinceTick += bytes.size

                val now = System.currentTimeMillis()
                val elapsed = now - lastTick
                if (elapsed >= PROGRESS_INTERVAL_MS || index == totalSegments - 1) {
                    val speed = if (elapsed > 0) bytesSinceTick * 1000 / elapsed else 0L
                    val estimatedTotal = written * totalSegments / (index + 1)
                    onProgress(written, estimatedTotal, speed)
                    lastTick = now
                    bytesSinceTick = 0L
                }
            }
            out.flush()
        }
        return output
    }

    private fun resolveOutputFile(directory: File, baseName: String, extension: String, existingPath: String?): File {
        if (!existingPath.isNullOrBlank()) {
            val existing = File(existingPath)
            if (existing.parentFile?.exists() == true) return existing
        }
        var candidate = File(directory, "$baseName.$extension")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(directory, "${baseName}_$counter.$extension")
            counter++
        }
        return candidate
    }

    private fun buildRequest(url: String, headers: Map<String, String>, rangeLength: Long?, rangeOffset: Long?): Request {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> if (v.isNotBlank()) builder.header(k, v) }
        if (rangeLength != null && rangeOffset != null) {
            builder.header("Range", "bytes=$rangeOffset-${rangeOffset + rangeLength - 1}")
        }
        return builder.build()
    }

    private fun fetchText(client: OkHttpClient, url: String, headers: Map<String, String>): String? {
        repeat(3) { attempt ->
            try {
                client.newCall(buildRequest(url, headers, null, null)).execute().use { response ->
                    if (response.isSuccessful) {
                        return response.body?.string()
                    }
                    if (response.code in 400..499) throw HlsException("HTTP ${response.code} fetching playlist")
                }
            } catch (e: HlsException) {
                throw e
            } catch (_: IOException) {
            }
            Thread.sleep(400L * (attempt + 1))
        }
        return null
    }

    private suspend fun fetchBytesWithRetry(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>,
        rangeLength: Long?,
        rangeOffset: Long?
    ): ByteArray {
        var lastError: IOException? = null
        for (attempt in 1..SEGMENT_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            try {
                client.newCall(buildRequest(url, headers, rangeLength, rangeOffset)).execute().use { response ->
                    if (response.isSuccessful) {
                        if (rangeLength != null && rangeOffset != null) {
                            if (response.code != 206) {
                                throw HlsException("Byte range request returned HTTP ${response.code}, expected 206")
                            }
                            val bytes = response.body?.bytes() ?: ByteArray(0)
                            if (bytes.size.toLong() != rangeLength) {
                                throw HlsException("Byte range returned ${bytes.size} bytes, expected $rangeLength")
                            }
                            return bytes
                        }
                        return response.body?.bytes() ?: ByteArray(0)
                    }
                    if (response.code in 400..499 && response.code != 429) {
                        throw HlsException("Segment request failed with HTTP ${response.code}")
                    }
                    lastError = IOException("HTTP ${response.code}")
                }
            } catch (e: HlsException) {
                throw e
            } catch (e: IOException) {
                lastError = e
            }
            delay(700L * attempt)
        }
        throw HlsException("Segment download failed after $SEGMENT_ATTEMPTS attempts: ${lastError?.message ?: "network error"}")
    }

    private suspend fun resolveKey(
        client: OkHttpClient,
        key: HlsKey,
        headers: Map<String, String>,
        cache: MutableMap<String, ByteArray>
    ): ByteArray {
        val uri = key.uri ?: throw HlsException("Encrypted segment without a key URI.")
        cache[uri]?.let { return it }
        val bytes = fetchBytesWithRetry(client, uri, headers, null, null)
        if (bytes.size != 16) throw HlsException("Unexpected AES key length (${bytes.size} bytes).")
        cache[uri] = bytes
        return bytes
    }

    private fun resolveIv(key: HlsKey, sequence: Long): ByteArray {
        val explicit = key.iv?.trim()
        if (!explicit.isNullOrBlank()) {
            val hex = explicit.removePrefix("0x").removePrefix("0X").padStart(32, '0')
            return ByteArray(16) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }
        val iv = ByteArray(16)
        var seq = sequence
        for (i in 15 downTo 8) {
            iv[i] = (seq and 0xFF).toByte()
            seq = seq ushr 8
        }
        return iv
    }

    private fun decryptAes128Cbc(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        return try {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            cipher.doFinal(data)
        } catch (e: Exception) {
            throw HlsException("Segment decryption failed: ${e.message}")
        }
    }
}
