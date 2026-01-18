package com.infinityai.platform

import java.io.File

actual object PlatformStorage {
    actual fun getAppDataDir(): String {
        // Android specific paths usually require Context, but for this quick impl we'll try a generic path
        // In a real Android app, we should inject Context.
        // For now, this is just to satisfy the compiler for the 'desktop' build focus.
        return "/data/data/com.infinityai.app/files"
    }

    actual fun writeText(
        path: String,
        content: String,
    ) {
        // No-op or basic file write if permission allows
        try {
            File(path).writeText(content)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    actual fun readText(path: String): String? {
        val file = File(path)
        return if (file.exists()) file.readText() else null
    }

    actual fun exists(path: String): Boolean {
        return File(path).exists()
    }

    actual fun getCurrentTimeMillis(): Long {
        return System.currentTimeMillis()
    }
}
