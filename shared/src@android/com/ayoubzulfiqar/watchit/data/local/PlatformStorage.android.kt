package com.ayoubzulfiqar.watchit.data.local

import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.io.File

actual object PlatformStorage {

    actual fun readTextFromFile(path: String): Result<String> {
        return runCatching {
            val file = File(path)
            if (file.exists()) {
                return@runCatching file.readText()
            }
            // Try checking inside external storage Download directory if path is relative
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val candidate = File(downloadDir, path)
            if (candidate.exists()) {
                return@runCatching candidate.readText()
            }
            throw IllegalArgumentException("File not found at: $path")
        }
    }

    actual fun getCommonDownloadPaths(): List<String> {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)?.absolutePath ?: "/sdcard/Download"
        return listOf(
            "$downloadDir/sites.json",
            "/sdcard/Download/sites.json",
            "/storage/emulated/0/Download/sites.json"
        )
    }
}

@Composable
actual fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "selected.json"
                val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader().readText()
                }
                if (!text.isNullOrBlank()) {
                    onFileContent(fileName, text)
                }
            } catch (_: Exception) {}
        }
    }
    return { launcher.launch("*/*") }
}
