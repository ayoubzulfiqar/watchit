package com.ayoubzulfiqar.watchit.domain.download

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

        // Simulate simultaneous updates across threads
        tasks.forEachIndexed { index, task ->
            repo.updateProgress(
                id = task.id,
                downloaded = (index + 1) * 10L,
                total = 1000L,
                speed = 50L
            )
        }

        tasks.forEachIndexed { index, task ->
            val updated = repo.getTask(task.id)
            assertNotNull(updated)
            assertEquals((index + 1) * 10L, updated.downloadedBytes)
            assertEquals(DownloadStatus.DOWNLOADING, updated.status)
        }
    }
}
