package com.ayoubzulfiqar.watchit.domain.download

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object DownloadRepository {

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _activeCount = MutableStateFlow(0)
    val activeCount: StateFlow<Int> = _activeCount.asStateFlow()

    private var nextTaskIdSuffix = 1000L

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

        _tasks.update { current ->
            val updated = current + newTask
            _activeCount.value = updated.count { !it.status.isTerminal }
            updated
        }

        downloadEngineListener?.onTaskEnqueued(newTask)
        return newTask
    }

    fun updateProgress(
        id: String,
        downloaded: Long,
        total: Long,
        speed: Long
    ) {
        _tasks.update { currentList ->
            val taskIndex = currentList.indexOfFirst { it.id == id }
            if (taskIndex == -1) return@update currentList

            val existing = currentList[taskIndex]
            if (existing.status.isTerminal || existing.status == DownloadStatus.PAUSED) return@update currentList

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
            _activeCount.value = newList.count { !it.status.isTerminal }
            newList
        }
    }

    fun updateStatus(
        id: String,
        status: DownloadStatus,
        error: String? = null,
        localPath: String? = null
    ) {
        _tasks.update { currentList ->
            val taskIndex = currentList.indexOfFirst { it.id == id }
            if (taskIndex == -1) return@update currentList

            val existing = currentList[taskIndex]
            val completedTimestamp = if (status == DownloadStatus.COMPLETED) {
                com.ayoubzulfiqar.watchit.data.local.PlatformStorage.currentTimeMillis()
            } else {
                existing.completedAt
            }
            val updatedTask = existing.copy(
                status = status,
                errorReason = error,
                localFilePath = localPath ?: existing.localFilePath,
                completedAt = completedTimestamp,
                speedBytesPerSec = if (status.isTerminal) 0L else existing.speedBytesPerSec
            )

            val newList = currentList.toMutableList()
            newList[taskIndex] = updatedTask
            _activeCount.value = newList.count { !it.status.isTerminal }
            newList
        }
    }

    fun pause(id: String) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (task.status.isTerminal) return

        updateStatus(id, DownloadStatus.PAUSED)
        downloadEngineListener?.onTaskPaused(id)
    }

    fun resume(id: String) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (task.status != DownloadStatus.PAUSED && task.status != DownloadStatus.FAILED) return

        updateStatus(id, DownloadStatus.QUEUED)
        downloadEngineListener?.onTaskResumed(task)
    }

    fun cancel(id: String) {
        updateStatus(id, DownloadStatus.CANCELLED)
        downloadEngineListener?.onTaskCancelled(id)
    }

    fun delete(id: String, deleteFile: Boolean = true) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (!task.status.isTerminal) {
            cancel(id)
        }
        _tasks.update { current ->
            val newList = current.filter { it.id != id }
            _activeCount.value = newList.count { !it.status.isTerminal }
            newList
        }
    }

    fun clearCompleted() {
        _tasks.update { current ->
            val newList = current.filter { it.status != DownloadStatus.COMPLETED }
            _activeCount.value = newList.count { !it.status.isTerminal }
            newList
        }
    }

    fun clearAll() {
        _tasks.update { emptyList() }
        _activeCount.value = 0
    }

    fun getTask(id: String): DownloadTask? {
        return _tasks.value.find { it.id == id }
    }

    private fun generateTaskId(): String {
        val suffix = synchronized(this) { nextTaskIdSuffix++ }
        return "dl_${com.ayoubzulfiqar.watchit.data.local.PlatformStorage.currentTimeMillis()}_$suffix"
    }
}
