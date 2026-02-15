package com.infinityai.reasoning

/**
 * A chunk of a reasoning response, emitted as a stream.
 * Maps to both Ollama's GenerateResponse and OpenAI-compatible SSE delta format.
 */
data class ReasoningChunk(
    /** The text content of this chunk. */
    val content: String,
    /** Optional "thinking" content from reasoning models (e.g. DeepSeek-R1). */
    val thinking: String? = null,
    /** True when this is the final chunk in the stream. */
    val isComplete: Boolean = false,
    /** Token usage stats (populated on final chunk only). */
    val promptTokens: Int? = null,
    val completionTokens: Int? = null,
    val totalTokens: Int? = null
)
