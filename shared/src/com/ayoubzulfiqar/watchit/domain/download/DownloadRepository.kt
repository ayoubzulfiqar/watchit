package com.ayoubzulfiqar.watchit.domain.download

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlin.random.Random

object DownloadRepository {

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _activeCount = MutableStateFlow(0)
    val activeCount: StateFlow<Int> = _activeCount.asStateFlow()

    // Download execution listener (registered by Android platform engine)
    private var downloadEngineListener: DownloadEngineListener? = null

    interface DownloadEngineListener {
        fun onTaskEnqueued(task: DownloadTask)
        fun onTaskPaused(taskId: String)
        fun onTaskResumed(task: DownloadTask)
        fun onTaskCancelled(taskId: String)
    }

    fun setEngineListener(listener: DownloadEngineListener?) {
        this.downloadEngineListener = listener
    }

    private fun recomputeActiveCount(taskList: List<DownloadTask>) {
        _activeCount.value = taskList.count { !it.status.isTerminal }
    }

    fun enqueue(
        url: String,
        fileName: String,
        referer: String? = null,
        userAgent: String? = null,
        mimeType: String? = null
    ): DownloadTask {
        val id = generateTaskId()
        val newTask = DownloadTask(
            id = id,
            url = url,
            fileName = fileName,
            referer = referer,
            userAgent = userAgent,
            mimeType = mimeType,
            status = DownloadStatus.QUEUED
        )

        val updatedList = _tasks.value + newTask
        _tasks.value = updatedList
        recomputeActiveCount(updatedList)

        downloadEngineListener?.onTaskEnqueued(newTask)
        return newTask
    }

    fun updateProgress(
        id: String,
        downloaded: Long,
        total: Long,
        speed: Long
    ) {
        val currentList = _tasks.value
        val taskIndex = currentList.indexOfFirst { it.id == id }
        if (taskIndex == -1) return

        val existing = currentList[taskIndex]
        if (existing.status.isTerminal || existing.status == DownloadStatus.PAUSED) return

        val percent = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else existing.progressPercent
        val updatedTask = existing.copy(
            downloadedBytes = downloaded,
            fileSizeBytes = total,
            progressPercent = percent,
            speedBytesPerSec = speed,
            status = DownloadStatus.DOWNLOADING
        )

        val newList = currentList.toMutableList()
        newList[taskIndex] = updatedTask
        _tasks.value = newList
        recomputeActiveCount(newList)
    }

    fun updateStatus(
        id: String,
        status: DownloadStatus,
        error: String? = null,
        localPath: String? = null
    ) {
        val currentList = _tasks.value
        val taskIndex = currentList.indexOfFirst { it.id == id }
        if (taskIndex == -1) return

        val existing = currentList[taskIndex]
        val completedTimestamp = if (status == DownloadStatus.COMPLETED) System.currentTimeMillis() else existing.completedAt
        val updatedTask = existing.copy(
            status = status,
            errorReason = error,
            localFilePath = localPath ?: existing.localFilePath,
            completedAt = completedTimestamp,
            speedBytesPerSec = if (status.isTerminal) 0L else existing.speedBytesPerSec
        )

        val newList = currentList.toMutableList()
        newList[taskIndex] = updatedTask
        _tasks.value = newList
        recomputeActiveCount(newList)
    }

    fun pause(id: String) {
        val currentList = _tasks.value
        val task = currentList.find { it.id == id } ?: return
        if (task.status.isTerminal) return

        updateStatus(id, DownloadStatus.PAUSED)
        downloadEngineListener?.onTaskPaused(id)
    }

    fun resume(id: String) {
        val currentList = _tasks.value
        val task = currentList.find { it.id == id } ?: return
        if (task.status != DownloadStatus.PAUSED && task.status != DownloadStatus.FAILED) return

        updateStatus(id, DownloadStatus.QUEUED)
        downloadEngineListener?.onTaskResumed(task)
    }

    fun cancel(id: String) {
        updateStatus(id, DownloadStatus.CANCELLED)
        downloadEngineListener?.onTaskCancelled(id)
    }

    fun delete(id: String, deleteFile: Boolean = true) {
        val currentList = _tasks.value
        val task = currentList.find { it.id == id } ?: return
        if (!task.status.isTerminal) {
            cancel(id)
        }
        val newList = _tasks.value.filter { it.id != id }
        _tasks.value = newList
        recomputeActiveCount(newList)
    }

    fun clearCompleted() {
        val newList = _tasks.value.filter { it.status != DownloadStatus.COMPLETED }
        _tasks.value = newList
        recomputeActiveCount(newList)
    }

    fun clearAll() {
        _tasks.value = emptyList()
        _activeCount.value = 0
    }

    fun getTask(id: String): DownloadTask? {
        return _tasks.value.find { it.id == id }
    }

    private fun generateTaskId(): String {
        return "dl_${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}"
    }
}
