package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable

expect object PlatformStorage {
    fun currentTimeMillis(): Long
    fun readTextFromFile(path: String): Result<String>
    fun getCommonDownloadPaths(): List<String>
    fun saveString(key: String, value: String)
    fun loadString(key: String): String?
    fun removeString(key: String)

    /** Writes a private app file (used for large caches such as filter lists). */
    fun writeAppFile(name: String, content: String): Boolean

    /** Reads a private app file written with [writeAppFile], or null when absent. */
    fun readAppFile(name: String): String?

    fun deleteAppFile(name: String): Boolean
}

@Composable
expect fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit
