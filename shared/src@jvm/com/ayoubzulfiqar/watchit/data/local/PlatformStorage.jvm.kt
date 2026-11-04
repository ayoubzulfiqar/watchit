package com.ayoubzulfiqar.watchit.data.local

import androidx.compose.runtime.Composable
import java.io.File
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * Desktop key/value store. Values are persisted to `~/.watchit/storage.properties`
 * (override with the `watchit.storage.dir` system property). Unit-test runs fall back to an
 * in-memory map so tests never touch the developer's real profile.
 */
actual object PlatformStorage {

    private val memoryStore = ConcurrentHashMap<String, String>()
    private val lock = Any()
    private val props = Properties()

    private val isTestEnvironment: Boolean by lazy {
        listOf("org.junit.jupiter.api.Test", "org.junit.Test", "kotlin.test.AssertionsKt").any { name ->
            try {
                Class.forName(name)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    private val storageFile: File? by lazy {
        if (isTestEnvironment) {
            null
        } else {
            try {
                val dirPath = System.getProperty("watchit.storage.dir")
                    ?: (System.getProperty("user.home") ?: ".") + File.separator + ".watchit"
                val dir = File(dirPath)
                if (!dir.exists()) dir.mkdirs()
                File(dir, "storage.properties")
            } catch (_: Exception) {
                null
            }
        }
    }

    private val loaded: Boolean by lazy {
        val file = storageFile
        if (file != null && file.exists()) {
            try {
                file.inputStream().buffered().use { props.load(it) }
            } catch (_: Exception) {
            }
        }
        true
    }

    private fun flush() {
        val file = storageFile ?: return
        try {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.outputStream().buffered().use { props.store(it, "WatchIt desktop storage") }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (_: Exception) {
        }
    }

    actual fun currentTimeMillis(): Long = System.currentTimeMillis()

    actual fun saveString(key: String, value: String) {
        if (storageFile == null) {
            memoryStore[key] = value
            return
        }
        synchronized(lock) {
            loaded
            props.setProperty(key, value)
            flush()
        }
    }

    actual fun loadString(key: String): String? {
        if (storageFile == null) return memoryStore[key]
        return synchronized(lock) {
            loaded
            props.getProperty(key)
        }
    }

    actual fun removeString(key: String) {
        if (storageFile == null) {
            memoryStore.remove(key)
            return
        }
        synchronized(lock) {
            loaded
            props.remove(key)
            flush()
        }
    }

    actual fun readTextFromFile(path: String): Result<String> {
        return runCatching {
            val expanded = if (path.startsWith("~")) (System.getProperty("user.home") ?: "") + path.drop(1) else path
            val file = File(expanded)
            if (!file.exists()) {
                throw IllegalArgumentException("File not found at: $path")
            }
            file.readText()
        }
    }

    private fun appFileDir(): File {
        val base = storageFile?.parentFile ?: File(System.getProperty("java.io.tmpdir") ?: ".", "watchit-test")
        val dir = File(base, "files")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    actual fun writeAppFile(name: String, content: String): Boolean {
        return try {
            val target = File(appFileDir(), name)
            val tmp = File(appFileDir(), "$name.tmp")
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
        return try {
            val f = File(appFileDir(), name)
            if (f.exists()) f.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    actual fun deleteAppFile(name: String): Boolean {
        return try {
            val f = File(appFileDir(), name)
            !f.exists() || f.delete()
        } catch (_: Exception) {
            false
        }
    }

    actual fun getCommonDownloadPaths(): List<String> {
        val home = System.getProperty("user.home") ?: ""
        return listOf(
            "$home/Downloads/sites.json",
            "$home/.watchit/sites.json"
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
        } catch (_: Exception) {
        }
    }
}
