package com.ayoubzulfiqar.watchit.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.ayoubzulfiqar.watchit.MainActivity
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class WatchItDownloadService : Service() {

    companion object {
        const val CHANNEL_ID = "watchit_downloads"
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

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var notificationManager: NotificationManager? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()

        val initialNotif = buildNotification("WatchIt Downloader", "Preparing download...", 0, false)
        startForeground(NOTIFICATION_ID, initialNotif)

        // Observe active downloads and update ongoing notification
        serviceScope.launch {
            DownloadRepository.tasks.collectLatest { taskList ->
                val activeTasks = taskList.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                if (activeTasks.isEmpty()) {
                    val hasCompleted = taskList.any { it.status == DownloadStatus.COMPLETED }
                    if (hasCompleted) {
                        val lastCompleted = taskList.lastOrNull { it.status == DownloadStatus.COMPLETED }
                        val finishedNotif = buildNotification(
                            title = "Download Complete",
                            text = lastCompleted?.fileName ?: "All downloads finished",
                            progress = 100,
                            isOngoing = false
                        )
                        notificationManager?.notify(NOTIFICATION_ID + 1, finishedNotif)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    } else {
                        @Suppress("DEPRECATION")
                        stopForeground(true)
                    }
                    notificationManager?.cancel(NOTIFICATION_ID)
                    stopSelf()
                } else {
                    val primary = activeTasks.first()
                    val speedMb = primary.speedBytesPerSec / (1024.0 * 1024.0)
                    val speedStr = if (speedMb > 0.05) String.format("%.1f MB/s", speedMb) else ""
                    val downloadedMb = primary.downloadedBytes / (1024 * 1024)
                    val totalMb = if (primary.fileSizeBytes > 0) primary.fileSizeBytes / (1024 * 1024) else 0L

                    val contentText = if (totalMb > 0) {
                        "${primary.progressPercent}% ($downloadedMb MB / $totalMb MB) $speedStr".trim()
                    } else {
                        "Downloading... $speedStr".trim()
                    }

                    val notif = buildNotification(
                        title = primary.fileName,
                        text = contentText,
                        progress = primary.progressPercent,
                        isOngoing = true
                    )
                    notificationManager?.notify(NOTIFICATION_ID, notif)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (!taskId.isNullOrBlank()) {
                    DownloadRepository.pause(taskId)
                }
            }
            ACTION_CANCEL -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (!taskId.isNullOrBlank()) {
                    DownloadRepository.cancel(taskId)
                }
            }
        }
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Media Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress of active media file downloads"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        isOngoing: Boolean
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
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder.setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(pendingIntent)
            .setOngoing(isOngoing)

        if (isOngoing) {
            builder.setProgress(100, progress, progress <= 0)
        }

        return builder.build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
