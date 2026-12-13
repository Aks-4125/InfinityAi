package com.infinityai.reasoning

import com.infinityai.prompt.StructuredPrompt
import com.infinityai.prompt.PromptRenderer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Strategy pattern dispatcher — holds the current backend and delegates generation.
 * Allows runtime backend switching.
 */
class ReasoningEngine(
    private var activeBackend: ReasoningBackend
) {
    /** The currently active backend name. */
    val currentBackendName: String get() = activeBackend.name

    /** Switch to a different backend at runtime. */
    fun switchBackend(newBackend: ReasoningBackend) {
        activeBackend = newBackend
    }

    /** Generate a response using the active backend. */
    suspend fun generate(
        prompt: StructuredPrompt,
        options: GenerationOptions = GenerationOptions()
    ): Flow<ReasoningChunk> {
        return activeBackend.generateResponse(prompt, options)
    }

    /** Check if the active backend is available. */
    suspend fun isAvailable(): Boolean = activeBackend.isAvailable()
}
