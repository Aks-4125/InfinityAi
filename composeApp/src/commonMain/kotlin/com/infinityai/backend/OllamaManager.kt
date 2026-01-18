package com.infinityai.backend

expect class OllamaManager() {
    suspend fun isOllamaRunning(): Boolean

    suspend fun isOllamaInstalled(): Boolean

    suspend fun startOllama(): Boolean
}
