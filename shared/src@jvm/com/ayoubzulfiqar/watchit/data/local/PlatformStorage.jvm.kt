package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

actual object PlatformStorage {

    private val memoryStore = java.util.concurrent.ConcurrentHashMap<String, String>()

    actual fun currentTimeMillis(): Long = System.currentTimeMillis()

    actual fun saveString(key: String, value: String) {
        memoryStore[key] = value
    }

    actual fun loadString(key: String): String? {
        return memoryStore[key]
    }

    actual fun removeString(key: String) {
        memoryStore.remove(key)
    }

    actual fun readTextFromFile(path: String): Result<String> {
        return runCatching {
            val file = File(path)
            if (!file.exists()) {
                throw IllegalArgumentException("File not found at: $path")
            }
            file.readText()
        }
    }

    actual fun getCommonDownloadPaths(): List<String> {
        val home = System.getProperty("user.home") ?: ""
        return listOf(
            "$home/Downloads/sites.json",
            "sites.json"
        )
    }
}

@Composable
actual fun rememberFilePicker(onFileContent: (fileName: String, content: String) -> Unit): () -> Unit {
    return {
        try {
            val chooser = JFileChooser().apply {
                dialogTitle = "Select sites.json catalog"
                fileFilter = FileNameExtensionFilter("JSON Files (*.json)", "json")
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val file = chooser.selectedFile
                onFileContent(file.name, file.readText())
            }
        } catch (_: Exception) {}
    }
}
