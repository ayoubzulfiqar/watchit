package com.ayoubzulfiqar.watchit.domain.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppSettingsTest {

    @Test
    fun testDefaultSettings() {
        assertEquals(true, AppSettings.isGlobalShieldEnabled)
        assertEquals(true, AppSettings.isAggressivePopupBlocking)
        assertEquals(true, AppSettings.isAutoSniffEnabled)
        assertEquals(3, AppSettings.maxConcurrentDownloads)
        assertEquals(ThemeMode.LIGHT, AppSettings.themeMode)
    }

    @Test
    fun testMirrorManagement() {
        val initialSize = AppSettings.savedMirrors.size
        AppSettings.addMirror("Test GitHub Mirror", "https://raw.githubusercontent.com/test/repo/main/sites.json")
        assertEquals(initialSize + 1, AppSettings.savedMirrors.size)

        val added = AppSettings.savedMirrors.find { it.name == "Test GitHub Mirror" }
        assertTrue(added != null)

        AppSettings.deleteMirror(added.id)
        assertEquals(initialSize, AppSettings.savedMirrors.size)
    }

    @Test
    fun testFullBackupExportAndRestore() {
        val backupJson = AppSettings.exportFullBackupJson()
        assertTrue(backupJson.contains("\"version\""))
        assertTrue(backupJson.contains("\"exportTimestamp\""))

        val restoreResult = AppSettings.restoreFullBackupJson(backupJson)
        assertTrue(restoreResult.isSuccess)
    }

    @Test
    fun testShieldCounterIncrementAndReset() {
        AppSettings.resetBlockedCounter()
        assertEquals(0L, AppSettings.totalBlockedCounter)
        AppSettings.incrementBlockedCounter(5)
        assertEquals(5L, AppSettings.totalBlockedCounter)
        AppSettings.resetBlockedCounter()
        assertEquals(0L, AppSettings.totalBlockedCounter)
    }

    @Test
    fun testAddMirrorIsIdempotentForSameUrl() {
        val initialSize = AppSettings.savedMirrors.size
        val url = "https://github.com/someone/catalog/blob/main/sites.json"
        val first = AppSettings.addMirror("Blob Mirror", url)
        val second = AppSettings.addMirror("Duplicate", "https://raw.githubusercontent.com/someone/catalog/main/sites.json")
        assertTrue(first != null)
        assertEquals(first?.id, second?.id)
        assertEquals(initialSize + 1, AppSettings.savedMirrors.size)
        AppSettings.deleteMirror(first!!.id)
        assertEquals(initialSize, AppSettings.savedMirrors.size)
    }

    @Test
    fun testMirrorSyncInfoUsesRealClock() {
        val mirror = AppSettings.addMirror("Clock", "https://example.org/clock.json")!!
        AppSettings.updateMirrorSyncInfo(mirror.id, 42)
        val updated = AppSettings.savedMirrors.first { it.id == mirror.id }
        assertEquals(42, updated.siteCount)
        assertTrue(updated.lastSyncedTime > 1_750_000_000_000L)
        AppSettings.deleteMirror(mirror.id)
    }

    @Test
    fun testBackupHasRealTimestampAndPreferences() {
        val backup = AppSettings.exportFullBackupJson()
        assertTrue(backup.contains("\"preferences\""))
        val tsMatch = Regex("\"exportTimestamp\":\\s*(\\d+)").find(backup)
        assertTrue(tsMatch != null)
        assertTrue(tsMatch!!.groupValues[1].toLong() > 1_750_000_000_000L)
    }

    @Test
    fun testDeletingPrimaryPromotesAnother() {
        val a = AppSettings.addMirror("A", "https://example.org/a.json")!!
        val b = AppSettings.addMirror("B", "https://example.org/b.json")!!
        AppSettings.setPrimaryMirror(a.id)
        AppSettings.deleteMirror(a.id)
        assertTrue(AppSettings.savedMirrors.any { it.isPrimary })
        AppSettings.deleteMirror(b.id)
    }
}
