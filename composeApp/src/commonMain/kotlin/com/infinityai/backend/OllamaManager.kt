package com.infinityai.backend

expect class OllamaManager() {
    suspend fun isOllamaRunning(): Boolean

    suspend fun isOllamaInstalled(): Boolean

    suspend fun startOllama(): Boolean

    // Bundled mode: process lifecycle management
    suspend fun startBundled(binaryPath: String, port: Int = 11434): Boolean
    fun stopBundled()
    fun isBundledProcessRunning(): Boolean
    fun getActivePort(): Int
}
