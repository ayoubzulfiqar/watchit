package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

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

    private fun appFilePath(name: String): String {
        val docs = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, platform.Foundation.NSUserDomainMask, true).firstOrNull() as? String ?: ""
        return "$docs/$name"
    }

    actual fun writeAppFile(name: String, content: String): Boolean {
        return try {
            (content as NSString).writeToFile(appFilePath(name), true, NSUTF8StringEncoding, null)
        } catch (_: Throwable) {
            false
        }
    }

    actual fun readAppFile(name: String): String? {
        return try {
            NSString.stringWithContentsOfFile(appFilePath(name), NSUTF8StringEncoding, null)
        } catch (_: Throwable) {
            null
        }
    }

    actual fun deleteAppFile(name: String): Boolean {
        return try {
            val path = appFilePath(name)
            if (!NSFileManager.defaultManager.fileExistsAtPath(path)) true else NSFileManager.defaultManager.removeItemAtPath(path, null)
        } catch (_: Throwable) {
            false
        }
    }

    actual fun getCommonDownloadPaths(): List<String> = emptyList()
}

@Composable
actual fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit {
    return {}
}
