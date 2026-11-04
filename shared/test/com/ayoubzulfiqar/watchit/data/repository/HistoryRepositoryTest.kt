package com.ayoubzulfiqar.watchit.data.repository

import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryRepositoryTest {

    private val repo = HistoryRepository()

    @BeforeTest
    fun setUp() {
        repo.clearAll()
    }

    @Test
    fun ignoresNonHttpUrls() {
        repo.recordWatch("s", "Site", "T", "about:blank", "")
        repo.recordWatch("s", "Site", "T", "data:text/html,hi", "")
        repo.recordWatch("s", "Site", "T", "", "")
        assertTrue(repo.historyFlow.value.isEmpty())
    }

    @Test
    fun keepsProgressWhenTitleIsRefreshedWithoutProgress() {
        val url = "https://example.com/watch/1"
        repo.recordWatch("s", "Site", "Episode 1", url, "", progress = 0.4f)
        repo.recordWatch("s", "Site", "Episode 1 - updated title", url, "")
        val item = repo.findByUrl(url)
        assertEquals("Episode 1 - updated title", item?.videoTitle)
        assertEquals(0.4f, item?.watchProgress)
        assertEquals(1, repo.historyFlow.value.size)
    }

    @Test
    fun blankTitleFallsBackToExistingTitle() {
        val url = "https://example.com/watch/2"
        repo.recordWatch("s", "Site", "Real Title", url, "")
        repo.recordWatch("s", "Site", "", url, "")
        assertEquals("Real Title", repo.findByUrl(url)?.videoTitle)
    }

    @Test
    fun updateProgressOnlyTouchesKnownEntries() {
        val url = "https://example.com/watch/3"
        repo.updateProgress(url, 0.5f)
        assertNull(repo.findByUrl(url))
        repo.recordWatch("s", "Site", "T", url, "")
        repo.updateProgress(url, 0.75f)
        assertEquals(0.75f, repo.findByUrl(url)?.watchProgress)
    }

    @Test
    fun restorePreservesTimestampsAndNewestFirstOrder() {
        val backup = listOf(
            WatchHistory("a", "s", "Site", "Oldest", "https://example.com/a", timestamp = 1_000L),
            WatchHistory("b", "s", "Site", "Newest", "https://example.com/b", timestamp = 3_000L),
            WatchHistory("c", "s", "Site", "Middle", "https://example.com/c", timestamp = 2_000L, watchProgress = 0.3f)
        )
        val restored = repo.restoreAll(backup)
        assertEquals(3, restored)
        val list = repo.historyFlow.value
        assertEquals(listOf("Newest", "Middle", "Oldest"), list.map { it.videoTitle })
        assertEquals(3_000L, list.first().timestamp)
        assertEquals(0.3f, list[1].watchProgress)
    }

    @Test
    fun restoreMergesDuplicatesKeepingNewest() {
        repo.recordWatch("s", "Site", "Live", "https://example.com/dup", "")
        val liveTimestamp = repo.findByUrl("https://example.com/dup")!!.timestamp
        repo.restoreAll(listOf(WatchHistory("x", "s", "Site", "Stale", "https://example.com/dup", timestamp = 1L)))
        val item = repo.findByUrl("https://example.com/dup")
        assertEquals("Live", item?.videoTitle)
        assertEquals(liveTimestamp, item?.timestamp)
        assertEquals(1, repo.historyFlow.value.size)
    }
}
