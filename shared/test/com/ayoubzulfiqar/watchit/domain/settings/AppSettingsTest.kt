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
}
