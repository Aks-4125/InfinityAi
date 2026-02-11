package com.infinityai.platform

import java.io.File

actual object PlatformStorage {
    actual fun getAppDataDir(): String {
        val userHome = System.getProperty("user.home")
        val appDir = File(userHome, ".infinityai")
        if (!appDir.exists()) {
            appDir.mkdirs()
        }
        return appDir.absolutePath
    }

    actual fun writeText(
        path: String,
        content: String,
    ) {
        val file = File(path)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    actual fun readText(path: String): String? {
        val file = File(path)
        return if (file.exists()) file.readText() else null
    }

    actual fun exists(path: String): Boolean {
        return File(path).exists()
    }

    actual fun isFile(path: String): Boolean {
        return File(path).isFile
    }

    actual fun getCurrentTimeMillis(): Long {
        return System.currentTimeMillis()
    }

    actual fun getUsableSpace(path: String): Long {
         return File(path).usableSpace
    }

    actual fun getLastModified(path: String): Long {
        return File(path).lastModified()
    }
}
