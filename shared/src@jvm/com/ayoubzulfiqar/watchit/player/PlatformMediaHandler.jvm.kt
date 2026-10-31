package com.ayoubzulfiqar.watchit.player

import java.awt.Desktop
import java.io.File

actual object PlatformMediaHandler {
    actual fun openFile(filePath: String, mimeType: String): Boolean {
        return try {
            val file = File(filePath)
            if (file.exists() && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file)
                true
            } else false
        } catch (_: Exception) {
            false
        }
    }

    actual fun shareFile(filePath: String, mimeType: String): Boolean {
        return false
    }
}
