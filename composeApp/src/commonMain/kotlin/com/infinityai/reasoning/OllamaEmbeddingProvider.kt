@file:OptIn(kotlinx.serialization.InternalSerializationApi::class)

package com.infinityai.reasoning

import com.infinityai.backend.OllamaClient

/**
 * Adapter: wraps OllamaClient.generateEmbeddings() to conform to EmbeddingProvider.
 * Lives in :composeApp because it depends on OllamaClient.
 */
class OllamaEmbeddingProvider(
    private val ollamaClient: OllamaClient,
    private val modelName: String = "qwen3-embedding:0.6b",
    private val dimension: Int = 1024
) : EmbeddingProvider {

    override suspend fun isAvailable(): Boolean {
        return try {
            ollamaClient.checkHealth()
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun generateEmbedding(text: String): List<Double> {
        return ollamaClient.generateEmbeddings(model = modelName, prompt = text)
    }

    override fun getDimension(): Int = dimension
}
