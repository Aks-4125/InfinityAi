package com.infinityai.observability

/**
 * Captures metrics for a single query execution.
 */
data class QueryMetrics(
    /** Query text (truncated for storage). */
    val queryPreview: String,
    /** Backend used (ollama, copilot, github-models). */
    val backendName: String,
    /** Embedding generation latency in milliseconds. */
    val embeddingLatencyMs: Long = 0,
    /** Retrieval latency in milliseconds. */
    val retrievalLatencyMs: Long = 0,
    /** LLM generation latency in milliseconds. */
    val generationLatencyMs: Long = 0,
    /** Total end-to-end latency in milliseconds. */
    val totalLatencyMs: Long = 0,
    /** Estimated prompt tokens (chars / 4). */
    val estimatedPromptTokens: Int = 0,
    /** Number of response tokens generated. */
    val responseTokens: Int = 0,
    /** Number of context chunks included. */
    val contextChunkCount: Int = 0,
    /** Number of files in retrieval results. */
    val retrievedFileCount: Int = 0,
    /** Whether the query succeeded. */
    val success: Boolean = true,
    /** Error message if query failed. */
    val errorMessage: String? = null,
    /** Timestamp. */
    val timestampMs: Long = 0
)
