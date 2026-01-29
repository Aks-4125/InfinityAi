package com.infinityai.backend.llamacpp

import kotlinx.serialization.Serializable

/**
 * Configuration options for text generation with llama.cpp
 */
@Serializable
data class GenerationOptions(
    val temperature: Float = 0.7f,
    val topP: Float = 0.9f,
    val topK: Int = 40,
    val maxTokens: Int = 2048,
    val stopSequences: List<String> = emptyList(),
    val repeatPenalty: Float = 1.1f,
    val seed: Int = -1 // -1 for random
)

/**
 * Represents a chunk of generated text from llama.cpp streaming output
 */
data class TokenChunk(
    val text: String,
    val isThinking: Boolean = false, // For DeepSeek-R1 <think> tags
    val isDone: Boolean = false,
    val tokensGenerated: Int = 0
)

/**
 * Status of the llama.cpp runtime
 */
sealed class LlamaCppStatus {
    object Idle : LlamaCppStatus()
    
    data class Loading(
        val modelPath: String,
        val progress: String = "Initializing..."
    ) : LlamaCppStatus()
    
    data class Ready(
        val modelName: String,
        val contextSize: Int,
        val gpuLayersLoaded: Int = 0
    ) : LlamaCppStatus()
    
    data class Generating(
        val tokensGenerated: Int,
        val tokensPerSecond: Float = 0f
    ) : LlamaCppStatus()
    
    data class Error(
        val message: String,
        val details: String? = null
    ) : LlamaCppStatus()
}

/**
 * Model loading configuration
 */
data class ModelLoadConfig(
    val modelPath: String,
    val contextSize: Int = 8192,
    val gpuLayers: Int = -1, // -1 for auto-detect, 0 for CPU only
    val threads: Int = -1, // -1 for auto-detect
    val useMmap: Boolean = true,
    val useMlock: Boolean = false,
    val embedMode: Boolean = false // Set true for embedding generation
)

/**
 * Download progress for model files
 */
sealed class DownloadProgress {
    object Idle : DownloadProgress()
    
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long = 0
    ) : DownloadProgress() {
        val progressPercent: Float
            get() = if (totalBytes > 0) (bytesDownloaded.toFloat() / totalBytes.toFloat()) * 100f else 0f
    }
    
    object ValidatingChecksum : DownloadProgress()
    
    object Completed : DownloadProgress()
    
    data class Error(
        val message: String,
        val canRetry: Boolean = true
    ) : DownloadProgress()
}
