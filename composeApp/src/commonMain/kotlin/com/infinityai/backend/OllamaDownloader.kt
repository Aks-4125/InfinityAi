package com.infinityai.backend

import kotlinx.coroutines.flow.Flow

/**
 * State emitted during an Ollama binary download.
 * Defined in commonMain so WizardViewModel can reference it cross-platform.
 */
sealed class OllamaDownloadState {
    object Idle : OllamaDownloadState()
    data class Downloading(val progress: Float, val message: String, val filename: String = "") : OllamaDownloadState()
    object Extracting : OllamaDownloadState()
    object Completed : OllamaDownloadState()
    data class Error(val message: String) : OllamaDownloadState()
}

/**
 * Downloads the platform-specific Ollama binary from GitHub releases.
 * Implemented per-platform (desktop uses JVM I/O).
 */
expect object OllamaDownloader {
    fun isAlreadyDownloaded(): Boolean
    fun getBinaryPath(): String?
    fun download(gpuType: GpuType): Flow<OllamaDownloadState>
}
