package com.ayoubzulfiqar.watchit.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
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

    private fun allowedRoots(context: Context): List<File> = listOfNotNull(
        runCatching { File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "WatchIt").canonicalFile }.getOrNull(),
        runCatching { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).canonicalFile }.getOrNull(),
        runCatching { context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.canonicalFile }.getOrNull(),
        runCatching { context.filesDir.canonicalFile }.getOrNull()
    )

    private fun isAllowedFile(context: Context, path: String): File? {
        if (path.isBlank()) return null
        val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
        if (!file.isFile || allowedRoots(context).none { file.startsWith(it) }) return null
        return file
    }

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
        val file = isAllowedFile(context, filePath) ?: return false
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
        val file = isAllowedFile(context, filePath) ?: return false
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
            val safeReferer = referer?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching {
                    val uri = Uri.parse(raw)
                    val scheme = uri.scheme
                    val host = uri.host
                    if (scheme != null && host != null) "$scheme://$host" else null
                }.getOrNull()
            }
            if (safeReferer != null) {
                headers += "Referer"
                headers += safeReferer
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
        val context = appContext ?: return false
        return isAllowedFile(context, filePath) != null
    }

    actual fun deleteFile(filePath: String): Boolean {
        val context = appContext ?: return false
        val file = isAllowedFile(context, filePath) ?: return false
        return try {
            file.delete()
        } catch (_: Exception) {
            false
        }
    }
}
