package com.infinityai.backend

actual class OllamaManager {
    actual suspend fun isOllamaRunning(): Boolean = false

    actual suspend fun isOllamaInstalled(): Boolean = false

    actual suspend fun startOllama(): Boolean = false
}
