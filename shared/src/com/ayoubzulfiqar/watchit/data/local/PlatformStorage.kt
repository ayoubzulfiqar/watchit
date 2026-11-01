package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable

expect object PlatformStorage {
    fun currentTimeMillis(): Long
    fun readTextFromFile(path: String): Result<String>
    fun getCommonDownloadPaths(): List<String>
    fun saveString(key: String, value: String)
    fun loadString(key: String): String?
    fun removeString(key: String)
}

@Composable
expect fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit
