package com.ayoubzulfiqar.watchit.player

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.widget.Toast
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadStatus
import com.ayoubzulfiqar.watchit.domain.download.DownloadTask
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.shield.DomainMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Android download engine behind [DownloadRepository].
 *
 * Responsibilities: concurrency limiting, Wi-Fi-only gating with automatic resume, HTTP Range
 * resume, auto-retry with back-off, HLS assembly, writable-directory resolution, file deletion and
 * foreground-service lifecycle.
 */
object PlatformDownloader : DownloadRepository.DownloadEngineListener {

    private const val TAG = "WatchItDownload"
    private const val MAX_ATTEMPTS_WITH_RETRY = 4

    private var appContext: Context? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var networkCallbackRegistered = false

    @Volatile
    private var resolvedDir: File? = null

    private class HttpStatusException(val code: Int, message: String, val retryable: Boolean) : IOException(message)

    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }

    init {
        DownloadRepository.setEngineListener(this)
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        if (appContext == null) {
            appContext = ctx
            downloadScope.launch { resolveDownloadDir(ctx) }
        }
        PlatformMediaHandler.init(ctx)
        DownloadRepository.setEngineListener(this)
    }

    // ---- Public entry points ----------------------------------------------------------------

    fun downloadUrl(
        context: Context,
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        referer: String? = null
    ) {
        init(context)
        if (url.startsWith("data:") || url.startsWith("blob:")) return
        if (DownloadRepository.hasActiveTaskForUrl(url)) {
            toast(context, "Already downloading this file")
            return
        }
        Log.i(TAG, "downloadUrl: url=$url mime=$mimeType disposition=$contentDisposition")

        val extractedName = DomainMatcher.extractFileNameFromUrl(url)
        val guessedName = if (!extractedName.isNullOrBlank()) extractedName else URLUtil.guessFileName(url, contentDisposition, mimeType)
        var cleanName = sanitizeFileName(guessedName)
        if (!cleanName.substringAfterLast('/').contains('.') && !mimeType.isNullOrBlank()) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.substringBefore(';').trim())?.let { ext ->
                cleanName = "$cleanName.$ext"
            }
        }

        val effectiveUa = userAgent?.takeIf { it.isNotBlank() } ?: MOBILE_USER_AGENT
        DownloadRepository.enqueue(
            url = url,
            fileName = cleanName,
            referer = referer,
            userAgent = effectiveUa,
            mimeType = mimeType
        )
        startForegroundService(context)
        toast(context, "Download queued: $cleanName")
    }

    fun downloadBase64(
        context: Context,
        base64Data: String,
        suggestedFileName: String,
        mimeType: String?
    ) {
        init(context)
        downloadScope.launch {
            try {
                val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                val baseName = sanitizeFileName(suggestedFileName.ifBlank { "download_${System.currentTimeMillis()}" })
                val dir = resolveDownloadDir(context)
                val targetFile = uniqueFile(dir, baseName)
                targetFile.writeBytes(bytes)
                scanFile(context, targetFile, mimeType)

                DownloadRepository.enqueue(
                    url = "data:${mimeType ?: "application/octet-stream"};base64,(inline)",
                    fileName = targetFile.name,
                    mimeType = mimeType
                ).also { t ->
                    DownloadRepository.updateProgress(t.id, bytes.size.toLong(), bytes.size.toLong(), 0L)
                    DownloadRepository.updateStatus(t.id, DownloadStatus.COMPLETED, localPath = targetFile.absolutePath)
                }
                toast(context, "Saved: ${targetFile.name}")
            } catch (e: Exception) {
                toast(context, "Save failed: ${e.message}")
            }
        }
    }

    fun sanitizeFileName(fileName: String): String {
        return fileName.replace("[\\\\/:*?\"<>|]".toRegex(), "_").trim().ifEmpty {
            "video_${System.currentTimeMillis()}.mp4"
        }
    }

    // ---- Engine listener ------------------------------------------------------------------

    override fun onTaskEnqueued(task: DownloadTask) {
        appContext?.let { startForegroundService(it) }
        scheduleTask(task)
    }

    override fun onTaskResumed(task: DownloadTask) {
        appContext?.let { startForegroundService(it) }
        scheduleTask(task)
    }

    override fun onTaskPaused(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        startNextQueued()
    }

    override fun onTaskCancelled(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        startNextQueued()
    }

    override fun onTaskDeleted(task: DownloadTask, deleteFile: Boolean) {
        activeJobs.remove(task.id)?.cancel()
        if (deleteFile) {
            downloadScope.launch {
                task.localFilePath?.let { path ->
                    try {
                        val file = File(path)
                        if (file.exists() && file.delete()) {
                            appContext?.let { scanFile(it, file, task.mimeType) }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not delete ${task.localFilePath}: ${e.message}")
                    }
                }
            }
        }
        startNextQueued()
    }

    // ---- Scheduling -------------------------------------------------------------------------

    private fun maxConcurrent(): Int = AppSettings.maxConcurrentDownloads.coerceIn(1, 8)

    @Synchronized
    private fun scheduleTask(task: DownloadTask) {
        if (activeJobs.containsKey(task.id)) return
        val current = DownloadRepository.getTask(task.id) ?: return
        if (current.status != DownloadStatus.QUEUED && current.status != DownloadStatus.DOWNLOADING) return

        val ctx = appContext
        if (AppSettings.downloadOverWifiOnly && ctx != null && !isOnUnmeteredNetwork(ctx)) {
            DownloadRepository.updateStatus(task.id, DownloadStatus.PAUSED, error = DownloadRepository.WIFI_WAIT_REASON)
            ensureNetworkCallback(ctx)
            return
        }
        if (activeJobs.size >= maxConcurrent()) {
            // Stays QUEUED; picked up by startNextQueued() when a slot frees.
            return
        }
        startStreamingTask(current)
    }

    @Synchronized
    private fun startNextQueued() {
        var guard = 0
        while (activeJobs.size < maxConcurrent() && guard < 64) {
            guard++
            val next = DownloadRepository.tasks.value.firstOrNull {
                it.status == DownloadStatus.QUEUED && !activeJobs.containsKey(it.id)
            } ?: return
            val before = activeJobs.size
            scheduleTask(next)
            if (activeJobs.size == before && DownloadRepository.getTask(next.id)?.status == DownloadStatus.QUEUED) {
                return // could not start (e.g. concurrency), avoid spinning
            }
        }
    }

    private fun startStreamingTask(task: DownloadTask) {
        val job = downloadScope.launch(start = CoroutineStart.LAZY) { executeTask(task) }
        activeJobs[task.id] = job
        job.invokeOnCompletion {
            activeJobs.remove(task.id, job)
            startNextQueued()
        }
        DownloadRepository.updateStatus(task.id, DownloadStatus.DOWNLOADING)
        job.start()
    }

    // ---- Execution --------------------------------------------------------------------------

    private suspend fun executeTask(task: DownloadTask) {
        val ctx = appContext
        val dir = ctx?.let { resolveDownloadDir(it) } ?: File("/sdcard/Download")
        try {
            when {
                task.isDashStream -> fail(task, "DASH manifests can't be saved as a single file. Play this stream in an external player instead.")
                task.isHlsStream -> executeHls(task, dir, ctx)
                else -> executeDirect(task, dir, ctx)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Download error for ${task.id}: ${e.message}", e)
            fail(task, e.message ?: "Unexpected error")
        }
    }

    private fun requestHeaders(task: DownloadTask): Map<String, String> {
        val ref = task.referer?.takeIf { it.isNotBlank() } ?: task.url
        val targetHost = runCatching { Uri.parse(task.url).host }.getOrNull()?.lowercase().orEmpty()
        val refererHost = runCatching { Uri.parse(ref).host }.getOrNull()?.lowercase().orEmpty()
        val cookieManager = CookieManager.getInstance()
        val targetCookies = runCatching { cookieManager.getCookie(task.url) }.getOrNull().orEmpty()
        // A referer on another origin must never supply cookies for this request.
        val refererCookies = if (targetHost.isNotBlank() && targetHost == refererHost) {
            runCatching { cookieManager.getCookie(ref) }.getOrNull().orEmpty()
        } else ""
        val combinedCookie = listOf(targetCookies, refererCookies).filter { it.isNotBlank() }.distinct().joinToString("; ")
        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = task.userAgent?.takeIf { it.isNotBlank() } ?: MOBILE_USER_AGENT
        headers["Accept"] = "*/*"
        headers["Accept-Encoding"] = "identity"
        headers["Referer"] = ref
        if (combinedCookie.isNotBlank()) headers["Cookie"] = combinedCookie
        return headers
    }

    private suspend fun executeHls(task: DownloadTask, dir: File, ctx: Context?) {
        try {
            val output = HlsDownloadEngine.download(
                task = task,
                directory = dir,
                client = okHttpClient,
                headers = requestHeaders(task),
                onOutputDecided = { file ->
                    DownloadRepository.updateStatus(task.id, DownloadStatus.DOWNLOADING, localPath = file.absolutePath)
                    DownloadRepository.updateMeta(
                        id = task.id,
                        fileName = file.name,
                        mimeType = if (file.extension.equals("mp4", ignoreCase = true)) "video/mp4" else "video/mp2t"
                    )
                },
                onProgress = { downloaded, estimatedTotal, speed ->
                    DownloadRepository.updateProgress(task.id, downloaded, estimatedTotal, speed)
                }
            )
            complete(task, output, ctx)
        } catch (e: HlsDownloadEngine.HlsException) {
            fail(task, e.message ?: "HLS download failed")
        }
    }

    private suspend fun executeDirect(task: DownloadTask, dir: File, ctx: Context?) {
        val targetFile = resolveTargetFile(task, dir)
        DownloadRepository.updateStatus(task.id, DownloadStatus.DOWNLOADING, localPath = targetFile.absolutePath)

        val maxAttempts = if (AppSettings.autoRetryFailedDownloads) MAX_ATTEMPTS_WITH_RETRY else 1
        var attempt = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                downloadOnce(task, targetFile)
                complete(task, targetFile, ctx)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpStatusException) {
                if (!e.retryable || ++attempt >= maxAttempts) {
                    fail(task, "HTTP ${e.code}: ${e.message}")
                    return
                }
                DownloadRepository.updateStatus(task.id, DownloadStatus.DOWNLOADING, error = "Server error ${e.code}, retrying ($attempt/${maxAttempts - 1})...")
            } catch (e: IOException) {
                if (++attempt >= maxAttempts) {
                    fail(task, e.message ?: "Network error")
                    return
                }
                DownloadRepository.updateStatus(task.id, DownloadStatus.DOWNLOADING, error = "Connection lost, retrying ($attempt/${maxAttempts - 1})...")
            }
            delay(1500L * attempt)
        }
    }

    /** Streams the body to [targetFile], resuming with HTTP Range when a partial file exists. */
    private suspend fun downloadOnce(task: DownloadTask, targetFile: File) {
        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
        val headers = requestHeaders(task)
        val reqBuilder = Request.Builder().url(task.url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        if (existingBytes > 0L) reqBuilder.header("Range", "bytes=$existingBytes-")

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            val code = response.code
            Log.i(TAG, "HTTP $code for ${task.url} (existing=$existingBytes)")

            if (code == 416 && existingBytes > 0L) {
                // Range not satisfiable: the file is already complete.
                return
            }
            if (!response.isSuccessful) {
                throw HttpStatusException(code, response.message.ifBlank { "request failed" }, retryable = code >= 500 || code == 429 || code == 408)
            }

            val body = response.body ?: throw IOException("Empty response body")
            val serverContentLength = body.contentLength()
            val resumed = code == 206 && existingBytes > 0L
            val totalBytes = when {
                resumed -> if (serverContentLength > 0) existingBytes + serverContentLength else task.fileSizeBytes
                serverContentLength > 0 -> serverContentLength
                else -> task.fileSizeBytes
            }

            body.byteStream().buffered().use { input ->
                FileOutputStream(targetFile, resumed).buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    var currentTotalRead = if (resumed) existingBytes else 0L
                    var lastSpeedCalcTime = System.currentTimeMillis()
                    var bytesSinceLastSpeedCalc = 0L

                    while (input.read(buffer).also { read = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        output.write(buffer, 0, read)
                        currentTotalRead += read
                        bytesSinceLastSpeedCalc += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastSpeedCalcTime
                        if (elapsed >= 700) {
                            val currentSpeed = (bytesSinceLastSpeedCalc * 1000) / elapsed
                            DownloadRepository.updateProgress(task.id, currentTotalRead, totalBytes, currentSpeed)
                            lastSpeedCalcTime = now
                            bytesSinceLastSpeedCalc = 0L
                        }
                    }
                    output.flush()
                }
            }

            if (totalBytes > 0 && targetFile.length() < totalBytes) {
                throw IOException("Connection closed before the file was complete")
            }
        }
    }

    private fun complete(task: DownloadTask, file: File, ctx: Context?) {
        val finalLength = file.length()
        ctx?.let { scanFile(it, file, task.mimeType) }
        DownloadRepository.updateProgress(task.id, finalLength, finalLength, 0L)
        DownloadRepository.updateStatus(task.id, DownloadStatus.COMPLETED, localPath = file.absolutePath)
        Log.i(TAG, "Completed ${file.absolutePath} ($finalLength bytes)")
        ctx?.let { toast(it, "Downloaded: ${file.name}") }
    }

    private fun fail(task: DownloadTask, reason: String) {
        Log.w(TAG, "Failed ${task.id}: $reason")
        DownloadRepository.updateStatus(task.id, DownloadStatus.FAILED, error = reason)
        appContext?.let { toast(it, "Download failed: ${reason.take(80)}") }
    }

    // ---- Files ------------------------------------------------------------------------------

    /** Picks the first writable location: Downloads/WatchIt, Downloads, app external files, app files. */
    fun resolveDownloadDir(ctx: Context): File {
        resolvedDir?.let { return it }
        val candidates = listOfNotNull(
            runCatching { File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "WatchIt") }.getOrNull(),
            runCatching { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) }.getOrNull(),
            ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            ctx.filesDir
        )
        val chosen = candidates.firstOrNull { isWritableDir(it) } ?: ctx.filesDir
        resolvedDir = chosen
        mainHandler.post { AppSettings.customDownloadDirectory = chosen.absolutePath }
        return chosen
    }

    private fun isWritableDir(dir: File): Boolean {
        return try {
            if (!dir.exists() && !dir.mkdirs()) return false
            val probe = File(dir, ".watchit_probe_${System.nanoTime()}")
            val ok = probe.createNewFile()
            if (ok) probe.delete()
            ok
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveTargetFile(task: DownloadTask, dir: File): File {
        task.localFilePath?.takeIf { it.isNotBlank() }?.let { path ->
            val existing = File(path)
            if (existing.parentFile?.exists() == true) return existing
        }
        return uniqueFile(dir, task.fileName)
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var file = File(dir, fileName)
        val nameWithoutExt = file.nameWithoutExtension
        val ext = file.extension.let { if (it.isNotBlank()) ".$it" else "" }
        var counter = 1
        while (file.exists()) {
            file = File(dir, "${nameWithoutExt}_$counter$ext")
            counter++
        }
        return file
    }

    private fun scanFile(ctx: Context, file: File, mimeType: String?) {
        try {
            MediaScannerConnection.scanFile(
                ctx,
                arrayOf(file.absolutePath),
                arrayOf(mimeType?.takeIf { it.isNotBlank() } ?: "video/mp4"),
                null
            )
        } catch (_: Exception) {
        }
    }

    // ---- Network ----------------------------------------------------------------------------

    private fun isOnUnmeteredNetwork(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    private fun ensureNetworkCallback(ctx: Context) {
        if (networkCallbackRegistered) return
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val unmetered = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    if (unmetered) {
                        mainHandler.post { DownloadRepository.resumeWaitingForNetwork() }
                    }
                }
            })
            networkCallbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Could not register network callback: ${e.message}")
        }
    }

    // ---- Service / UI -----------------------------------------------------------------------

    private fun startForegroundService(context: Context) {
        try {
            val intent = Intent().setClassName(context.packageName, "com.ayoubzulfiqar.watchit.service.WatchItDownloadService")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not start WatchItDownloadService: ${e.message}")
        }
    }

    private fun toast(context: Context, message: String) {
        mainHandler.post {
            try {
                Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
            }
        }
    }
}
