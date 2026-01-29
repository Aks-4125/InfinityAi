package com.infinityai.backend.embeddings

import com.infinityai.backend.llamacpp.LlamaCppRuntime
import com.infinityai.backend.llamacpp.ModelLoadConfig
import com.infinityai.backend.models.ModelRegistry
import com.infinityai.backend.models.ModelStorage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Singleton embedding engine for managing the embedding model lifecycle.
 * 
 * Responsibilities:
 * - Load and maintain embedding model (nomic-embed-text)
 * - Generate embeddings for text chunks
 * - Cache loaded model to avoid reloading
 * - Thread-safe embedding generation
 * 
 * The embedding model stays loaded independently of chat models,
 * optimizing for indexing workflows where embeddings are generated frequently.
 */
class EmbeddingEngine private constructor() {
    
    private val runtime = LlamaCppRuntime()
    private val storage = ModelStorage()
    private val mutex = Mutex()
    private var isInitialized = false
    
    companion object {
        @Volatile
        private var INSTANCE: EmbeddingEngine? = null
        
        fun getInstance(): EmbeddingEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EmbeddingEngine().also { INSTANCE = it }
            }
        }
    }
    
    /**
     * Initialize the embedding engine by loading the default embedding model.
     * Should be called once during app startup.
     * 
     * @return True if initialization successful
     */
    suspend fun initialize(): Boolean = mutex.withLock {
        if (isInitialized) {
            println("EmbeddingEngine: Already initialized")
            return true
        }
        
        try {
            val embeddingModel = ModelRegistry.getDefaultEmbeddingModel()
            
            // Check if model is downloaded
            if (!storage.isModelDownloaded(embeddingModel.id)) {
                println("EmbeddingEngine: Embedding model not downloaded: ${embeddingModel.id}")
                return false
            }
            
            val modelPath = storage.getModelPath(embeddingModel.id)
            val config = ModelLoadConfig(
                modelPath = modelPath,
                contextSize = embeddingModel.contextSize,
                gpuLayers = -1, // Auto-detect GPU
                embedMode = true // Enable embedding mode
            )
            
            println("EmbeddingEngine: Loading embedding model from $modelPath")
            val success = runtime.loadModel(config)
            
            if (success) {
                isInitialized = true
                println("EmbeddingEngine: Initialized successfully")
            } else {
                println("EmbeddingEngine: Failed to load embedding model")
            }
            
            return success
            
        } catch (e: Exception) {
            println("EmbeddingEngine: Initialization error: ${e.message}")
            e.printStackTrace()
            return false
        }
    }
    
    /**
     * Generate an embedding for the given text.
     * 
     * @param text Input text to embed (code chunk, query, etc.)
     * @return Embedding vector (typically 768 dimensions for nomic-embed-text)
     */
    suspend fun generateEmbedding(text: String): List<Double> = mutex.withLock {
        if (!isInitialized) {
            println("EmbeddingEngine: Not initialized, attempting to initialize...")
            if (!initialize()) {
                println("EmbeddingEngine: Cannot generate embedding - initialization failed")
                return emptyList()
            }
        }
        
        try {
            val embedding = runtime.generateEmbedding(text)
            
            if (embedding.isEmpty()) {
                println("EmbeddingEngine: Generated empty embedding for text: ${text.take(50)}...")
                return emptyList()
            }
            
            // Validate embedding dimensions (should be 768 for nomic-embed-text)
            if (embedding.size != 768) {
                println("EmbeddingEngine: Warning - unexpected embedding dimension: ${embedding.size} (expected 768)")
            }
            
            return embedding
            
        } catch (e: Exception) {
            println("EmbeddingEngine: Failed to generate embedding: ${e.message}")
            e.printStackTrace()
            return emptyList()
        }
    }
    
    /**
     * Check if the embedding engine is initialized and ready.
     */
    fun isReady(): Boolean = isInitialized
    
    /**
     * Shutdown the embedding engine and free resources.
     */
    suspend fun shutdown() = mutex.withLock {
        if (isInitialized) {
            runtime.unloadModel()
            isInitialized = false
            println("EmbeddingEngine: Shutdown complete")
        }
    }
}
