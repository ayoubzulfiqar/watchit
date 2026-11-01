package com.ayoubzulfiqar.watchit.player

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.widget.Toast
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadStatus
import com.ayoubzulfiqar.watchit.domain.download.DownloadTask
import com.ayoubzulfiqar.watchit.domain.shield.DomainMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object PlatformDownloader : DownloadRepository.DownloadEngineListener {

    private const val TAG = "WatchItDownload"
    private var appContext: Context? = null

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val downloadScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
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
        this.appContext = context.applicationContext
        PlatformMediaHandler.init(context)
        DownloadRepository.setEngineListener(this)
    }

    fun downloadUrl(
        context: Context,
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        referer: String? = null
    ) {
        init(context)
        Log.i(TAG, "downloadUrl called: url=$url, mimeType=$mimeType, disposition=$contentDisposition, referer=$referer")
        if (url.startsWith("data:") || url.startsWith("blob:")) {
            return
        }

        val extractedName = DomainMatcher.extractFileNameFromUrl(url)
        val guessedName = if (!extractedName.isNullOrBlank()) {
            extractedName
        } else {
            URLUtil.guessFileName(url, contentDisposition, mimeType)
        }
        val cleanName = sanitizeFileName(guessedName)
        Log.i(TAG, "Target fileName: $cleanName")

        val effectiveUa = userAgent?.takeIf { it.isNotBlank() } ?: MOBILE_USER_AGENT

        // 1. Enqueue into reactive DownloadRepository
        val task = DownloadRepository.enqueue(
            url = url,
            fileName = cleanName,
            referer = referer,
            userAgent = effectiveUa,
            mimeType = mimeType
        )

        // 2. Start Foreground Service so download survives backgrounding
        startForegroundService(context)

        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, "Download queued: $cleanName", Toast.LENGTH_SHORT).show()
        }
    }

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

    override fun onTaskEnqueued(task: DownloadTask) {
        appContext?.let { startForegroundService(it) }
        startStreamingTask(task)
    }

    override fun onTaskPaused(taskId: String) {
        val job = activeJobs.remove(taskId)
        job?.cancel()
        Log.i(TAG, "Task paused: $taskId")
    }

    override fun onTaskResumed(task: DownloadTask) {
        appContext?.let { startForegroundService(it) }
        startStreamingTask(task)
    }

    override fun onTaskCancelled(taskId: String) {
        val job = activeJobs.remove(taskId)
        job?.cancel()
        Log.i(TAG, "Task cancelled: $taskId")
    }

    private fun startStreamingTask(task: DownloadTask) {
        DownloadRepository.updateStatus(task.id, DownloadStatus.DOWNLOADING)
        val job = downloadScope.launch {
            var streamSuccess = false
            val ctx = appContext

            val downloadsDir = try {
                val pubDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (pubDir != null && (pubDir.exists() || pubDir.mkdirs())) {
                    pubDir
                } else null
            } catch (_: Exception) { null } ?: ctx?.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx?.filesDir ?: File("/sdcard/Download")
            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            val targetFile = if (!task.localFilePath.isNullOrBlank()) {
                File(task.localFilePath)
            } else {
                var file = File(downloadsDir, task.fileName)
                val nameWithoutExt = file.nameWithoutExtension
                val ext = file.extension.let { if (it.isNotBlank()) ".$it" else "" }
                var counter = 1
                while (file.exists() && task.downloadedBytes == 0L) {
                    file = File(downloadsDir, "${nameWithoutExt}_$counter$ext")
                    counter++
                }
                file
            }

            val existingBytes = if (targetFile.exists()) targetFile.length() else 0L

            val cookieManager = CookieManager.getInstance()
            val ref = task.referer?.takeIf { it.isNotBlank() } ?: task.url
            val refCookie = cookieManager.getCookie(ref)
            val urlCookie = cookieManager.getCookie(task.url)
            val combinedCookie = listOfNotNull(refCookie, urlCookie).filter { it.isNotBlank() }.distinct().joinToString("; ")
            val effectiveUa = task.userAgent?.takeIf { it.isNotBlank() } ?: MOBILE_USER_AGENT

            try {
                val reqBuilder = Request.Builder()
                    .url(task.url)
                    .header("User-Agent", effectiveUa)
                    .header("Accept", "*/*")
                    .header("Accept-Encoding", "identity")

                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                    Log.i(TAG, "Requesting byte Range: bytes=$existingBytes-")
                }

                if (!ref.isNullOrBlank()) {
                    reqBuilder.header("Referer", ref)
                }
                if (combinedCookie.isNotBlank()) {
                    reqBuilder.header("Cookie", combinedCookie)
                }

                val response = okHttpClient.newCall(reqBuilder.build()).execute()
                val code = response.code
                Log.i(TAG, "OkHttp Response code: $code, protocol: ${response.protocol}")

                if (response.isSuccessful || code == 206) {
                    val body = response.body
                    val serverContentLength = body?.contentLength() ?: -1L
                    val totalBytes = if (code == 206) {
                        existingBytes + serverContentLength
                    } else if (serverContentLength > 0) {
                        serverContentLength
                    } else {
                        task.fileSizeBytes
                    }

                    val append = code == 206 && existingBytes > 0L

                    body?.byteStream()?.buffered()?.use { input ->
                        FileOutputStream(targetFile, append).buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            var currentTotalRead = if (append) existingBytes else 0L
                            var lastSpeedCalcTime = System.currentTimeMillis()
                            var bytesSinceLastSpeedCalc = 0L

                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                currentTotalRead += read
                                bytesSinceLastSpeedCalc += read

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastSpeedCalcTime
                                if (elapsed >= 800) {
                                    val currentSpeed = (bytesSinceLastSpeedCalc * 1000) / elapsed
                                    DownloadRepository.updateProgress(
                                        id = task.id,
                                        downloaded = currentTotalRead,
                                        total = totalBytes,
                                        speed = currentSpeed
                                    )
                                    lastSpeedCalcTime = now
                                    bytesSinceLastSpeedCalc = 0L
                                }
                            }
                            output.flush()
                        }
                    }

                    if (ctx != null) {
                        MediaScannerConnection.scanFile(
                            ctx,
                            arrayOf(targetFile.absolutePath),
                            arrayOf(task.mimeType ?: "video/mp4"),
                            null
                        )
                    }

                    streamSuccess = true
                    val finalLength = targetFile.length()
                    Log.i(TAG, "Download finished successfully: ${targetFile.absolutePath} ($finalLength bytes)")
                    DownloadRepository.updateProgress(
                        id = task.id,
                        downloaded = finalLength,
                        total = finalLength,
                        speed = 0L
                    )
                    DownloadRepository.updateStatus(
                        id = task.id,
                        status = DownloadStatus.COMPLETED,
                        localPath = targetFile.absolutePath
                    )

                    if (ctx != null) {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(ctx, "Downloaded: ${targetFile.name}", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    Log.w(TAG, "Download failed with HTTP status $code")
                    DownloadRepository.updateStatus(
                        id = task.id,
                        status = DownloadStatus.FAILED,
                        error = "HTTP $code: ${response.message}"
                    )
                    if (ctx != null) {
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(ctx, "Download failed: HTTP $code", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    Log.i(TAG, "Download job cancelled for task ${task.id}")
                    return@launch
                }
                Log.e(TAG, "OkHttp streaming download error: ${e.message}", e)
                DownloadRepository.updateStatus(task.id, DownloadStatus.FAILED, error = e.message ?: "Network error")
            } finally {
                activeJobs.remove(task.id)
            }
        }

        activeJobs[task.id] = job
    }

    fun downloadBase64(
        context: Context,
        base64Data: String,
        suggestedFileName: String,
        mimeType: String?
    ) {
        try {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val baseName = sanitizeFileName(suggestedFileName.ifBlank { "download_${System.currentTimeMillis()}" })
            val downloadsDir = try {
                val pubDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (pubDir != null && (pubDir.exists() || pubDir.mkdirs())) {
                    pubDir
                } else null
            } catch (_: Exception) { null } ?: context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir ?: File("/sdcard/Download")
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }

            var targetFile = File(downloadsDir, baseName)
            val nameWithoutExt = targetFile.nameWithoutExtension
            val ext = targetFile.extension.let { if (it.isNotBlank()) ".$it" else "" }
            var counter = 1
            while (targetFile.exists()) {
                targetFile = File(downloadsDir, "${nameWithoutExt}_$counter$ext")
                counter++
            }

            targetFile.writeBytes(bytes)

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                if (!mimeType.isNullOrBlank()) arrayOf(mimeType) else null,
                null
            )

            DownloadRepository.enqueue(
                url = "data:$mimeType;base64,...",
                fileName = targetFile.name,
                mimeType = mimeType
            ).also { t ->
                DownloadRepository.updateStatus(t.id, DownloadStatus.COMPLETED, localPath = targetFile.absolutePath)
            }

            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Saved to Downloads: ${targetFile.name}", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun sanitizeFileName(fileName: String): String {
        return fileName.replace("[\\\\/:*?\"<>|]".toRegex(), "_").trim().ifEmpty {
            "video_${System.currentTimeMillis()}.mp4"
        }
    }
}
