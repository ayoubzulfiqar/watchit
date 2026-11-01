package com.ayoubzulfiqar.watchit.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.io.File

actual object PlatformStorage {

    private const val PREFS_NAME = "watchit_persistent_prefs"
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun getPrefs(): SharedPreferences? {
        return appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    actual fun saveString(key: String, value: String) {
        try {
            getPrefs()?.edit()?.putString(key, value)?.apply()
        } catch (_: Exception) {}
    }

    actual fun loadString(key: String): String? {
        return try {
            getPrefs()?.getString(key, null)
        } catch (_: Exception) {
            null
        }
    }

    actual fun removeString(key: String) {
        try {
            getPrefs()?.edit()?.remove(key)?.apply()
        } catch (_: Exception) {}
    }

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
    return {
        try {
            launcher.launch("*/*")
        } catch (_: Exception) {
            try {
                launcher.launch("application/json")
            } catch (_: Exception) {}
        }
    }
}
