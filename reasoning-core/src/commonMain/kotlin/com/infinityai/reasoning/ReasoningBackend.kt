package com.infinityai.reasoning

import com.infinityai.prompt.StructuredPrompt
import kotlinx.coroutines.flow.Flow

/**
 * Core abstraction for all reasoning backends (Ollama, Copilot, GitHub Models, etc.)
 * Implementations live in their respective modules.
 */
interface ReasoningBackend {
    /** Human-readable backend name (e.g. "ollama", "copilot", "github-models") */
    val name: String

    /** Stream a response for the given structured prompt. */
    suspend fun generateResponse(
        prompt: StructuredPrompt,
        options: GenerationOptions
    ): Flow<ReasoningChunk>

    /** Check if this backend is currently available. */
    suspend fun isAvailable(): Boolean
}
