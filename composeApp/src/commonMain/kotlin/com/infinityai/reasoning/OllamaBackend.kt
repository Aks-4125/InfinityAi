@file:OptIn(kotlinx.serialization.InternalSerializationApi::class)

package com.infinityai.reasoning

import com.infinityai.backend.OllamaClient
import com.infinityai.config.ModelDefaults
import com.infinityai.prompt.PromptRenderer
import com.infinityai.prompt.StructuredPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Adapter: wraps the existing OllamaClient.generateStream() to conform to ReasoningBackend.
 * Lives in :composeApp because it depends on OllamaClient.
 */
class OllamaBackend(
    private val ollamaClient: OllamaClient,
    private val modelName: String = ModelDefaults.CHAT_MODEL
) : ReasoningBackend {

    override val name = "ollama"

    override suspend fun isAvailable(): Boolean {
        return try {
            ollamaClient.checkHealth()
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun generateResponse(
        prompt: StructuredPrompt,
        options: GenerationOptions
    ): Flow<ReasoningChunk> {
        val renderedPrompt = PromptRenderer.render(prompt)

        val ollamaOptions = buildMap<String, JsonElement> {
            put("temperature", JsonPrimitive(options.temperature))
            put("num_ctx", JsonPrimitive(options.contextWindowSize))
            if (options.maxTokens > 0) {
                put("num_predict", JsonPrimitive(options.maxTokens))
            }
        }

        return ollamaClient.generateStream(
            model = modelName,
            prompt = renderedPrompt,
            think = options.useThinking,
            options = ollamaOptions
        ).map { response ->
            val isFinal = response.context != null
            ReasoningChunk(
                content = response.response ?: "",
                thinking = response.thinking,
                isComplete = isFinal,
                promptTokens = if (isFinal) response.prompt_eval_count else null,
                completionTokens = if (isFinal) response.eval_count else null,
                totalTokens = if (isFinal && response.prompt_eval_count != null && response.eval_count != null)
                    response.prompt_eval_count + response.eval_count else null
            )
        }
    }
}
