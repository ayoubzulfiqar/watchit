package com.ayoubzulfiqar.watchit.domain.download

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Reactive, thread-safe download queue shared by all platforms.
 *
 * The repository owns task *state*; the actual byte transfer is delegated to a platform
 * [DownloadEngineListener] (OkHttp on Android/JVM). Task state is persisted (debounced) so the
 * downloads list, completed files and resumable partial transfers survive process death.
 */
object DownloadRepository {

    private const val KEY_TASKS = "watchit_download_tasks_v1"
    private const val MAX_PERSISTED_TASKS = 200
    private const val PERSIST_DEBOUNCE_MS = 400L
    private const val MAX_PROGRESS_PERSIST_INTERVAL_MS = 5_000L

    /** Error reason used when a task is parked because "Wi-Fi only" is on and the network is metered. */
    const val WIFI_WAIT_REASON = "Waiting for Wi-Fi (Wi-Fi only mode is on)"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private var nextTaskIdSuffix = 1000L
    private val idLock = Any()

    private val persistLock = Any()
    private var persistJob: Job? = null
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var lastPersistMillis = 0L

    val activeCount: StateFlow<Int> = _tasks
        .map { list -> list.count { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING } }
        .stateIn(persistScope, SharingStarted.Eagerly, 0)

    // Download execution listener (registered by the platform engine)
    private var downloadEngineListener: DownloadEngineListener? = null

    interface DownloadEngineListener {
        fun onTaskEnqueued(task: DownloadTask)
        fun onTaskPaused(taskId: String)
        fun onTaskResumed(task: DownloadTask)
        fun onTaskCancelled(taskId: String)

        /** Called when a task record is removed. [deleteFile] indicates the user also asked to delete the local file. */
        fun onTaskDeleted(task: DownloadTask, deleteFile: Boolean) {}
    }

    init {
        loadPersisted()
    }

    fun setEngineListener(listener: DownloadEngineListener?) {
        this.downloadEngineListener = listener
    }

    /**
     * Restores the persisted task list. Transfers that were in flight when the process died are
     * marked PAUSED so the user can resume them (the engine supports HTTP Range resume).
     */
    fun loadPersisted() {
        try {
            val raw = PlatformStorage.loadString(KEY_TASKS)
            if (raw.isNullOrBlank()) return
            val list = json.decodeFromString<List<DownloadTask>>(raw)
            val restored = list.map { task ->
                when (task.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> task.copy(
                        status = DownloadStatus.PAUSED,
                        speedBytesPerSec = 0L,
                        errorReason = "Interrupted. Tap resume to continue."
                    )
                    else -> task.copy(speedBytesPerSec = 0L)
                }
            }
            _tasks.value = restored
        } catch (_: Exception) {
        }
    }

    /** Writes the task list to disk immediately. */
    fun persistNow() {
        try {
            lastPersistMillis = PlatformStorage.currentTimeMillis()
            val snapshot = _tasks.value.takeLast(MAX_PERSISTED_TASKS)
            PlatformStorage.saveString(KEY_TASKS, json.encodeToString(snapshot))
        } catch (_: Exception) {
        }
    }

    /**
     * Progress updates are coalesced, but a forced checkpoint guarantees progress is saved even
     * when callbacks arrive faster than the debounce window.
     */
    private fun schedulePersist(force: Boolean = false) {
        synchronized(persistLock) {
            val now = PlatformStorage.currentTimeMillis()
            if (force || now - lastPersistMillis >= MAX_PROGRESS_PERSIST_INTERVAL_MS) {
                persistJob?.cancel()
                persistNow()
                return
            }
            persistJob?.cancel()
            persistJob = persistScope.launch {
                delay(PERSIST_DEBOUNCE_MS)
                persistNow()
            }
        }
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
            (current + newTask).takeLast(MAX_PERSISTED_TASKS)
        }
        schedulePersist(force = true)

        downloadEngineListener?.onTaskEnqueued(newTask)
        return newTask
    }

    /**
     * Returns true when a non-terminal task for the same URL already exists, so callers can avoid
     * queueing the same stream twice.
     */
    fun hasActiveTaskForUrl(url: String): Boolean {
        return _tasks.value.any { it.url == url && !it.status.isTerminal }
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
                status = DownloadStatus.DOWNLOADING,
                errorReason = null
            )

            val newList = currentList.toMutableList()
            newList[taskIndex] = updatedTask
            newList
        }
        // Progress is high-frequency; the debounce coalesces writes.
        schedulePersist()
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
            if (existing.status.isTerminal && status != DownloadStatus.QUEUED) return@update currentList
            val completedTimestamp = if (status == DownloadStatus.COMPLETED) {
                PlatformStorage.currentTimeMillis()
            } else {
                existing.completedAt
            }
            val updatedTask = existing.copy(
                status = status,
                errorReason = error,
                localFilePath = localPath ?: existing.localFilePath,
                completedAt = completedTimestamp,
                speedBytesPerSec = if (status.isTerminal || status == DownloadStatus.PAUSED) 0L else existing.speedBytesPerSec,
                progressPercent = if (status == DownloadStatus.COMPLETED) 100 else existing.progressPercent
            )

            val newList = currentList.toMutableList()
            newList[taskIndex] = updatedTask
            newList
        }
        schedulePersist(force = true)
    }

    /** Lets the engine correct the file name / mime type once the real content is known (e.g. HLS -> .ts). */
    fun updateMeta(id: String, fileName: String? = null, mimeType: String? = null) {
        _tasks.update { currentList ->
            val taskIndex = currentList.indexOfFirst { it.id == id }
            if (taskIndex == -1) return@update currentList
            val existing = currentList[taskIndex]
            val newList = currentList.toMutableList()
            newList[taskIndex] = existing.copy(
                fileName = fileName ?: existing.fileName,
                mimeType = mimeType ?: existing.mimeType
            )
            newList
        }
        schedulePersist(force = true)
    }

    fun pause(id: String) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (task.status.isTerminal || task.status == DownloadStatus.PAUSED) return

        updateStatus(id, DownloadStatus.PAUSED)
        downloadEngineListener?.onTaskPaused(id)
    }

    /** Resumes a paused task or retries a failed / cancelled one. */
    fun resume(id: String) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (!task.status.isResumable) return

        updateStatus(id, DownloadStatus.QUEUED)
        val refreshed = _tasks.value.find { it.id == id } ?: return
        downloadEngineListener?.onTaskResumed(refreshed)
    }

    /** Alias of [resume] with clearer intent for terminal tasks. */
    fun retry(id: String) = resume(id)

    /** Resumes every task parked by the Wi-Fi-only rule (called when an unmetered network appears). */
    fun resumeWaitingForNetwork() {
        _tasks.value
            .filter { it.status == DownloadStatus.PAUSED && it.errorReason == WIFI_WAIT_REASON }
            .forEach { resume(it.id) }
    }

    fun cancel(id: String) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (task.status.isTerminal) return
        updateStatus(id, DownloadStatus.CANCELLED)
        downloadEngineListener?.onTaskCancelled(id)
    }

    /**
     * Removes the task record. When [deleteFile] is true the engine also deletes the local file
     * (partial or completed).
     */
    fun delete(id: String, deleteFile: Boolean = true) {
        val task = _tasks.value.find { it.id == id } ?: return
        if (!task.status.isTerminal) {
            cancel(id)
        }
        _tasks.update { current ->
            val newList = current.filter { it.id != id }
            newList
        }
        schedulePersist(force = true)
        downloadEngineListener?.onTaskDeleted(task, deleteFile)
    }

    fun clearCompleted() {
        _tasks.update { current ->
            val newList = current.filter { it.status != DownloadStatus.COMPLETED }
            newList
        }
        schedulePersist(force = true)
    }

    fun clearFailed() {
        _tasks.update { current ->
            val newList = current.filter { it.status != DownloadStatus.FAILED && it.status != DownloadStatus.CANCELLED }
            newList
        }
        schedulePersist(force = true)
    }

    /** Cancels every running transfer and empties the list. */
    fun clearAll() {
        val snapshot = _tasks.value
        snapshot.filter { !it.status.isTerminal }.forEach { task ->
            downloadEngineListener?.onTaskCancelled(task.id)
        }
        _tasks.update { emptyList() }
        schedulePersist(force = true)
    }

    fun getTask(id: String): DownloadTask? {
        return _tasks.value.find { it.id == id }
    }

    private fun generateTaskId(): String {
        val suffix = synchronized(idLock) { nextTaskIdSuffix++ }
        return "dl_${PlatformStorage.currentTimeMillis()}_$suffix"
    }
}
