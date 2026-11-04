package com.ayoubzulfiqar.watchit.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

actual object PlatformMediaHandler {
    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    private fun fileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun launch(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    actual fun openFile(filePath: String, mimeType: String): Boolean {
        val context = appContext ?: return false
        val file = File(filePath)
        if (!file.exists()) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(fileUri(context, file), mimeType.ifBlank { "video/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launch(context, Intent.createChooser(intent, "Play with"))
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    actual fun shareFile(filePath: String, mimeType: String): Boolean {
        val context = appContext ?: return false
        val file = File(filePath)
        if (!file.exists()) return false
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, fileUri(context, file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launch(context, Intent.createChooser(intent, "Share Media"))
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Hands the stream to an external player. The `headers` extra is honoured by MX Player, VLC
     * and most Android players so protected CDNs still see the right Referer / User-Agent.
     */
    actual fun openExternalUrl(url: String, mimeType: String, referer: String?): Boolean {
        val context = appContext ?: return false
        if (url.isBlank()) return false
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), mimeType.ifBlank { "video/*" })
            val headers = mutableListOf<String>()
            if (!referer.isNullOrBlank()) {
                headers += "Referer"
                headers += referer
            }
            headers += "User-Agent"
            headers += MOBILE_USER_AGENT
            putExtra("headers", headers.toTypedArray())
            putExtra("title", url.substringBefore('?').substringAfterLast('/'))
        }
        val hasHandler = try {
            context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
        } catch (_: Exception) {
            true
        }
        if (!hasHandler) return false
        return launch(context, Intent.createChooser(intent, "Play stream with"))
    }

    actual fun openInBrowser(url: String): Boolean {
        val context = appContext ?: return false
        if (url.isBlank()) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        return launch(context, Intent.createChooser(intent, "Open with"))
    }

    actual fun shareText(text: String, subject: String): Boolean {
        val context = appContext ?: return false
        if (text.isBlank()) return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        return launch(context, Intent.createChooser(intent, "Share link"))
    }

    actual fun fileExists(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        return try {
            File(filePath).exists()
        } catch (_: Exception) {
            false
        }
    }

    actual fun deleteFile(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        return try {
            val file = File(filePath)
            !file.exists() || file.delete()
        } catch (_: Exception) {
            false
        }
    }
}
