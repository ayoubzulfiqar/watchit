package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable

import platform.Foundation.NSUserDefaults

actual object PlatformStorage {

    actual fun currentTimeMillis(): Long = (platform.Foundation.NSDate().timeIntervalSince1970 * 1000.0).toLong()

    actual fun saveString(key: String, value: String) {
        NSUserDefaults.standardUserDefaults.setObject(value, forKey = key)
    }

    actual fun loadString(key: String): String? {
        return NSUserDefaults.standardUserDefaults.stringForKey(key)
    }

    actual fun removeString(key: String) {
        NSUserDefaults.standardUserDefaults.removeObjectForKey(key)
    }

    actual fun readTextFromFile(path: String): Result<String> {
        return Result.failure(UnsupportedOperationException("Direct file path loading is not supported on iOS sandboxes"))
    }

    actual fun getCommonDownloadPaths(): List<String> = emptyList()
}

@Composable
actual fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit {
    return {}
}
