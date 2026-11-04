package com.ayoubzulfiqar.watchit.player

import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI

actual object PlatformMediaHandler {

    private fun browse(url: String): Boolean {
        return try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
                true
            } else {
                val os = System.getProperty("os.name").lowercase()
                val cmd = when {
                    os.contains("mac") -> arrayOf("open", url)
                    os.contains("win") -> arrayOf("rundll32", "url.dll,FileProtocolHandler", url)
                    else -> arrayOf("xdg-open", url)
                }
                ProcessBuilder(*cmd).start()
                true
            }
        } catch (_: Exception) {
            false
        }
    }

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
        return try {
            val file = File(filePath)
            if (!file.exists()) return false
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                Desktop.getDesktop().browseFileDirectory(file)
                true
            } else {
                browse(file.parentFile.toURI().toString())
            }
        } catch (_: Exception) {
            false
        }
    }

    actual fun openExternalUrl(url: String, mimeType: String, referer: String?): Boolean = browse(url)

    actual fun openInBrowser(url: String): Boolean = browse(url)

    actual fun shareText(text: String, subject: String): Boolean {
        return try {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
            true
        } catch (_: Exception) {
            false
        }
    }

    actual fun fileExists(filePath: String): Boolean = filePath.isNotBlank() && File(filePath).exists()

    actual fun deleteFile(filePath: String): Boolean {
        return try {
            val file = File(filePath)
            !file.exists() || file.delete()
        } catch (_: Exception) {
            false
        }
    }
}
