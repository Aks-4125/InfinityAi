package com.infinityai.reasoning

import com.infinityai.prompt.PromptRenderer
import com.infinityai.prompt.StructuredPrompt
import io.ktor.client.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.utils.io.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable

/**
 * Fallback cloud backend — uses the GitHub Models API.
 * Endpoint: https://models.inference.ai.azure.com/chat/completions
 * Auth: Bearer token (GitHub PAT with Models permission).
 * Supports model selection (e.g. "openai/gpt-4o", "anthropic/claude-3.5-sonnet").
 */
class GitHubModelsBackend(
    private val token: String,
    private val model: String = "gpt-4o"
) : ReasoningBackend {

    override val name = "github-models"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val client = HttpClient {
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = HttpTimeout.INFINITE_TIMEOUT_MS
            requestTimeoutMillis = HttpTimeout.INFINITE_TIMEOUT_MS
        }
        expectSuccess = false
    }

    override suspend fun isAvailable(): Boolean = token.isNotBlank()

    override suspend fun generateResponse(
        prompt: StructuredPrompt,
        options: GenerationOptions
    ): Flow<ReasoningChunk> = flow {
        val renderedPrompt = PromptRenderer.render(prompt)

        val messages = buildList {
            add(GitHubMessage("system", "You are a highly skilled AI code assistant."))
            // Include conversation history
            prompt.conversationHistory.forEach {
                add(GitHubMessage(it.role, it.content))
            }
            add(GitHubMessage("user", renderedPrompt))
        }

        val request = GitHubCompletionRequest(
            model = model,
            messages = messages,
            stream = true,
            temperature = options.temperature,
            max_tokens = if (options.maxTokens > 0) options.maxTokens else null
        )

        val body = json.encodeToString(GitHubCompletionRequest.serializer(), request)
        
        // Azure Endpoint (Standard for GitHub Models)
        val endpoint = "https://models.inference.ai.azure.com/chat/completions"
        
        println("GitHubModelsBackend: Sending request to $endpoint")
        println("GitHubModelsBackend: Model=${request.model}")
        println("GitHubModelsBackend: Body=$body")

        val response = client.preparePost(endpoint) {
            contentType(ContentType.Application.Json)
            header("Authorization", "Bearer $token")
            header("Accept", "text/event-stream")
            header("Cache-Control", "no-cache")
            header("Connection", "keep-alive")
            setBody(body)
        }

        response.execute { httpResponse ->
            if (httpResponse.status.value != 200) {
                val errorBody = httpResponse.bodyAsText()
                println("GitHubModelsBackend: Error ${httpResponse.status.value} — $errorBody")
                emit(ReasoningChunk("Error: HTTP ${httpResponse.status.value} — $errorBody", isComplete = true))
                return@execute
            }

            val channel = httpResponse.bodyAsChannel()
            while (!channel.isClosedForRead) {
                val line = channel.readUTF8Line() ?: break
//                println("GitHubModelsBackend: RAW LINE: $line") // DEBUG LOG
                if (line.isBlank()) continue

                // Check for non-streaming JSON response (fallback)
                if (line.trim().startsWith("{")) {
                    try {
                        val response = json.decodeFromString(GitHubCompletionResponse.serializer(), line)
                        // If we got a full response, extract content and finish
                        val content = response.choices.firstOrNull()?.message?.content
                        if (!content.isNullOrEmpty()) {
                            emit(ReasoningChunk(content))
                        }
                        emit(ReasoningChunk("", isComplete = true))
                        return@execute
                    } catch (e: Exception) {
                        // Not a valid completion response or failed to parse, log below
                    }
                }

                if (!line.startsWith("data: ")) {
                    println("GitHubModelsBackend: Received non-data line: $line")
                    continue
                }
                val data = line.removePrefix("data: ").trim()
//                println("GitHubModelsBackend: Received chunk: ${data.take(50)}...") // DEBUG LOG
                if (data == "[DONE]") {
                    emit(ReasoningChunk("", isComplete = true))
                    break
                }

                try {
                    val chunk = json.decodeFromString(GitHubCompletionChunk.serializer(), data)
                    val delta = chunk.choices.firstOrNull()?.delta
                    if (delta != null) {
                        val content = delta.content ?: ""
                        if (content.isNotEmpty()) {
                            emit(ReasoningChunk(content))
                        }
                    }
                    // Emit token usage from final chunk if present
                    if (chunk.usage != null) {
                        emit(ReasoningChunk(
                            "",
                            isComplete = true,
                            promptTokens = chunk.usage.prompt_tokens,
                            completionTokens = chunk.usage.completion_tokens,
                            totalTokens = chunk.usage.total_tokens
                        ))
                    }
                } catch (e: Exception) {
                    // Skip malformed SSE lines
                }
            }
        }
    }
}

// Internal data classes moved to GitHubModelsDto.kt
