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

    actual fun currentTimeMillis(): Long = System.currentTimeMillis()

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
            if (file.exists() && file.canRead()) {
                return@runCatching file.readText()
            }
            // Try checking inside external storage Download directory if path is relative
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val candidate = File(downloadDir, path)
            if (candidate.exists() && candidate.canRead()) {
                return@runCatching candidate.readText()
            }
            // Check app-specific external files dir (never requires runtime permissions)
            appContext?.getExternalFilesDir(null)?.let { extDir ->
                val extCandidate = File(extDir, path.substringAfterLast('/'))
                if (extCandidate.exists() && extCandidate.canRead()) {
                    return@runCatching extCandidate.readText()
                }
            }
            // Check app-specific internal files dir
            appContext?.filesDir?.let { intDir ->
                val intCandidate = File(intDir, path.substringAfterLast('/'))
                if (intCandidate.exists() && intCandidate.canRead()) {
                    return@runCatching intCandidate.readText()
                }
            }
            if (file.exists()) {
                // If it exists but canRead() is false, try reading anyway
                return@runCatching file.readText()
            }
            throw IllegalArgumentException("File not found or inaccessible at: $path")
        }
    }

    actual fun getCommonDownloadPaths(): List<String> {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)?.absolutePath ?: "/sdcard/Download"
        val extAppDir = appContext?.getExternalFilesDir(null)?.absolutePath
        val paths = mutableListOf(
            "$downloadDir/sites.json",
            "/sdcard/Download/sites.json"
        )
        if (extAppDir != null) {
            paths.add(0, "$extAppDir/sites.json")
        }
        return paths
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
