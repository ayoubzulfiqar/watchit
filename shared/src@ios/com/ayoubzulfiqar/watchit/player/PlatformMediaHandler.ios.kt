package com.ayoubzulfiqar.watchit.player

actual object PlatformMediaHandler {
    actual fun openFile(filePath: String, mimeType: String): Boolean = false
    actual fun shareFile(filePath: String, mimeType: String): Boolean = false
}
