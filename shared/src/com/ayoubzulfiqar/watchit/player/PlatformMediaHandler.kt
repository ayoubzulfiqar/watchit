package com.ayoubzulfiqar.watchit.player

expect object PlatformMediaHandler {
    fun openFile(filePath: String, mimeType: String): Boolean
    fun shareFile(filePath: String, mimeType: String): Boolean
}
