package com.ayoubzulfiqar.watchit.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.ayoubzulfiqar.watchit.MainActivity
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadStatus
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.presentation.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps transfers alive while the app is backgrounded and mirrors the
 * download queue into an ongoing notification. It stops itself as soon as nothing is running.
 */
class WatchItDownloadService : Service() {

    companion object {
        const val CHANNEL_ID = "watchit_downloads"
        const val COMPLETION_CHANNEL_ID = "watchit_downloads_done"
        const val NOTIFICATION_ID = 4040
        const val ACTION_START = "com.ayoubzulfiqar.watchit.service.START"
        const val ACTION_PAUSE = "com.ayoubzulfiqar.watchit.service.PAUSE"
        const val ACTION_CANCEL = "com.ayoubzulfiqar.watchit.service.CANCEL"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun start(context: Context) {
            val intent = Intent(context, WatchItDownloadService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceJob: Job = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var notificationManager: NotificationManager? = null

    /** Completed ids seen so far; only *newly* completed tasks produce a notification. */
    private var knownCompletedIds: Set<String>? = null
    private var completionNotificationCounter = 0

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()

        val initialNotif = buildNotification("WatchIt Downloader", "Preparing download...", 0, isOngoing = true)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initialNotif,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )

        serviceScope.launch {
            DownloadRepository.tasks.collectLatest { taskList ->
                val completedIds = taskList.filter { it.status == DownloadStatus.COMPLETED }.map { it.id }.toSet()
                val newlyCompleted = knownCompletedIds?.let { completedIds - it } ?: emptySet()
                knownCompletedIds = completedIds

                if (newlyCompleted.isNotEmpty() && AppSettings.notifyOnCompletion) {
                    val tasks = taskList.filter { it.id in newlyCompleted }
                    val text = if (tasks.size == 1) tasks.first().fileName else "${tasks.size} downloads finished"
                    val finishedNotif = buildNotification(
                        title = "Download complete",
                        text = text,
                        progress = 100,
                        isOngoing = false,
                        channelId = COMPLETION_CHANNEL_ID
                    )
                    completionNotificationCounter = (completionNotificationCounter + 1) % 100
                    notificationManager?.notify(NOTIFICATION_ID + 1 + completionNotificationCounter, finishedNotif)
                }

                val activeTasks = taskList.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                if (activeTasks.isEmpty()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    } else {
                        @Suppress("DEPRECATION")
                        stopForeground(true)
                    }
                    notificationManager?.cancel(NOTIFICATION_ID)
                    stopSelf()
                } else {
                    val primary = activeTasks.firstOrNull { it.status == DownloadStatus.DOWNLOADING } ?: activeTasks.first()
                    val speedStr = if (primary.speedBytesPerSec > 0) Formatters.speed(primary.speedBytesPerSec) else ""
                    val etaStr = Formatters.eta(primary.etaSeconds)
                    val sizeStr = if (primary.fileSizeBytes > 0) {
                        "${primary.progressPercent}% · ${Formatters.bytes(primary.downloadedBytes)} / ${Formatters.bytes(primary.fileSizeBytes)}"
                    } else {
                        "${Formatters.bytes(primary.downloadedBytes)} downloaded"
                    }
                    val others = activeTasks.size - 1
                    val contentText = listOf(sizeStr, speedStr, if (etaStr.isNotBlank()) "$etaStr left" else "", if (others > 0) "+$others queued" else "")
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")

                    val notif = buildNotification(
                        title = primary.fileName,
                        text = contentText,
                        progress = primary.progressPercent,
                        isOngoing = true,
                        indeterminate = primary.fileSizeBytes <= 0
                    )
                    notificationManager?.notify(NOTIFICATION_ID, notif)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> intent.getStringExtra(EXTRA_TASK_ID)?.takeIf { it.isNotBlank() }?.let { DownloadRepository.pause(it) }
            ACTION_CANCEL -> intent.getStringExtra(EXTRA_TASK_ID)?.takeIf { it.isNotBlank() }?.let { DownloadRepository.cancel(it) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        DownloadRepository.persistNow()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val progress = NotificationChannel(CHANNEL_ID, "Media Downloads", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows progress of active media file downloads"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val done = NotificationChannel(COMPLETION_CHANNEL_ID, "Download Complete", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Notifies when a download has finished"
            }
            notificationManager?.createNotificationChannel(progress)
            notificationManager?.createNotificationChannel(done)
        }
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        isOngoing: Boolean,
        indeterminate: Boolean = false,
        channelId: String = CHANNEL_ID
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder.setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(if (isOngoing) android.R.drawable.stat_sys_download else android.R.drawable.stat_sys_download_done)
            .setContentIntent(pendingIntent)
            .setOngoing(isOngoing)
            .setOnlyAlertOnce(true)

        if (isOngoing) {
            builder.setProgress(100, progress.coerceIn(0, 100), indeterminate || progress <= 0)
        } else {
            builder.setAutoCancel(true)
        }

        return builder.build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
