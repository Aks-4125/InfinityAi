package com.infinityai.reasoning

/**
 * Abstraction for embedding generation, decoupled from reasoning.
 * Allows different embedding providers (Ollama, cloud, etc.)
 */
interface EmbeddingProvider {
    /** Generate an embedding vector for the given text. */
    suspend fun generateEmbedding(text: String): List<Double>

    /** Check if this provider is currently available. */
    suspend fun isAvailable(): Boolean

    /** Return the dimensionality of the embeddings produced. */
    fun getDimension(): Int
}
