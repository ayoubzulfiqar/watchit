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

    /**
     * Scoped storage (Android 10+) only lets the File API read shared files this app created.
     * For anything else we try the MediaStore Downloads collection by display name before giving up.
     */
    private fun readViaMediaStore(path: String): String? {
        val ctx = appContext ?: return null
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return null
        val displayName = path.substringAfterLast('/')
        if (displayName.isBlank()) return null
        val collections = listOf(
            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            android.provider.MediaStore.Files.getContentUri("external")
        )
        for (collection in collections) {
            try {
                ctx.contentResolver.query(
                    collection,
                    arrayOf(android.provider.MediaStore.MediaColumns._ID),
                    "${android.provider.MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                    arrayOf(displayName),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        val uri = android.content.ContentUris.withAppendedId(collection, id)
                        ctx.contentResolver.openInputStream(uri)?.use { stream ->
                            return stream.bufferedReader().readText()
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    actual fun readTextFromFile(path: String): Result<String> {
        val direct = runCatching {
            val file = File(path)
            if (file.exists() && file.canRead()) file.readText() else null
        }.getOrNull()
        if (direct != null) return Result.success(direct)
        readViaMediaStore(path)?.let { return Result.success(it) }

        return runCatching {
            val file = File(path)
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
                try {
                    return@runCatching file.readText()
                } catch (e: Exception) {
                    throw IllegalArgumentException(
                        "Android blocks direct access to '$path' (scoped storage). Use 'Pick JSON file from device' instead."
                    )
                }
            }
            throw IllegalArgumentException("File not found at: $path. Use 'Pick JSON file from device' to browse.")
        }
    }

    private fun appFileDir(): File? {
        val ctx = appContext ?: return null
        val dir = File(ctx.filesDir, "watchit")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun safeAppFile(name: String): File? {
        if (name.isBlank() || name != File(name).name) return null
        val dir = appFileDir() ?: return null
        val root = runCatching { dir.canonicalFile }.getOrNull() ?: return null
        val file = runCatching { File(dir, name).canonicalFile }.getOrNull() ?: return null
        return file.takeIf { it.startsWith(root) }
    }

    actual fun writeAppFile(name: String, content: String): Boolean {
        val dir = appFileDir() ?: return false
        val target = safeAppFile(name) ?: return false
        return try {
            val tmp = File(dir, "$name.tmp")
            tmp.writeText(content)
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    actual fun readAppFile(name: String): String? {
        val f = safeAppFile(name) ?: return null
        return try {
            if (f.exists()) f.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    actual fun deleteAppFile(name: String): Boolean {
        val f = safeAppFile(name) ?: return false
        return try {
            !f.exists() || f.delete()
        } catch (_: Exception) {
            false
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

/** Resolves the human-readable file name of a content:// URI (document pickers expose opaque ids). */
private fun queryDisplayName(context: Context, uri: android.net.Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
actual fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val fileName = queryDisplayName(context, uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "selected.json"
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
            launcher.launch("application/json")
        } catch (_: Exception) {
            try {
                launcher.launch("*/*")
            } catch (_: Exception) {}
        }
    }
}
