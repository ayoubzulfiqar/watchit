package com.ayoubzulfiqar.watchit.domain.download

import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import java.util.Collections
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DownloadRepositoryTest {

    @Test
    fun testEnqueueAndProgressUpdate() {
        val repo = DownloadRepository
        repo.clearAll()

        val task = repo.enqueue(
            url = "https://example.com/video.mp4",
            fileName = "video.mp4",
            referer = "https://example.com/",
            userAgent = "CustomUA",
            mimeType = "video/mp4"
        )

        assertNotNull(task.id)
        assertEquals("video.mp4", task.fileName)
        assertEquals(DownloadStatus.QUEUED, task.status)
        assertEquals(1, repo.activeCount.value)

        // Progress update
        repo.updateProgress(
            id = task.id,
            downloaded = 500L,
            total = 1000L,
            speed = 100L
        )

        val updated = repo.getTask(task.id)
        assertNotNull(updated)
        assertEquals(500L, updated.downloadedBytes)
        assertEquals(1000L, updated.fileSizeBytes)
        assertEquals(50, updated.progressPercent)
        assertEquals(100L, updated.speedBytesPerSec)
        assertEquals(DownloadStatus.DOWNLOADING, updated.status)
    }

    @Test
    fun testStatusTransitionsAndTerminalState() {
        val repo = DownloadRepository
        repo.clearAll()

        val task = repo.enqueue(
            url = "https://example.com/clip.mp4",
            fileName = "clip.mp4"
        )

        // Pause
        repo.pause(task.id)
        assertEquals(DownloadStatus.PAUSED, repo.getTask(task.id)?.status)

        // Resume
        repo.resume(task.id)
        assertEquals(DownloadStatus.QUEUED, repo.getTask(task.id)?.status)

        // Complete
        repo.updateStatus(task.id, DownloadStatus.COMPLETED, localPath = "/sdcard/Download/clip.mp4")
        val completed = repo.getTask(task.id)
        assertEquals(DownloadStatus.COMPLETED, completed?.status)
        assertEquals("/sdcard/Download/clip.mp4", completed?.localFilePath)
        assertNotNull(completed?.completedAt)
        assertEquals(0, repo.activeCount.value)

        // Clear completed
        repo.clearCompleted()
        assertNull(repo.getTask(task.id))
    }

    @Test
    fun testCancelAndDelete() {
        val repo = DownloadRepository
        repo.clearAll()

        val task = repo.enqueue(
            url = "https://example.com/movie.mkv",
            fileName = "movie.mkv"
        )

        repo.cancel(task.id)
        assertEquals(DownloadStatus.CANCELLED, repo.getTask(task.id)?.status)
        assertEquals(0, repo.activeCount.value)

        repo.delete(task.id)
        assertNull(repo.getTask(task.id))
    }

    @Test
    fun testConcurrentEnqueueAndUpdateProgress() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()

        val taskCount = 50
        val tasks = (1..taskCount).map { i ->
            repo.enqueue(
                url = "https://example.com/item_$i.mp4",
                fileName = "item_$i.mp4"
            )
        }

        assertEquals(taskCount, repo.tasks.value.size)
        assertEquals(taskCount, repo.activeCount.value)

        val start = CountDownLatch(1)
        val done = CountDownLatch(taskCount)
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        tasks.forEachIndexed { index, task ->
            Thread {
                try {
                    start.await()
                    repo.updateProgress(
                        id = task.id,
                        downloaded = (index + 1) * 10L,
                        total = 1000L,
                        speed = 50L
                    )
                } catch (t: Throwable) {
                    errors += t
                } finally {
                    done.countDown()
                }
            }.start()
        }
        start.countDown()
        done.await()

        assertTrue(errors.isEmpty())
        tasks.forEachIndexed { index, task ->
            val updated = repo.getTask(task.id)
            assertNotNull(updated)
            assertEquals((index + 1) * 10L, updated.downloadedBytes)
            assertEquals(DownloadStatus.DOWNLOADING, updated.status)
        }
        assertEquals(taskCount, repo.tasks.value.size)
    }

    @Test
    fun testEnqueuePersistsImmediately() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()

        val task = repo.enqueue("https://example.com/persist.mp4", "persist.mp4")
        val raw = PlatformStorage.loadString("watchit_download_tasks_v1")
        assertNotNull(raw)
        assertTrue(raw.contains(task.id))
        assertTrue(raw.contains("persist.mp4"))
    }

    @Test
    fun testPersistedTasksReloadAsPaused() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()

        val task = repo.enqueue("https://example.com/reload.mp4", "reload.mp4")
        repo.updateStatus(task.id, DownloadStatus.DOWNLOADING)
        repo.persistNow()
        repo.loadPersisted()

        assertEquals(DownloadStatus.PAUSED, repo.getTask(task.id)?.status)
        assertEquals(0, repo.activeCount.value)
    }

    @Test
    fun testTerminalStatusCannotBeResurrected() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()

        val task = repo.enqueue("https://example.com/terminal.mp4", "terminal.mp4")
        repo.updateStatus(task.id, DownloadStatus.COMPLETED)
        repo.updateStatus(task.id, DownloadStatus.DOWNLOADING)
        assertEquals(DownloadStatus.COMPLETED, repo.getTask(task.id)?.status)
        repo.updateStatus(task.id, DownloadStatus.CANCELLED)
        assertEquals(DownloadStatus.COMPLETED, repo.getTask(task.id)?.status)
    }

    private class RecordingListener : DownloadRepository.DownloadEngineListener {
        val events = mutableListOf<String>()
        override fun onTaskEnqueued(task: DownloadTask) { events += "enqueued:${task.id}" }
        override fun onTaskPaused(taskId: String) { events += "paused:$taskId" }
        override fun onTaskResumed(task: DownloadTask) { events += "resumed:${task.id}:${task.status}" }
        override fun onTaskCancelled(taskId: String) { events += "cancelled:$taskId" }
        override fun onTaskDeleted(task: DownloadTask, deleteFile: Boolean) { events += "deleted:${task.id}:$deleteFile" }
    }

    @Test
    fun testClearAllCancelsRunningTransfers() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()
        val listener = RecordingListener()
        repo.setEngineListener(listener)
        try {
            val a = repo.enqueue("https://example.com/a.mp4", "a.mp4")
            val b = repo.enqueue("https://example.com/b.mp4", "b.mp4")
            repo.updateStatus(b.id, DownloadStatus.COMPLETED, localPath = "/tmp/b.mp4")
            listener.events.clear()
            repo.clearAll()
            assertEquals(listOf("cancelled:${a.id}"), listener.events)
            assertTrue(repo.tasks.value.isEmpty())
        } finally {
            repo.setEngineListener(null)
        }
    }

    @Test
    fun testDeleteNotifiesEngineWithFileFlag() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()
        val listener = RecordingListener()
        repo.setEngineListener(listener)
        try {
            val t = repo.enqueue("https://example.com/c.mp4", "c.mp4")
            repo.updateStatus(t.id, DownloadStatus.COMPLETED, localPath = "/tmp/c.mp4")
            repo.delete(t.id, deleteFile = false)
            assertTrue(listener.events.contains("deleted:${t.id}:false"))
            assertNull(repo.getTask(t.id))
        } finally {
            repo.setEngineListener(null)
        }
    }

    @Test
    fun testRetryFromCancelledAndFailedRequeuesWithFreshState() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()
        val listener = RecordingListener()
        repo.setEngineListener(listener)
        try {
            val t = repo.enqueue("https://example.com/d.mp4", "d.mp4")
            repo.cancel(t.id)
            assertEquals(DownloadStatus.CANCELLED, repo.getTask(t.id)?.status)
            repo.retry(t.id)
            assertEquals(DownloadStatus.QUEUED, repo.getTask(t.id)?.status)
            assertTrue(listener.events.contains("resumed:${t.id}:QUEUED"))

            repo.updateStatus(t.id, DownloadStatus.FAILED, error = "boom")
            repo.retry(t.id)
            assertEquals(DownloadStatus.QUEUED, repo.getTask(t.id)?.status)
            assertNull(repo.getTask(t.id)?.errorReason)
        } finally {
            repo.setEngineListener(null)
        }
    }

    @Test
    fun testDuplicateDetectionAndWifiWaitResume() {
        val repo = DownloadRepository
        repo.setEngineListener(null)
        repo.clearAll()
        val t = repo.enqueue("https://example.com/e.mp4", "e.mp4")
        assertTrue(repo.hasActiveTaskForUrl("https://example.com/e.mp4"))
        repo.updateStatus(t.id, DownloadStatus.PAUSED, error = DownloadRepository.WIFI_WAIT_REASON)
        repo.resumeWaitingForNetwork()
        assertEquals(DownloadStatus.QUEUED, repo.getTask(t.id)?.status)
        repo.updateStatus(t.id, DownloadStatus.COMPLETED)
        assertTrue(!repo.hasActiveTaskForUrl("https://example.com/e.mp4"))
    }

    @Test
    fun testHlsAndDashDetectionOnTask() {
        val hls = DownloadTask(id = "1", url = "https://cdn/x/master.m3u8?token=1", fileName = "x.ts")
        val dash = DownloadTask(id = "2", url = "https://cdn/x/manifest.mpd", fileName = "x.mp4")
        val mp4 = DownloadTask(id = "3", url = "https://cdn/x/video.mp4", fileName = "x.mp4", mimeType = "video/mp4")
        assertTrue(hls.isHlsStream)
        assertTrue(dash.isDashStream)
        assertTrue(!mp4.isHlsStream && !mp4.isDashStream)
        assertEquals(-1L, mp4.etaSeconds)
        assertEquals(10L, mp4.copy(fileSizeBytes = 2000, downloadedBytes = 1000, speedBytesPerSec = 100).etaSeconds)
    }

    @Test
    fun testStreamFormatAndExtension() {
        assertEquals("OGG", MediaStreamInfo(url = "https://x.com/v/mov_bbb.ogg", title = "t", mimeType = "video/ogg").formatLabel)
        assertEquals("ogv", MediaStreamInfo(url = "https://x.com/v/mov_bbb.ogg", title = "t", mimeType = "video/ogg").suggestedExtension)
        assertEquals("mp4", MediaStreamInfo(url = "https://x.com/v/clip.mp4?x=1", title = "t").suggestedExtension)
        assertEquals("ts", MediaStreamInfo(url = "https://x.com/v/master.m3u8", title = "t", mimeType = "application/x-mpegURL").suggestedExtension)
        assertEquals("HLS", MediaStreamInfo(url = "https://x.com/v/master.m3u8", title = "t").formatLabel)
        assertEquals("webm", MediaStreamInfo(url = "https://x.com/stream?id=9", title = "t", mimeType = "video/webm").suggestedExtension)
        assertEquals("x.com", MediaStreamInfo(url = "https://x.com/v/clip.mp4", title = "t").host)
    }
}
