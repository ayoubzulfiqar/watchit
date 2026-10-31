package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable

expect object PlatformStorage {
    fun readTextFromFile(path: String): Result<String>
    fun getCommonDownloadPaths(): List<String>
}

@Composable
expect fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit
