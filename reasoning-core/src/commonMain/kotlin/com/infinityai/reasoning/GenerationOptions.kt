package com.infinityai.reasoning

/**
 * Configuration for a reasoning generation request.
 */
data class GenerationOptions(
    // fallback values just in case
    val contextWindowSize: Int = 32768,
    /** Max tokens to generate. -1 = unlimited / model default. */
    val maxTokens: Int = -1,
    /** Sampling temperature. 0.0 = deterministic, 1.0 = creative. */
    val temperature: Double = 0.7,
    /** Whether to request "thinking" output from reasoning models. */
    val useThinking: Boolean = true
)
