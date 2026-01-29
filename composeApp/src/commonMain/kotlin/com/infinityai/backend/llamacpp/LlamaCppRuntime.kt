package com.infinityai.backend.llamacpp

import kotlinx.coroutines.flow.Flow

/**
 * Platform-agnostic interface for llama.cpp runtime operations.
 * 
 * This expect class provides the contract for:
 * - Loading GGUF models
 * - Generating text with streaming
 * - Generating embeddings
 * - Managing model lifecycle
 * 
 * Platform-specific implementations handle process management and I/O.
 */
expect class LlamaCppRuntime() {
    
    /**
     * Load a GGUF model into memory.
     * 
     * @param config Configuration for model loading (path, context size, GPU layers, etc.)
     * @return True if model loaded successfully, false otherwise
     */
    suspend fun loadModel(config: ModelLoadConfig): Boolean
    
    /**
     * Generate text from a prompt with streaming output.
     * 
     * @param prompt The input prompt text
     * @param options Generation parameters (temperature, top-p, etc.)
     * @return Flow of TokenChunk representing streamed output
     */
    fun generateStream(
        prompt: String,
        options: GenerationOptions = GenerationOptions()
    ): Flow<TokenChunk>
    
    /**
     * Generate an embedding vector for the given text.
     * Uses the currently loaded model (must be an embedding model).
     * 
     * @param text Input text to embed
     * @return Embedding vector as list of doubles
     */
    suspend fun generateEmbedding(text: String): List<Double>
    
    /**
     * Unload the currently loaded model and free resources.
     */
    suspend fun unloadModel()
    
    /**
     * Check if a model is currently loaded.
     * 
     * @return True if model is loaded and ready for inference
     */
    fun isModelLoaded(): Boolean
    
    /**
     * Get the current runtime status.
     * 
     * @return Current LlamaCppStatus
     */
    fun getStatus(): LlamaCppStatus
    
    /**
     * Get information about the currently loaded model.
     * 
     * @return Model name, or null if no model loaded
     */
    fun getCurrentModelName(): String?
}
