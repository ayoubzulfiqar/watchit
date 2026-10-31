package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable

actual object PlatformStorage {

    actual fun readTextFromFile(path: String): Result<String> {
        return Result.failure(UnsupportedOperationException("Direct file path loading is not supported on iOS sandboxes"))
    }

    actual fun getCommonDownloadPaths(): List<String> = emptyList()
}

@Composable
actual fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit {
    return {}
}
