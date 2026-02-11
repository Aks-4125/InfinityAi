package com.infinityai.platform

expect object PlatformStorage {
    fun getAppDataDir(): String

    fun writeText(
        path: String,
        content: String,
    )

    fun readText(path: String): String?

    fun exists(path: String): Boolean

    fun isFile(path: String): Boolean

    fun getCurrentTimeMillis(): Long

    fun getUsableSpace(path: String): Long
    
    fun getLastModified(path: String): Long
}
