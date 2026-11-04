package com.ayoubzulfiqar.watchit.player

import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual object PlatformMediaHandler {

    private fun open(url: String): Boolean {
        return try {
            val nsUrl = NSURL.URLWithString(url) ?: return false
            UIApplication.sharedApplication.openURL(nsUrl)
        } catch (_: Throwable) {
            false
        }
    }

    actual fun openFile(filePath: String, mimeType: String): Boolean = open("file://$filePath")

    actual fun shareFile(filePath: String, mimeType: String): Boolean = false

    actual fun openExternalUrl(url: String, mimeType: String, referer: String?): Boolean = open(url)

    actual fun openInBrowser(url: String): Boolean = open(url)

    actual fun shareText(text: String, subject: String): Boolean = false

    actual fun fileExists(filePath: String): Boolean =
        filePath.isNotBlank() && NSFileManager.defaultManager.fileExistsAtPath(filePath)

    actual fun deleteFile(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        if (!NSFileManager.defaultManager.fileExistsAtPath(filePath)) return true
        return NSFileManager.defaultManager.removeItemAtPath(filePath, null)
    }
}
