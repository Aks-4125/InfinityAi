package com.infinityai.backend

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.json.Json

@OptIn(InternalSerializationApi::class)
class OllamaClient {
    private val client =
        HttpClient {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                    },
                )
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 600000
                connectTimeoutMillis = 5000
                socketTimeoutMillis = 600000
            }
        }

    private val baseUrl = "http://localhost:11434"

    suspend fun getTags(): List<String> {
        return try {
            val response: TagsResponse = client.get("$baseUrl/api/tags").body()
            response.models.map { it.name }
        } catch (e: Exception) {
            println("OllamaClient: Error getting tags: ${e.message}")
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun pullModel(model: String): Boolean {
        // Simple wrapper for backward compatibility if needed, or just use the flow one
        var success = false
        pullModelProgress(model).collect {
            if (it is PullProgress.Completed) success = true
        }
        return success
    }

    fun pullModelProgress(model: String): Flow<PullProgress> =
        flow {
            try {
                client.preparePost("$baseUrl/api/pull") {
                    contentType(ContentType.Application.Json)
                    setBody(PullRequest(name = model))
                }.execute { response ->
                    if (response.status.value != 200) {
                        emit(PullProgress.Error("HTTP ${response.status.value}"))
                        return@execute
                    }

                    val channel = response.bodyAsChannel()
                    while (!channel.isClosedForRead) {
                        val line = channel.readUTF8Line() ?: break
                        if (line.isBlank()) continue

                        try {
                            val json =
                                Json {
                                    ignoreUnknownKeys = true
                                    isLenient = true
                                }
                            val status = json.decodeFromString<PullResponse>(line)

                            if (status.status == "success") {
                                emit(PullProgress.Completed)
                            } else if (status.total != null && status.completed != null && status.total > 0) {
                                val percent = status.completed.toDouble() / status.total.toDouble()
                                emit(PullProgress.Downloading(percent, status.status))
                            } else {
                                emit(PullProgress.Status(status.status))
                            }
                        } catch (e: Exception) {
                            // ignore parsing errors for intermediate lines
                        }
                    }
                    emit(PullProgress.Completed)
                }
            } catch (e: Exception) {
                emit(PullProgress.Error(e.message ?: "Unknown error"))
            }
        }

    fun generateStream(
        model: String,
        prompt: String,
        think: Boolean = false,
        context: List<Int>? = null,
        options: Map<String, kotlinx.serialization.json.JsonElement>? = null,
    ): Flow<GenerateResponse> =
        flow {
            try {
                client.preparePost("$baseUrl/api/generate") {
                    contentType(ContentType.Application.Json)
                    setBody(GenerateRequest(model = model, prompt = prompt, stream = true, think = think, context = context, options = options))
                }.execute { response ->
                    if (response.status.value != 200) {
                        println("OllamaClient: HTTP Error ${response.status.value}")
                        emit(GenerateResponse(response = "Error: HTTP ${response.status.value}"))
                        return@execute
                    }

                    val channel = response.bodyAsChannel()
                    while (!channel.isClosedForRead) {
                        val line = channel.readUTF8Line() ?: break
                        if (line.isBlank()) continue
                        
                        // Debug log for Qwen issue
                        println("DEBUG: Raw Line: $line") 

                        try {
                            val json =
                                Json {
                                    ignoreUnknownKeys = true
                                    isLenient = true
                                }
                            val res = json.decodeFromString<GenerateResponse>(line)
                            emit(res)
                        } catch (e: Exception) {
                            println("OllamaClient Stream Parse Error: ${e.message} | Line: $line")
                        }
                    }
                }
            } catch (e: Exception) {
                emit(GenerateResponse(response = "Error: ${e.message}"))
            }
        }

    suspend fun generate(
        model: String,
        prompt: String,
        context: List<Int>? = null,
        options: Map<String, kotlinx.serialization.json.JsonElement>? = null,
    ): String {
        return try {
            val response: GenerateResponse =
                client.post("$baseUrl/api/generate") {
                    contentType(ContentType.Application.Json)
                    setBody(GenerateRequest(model = model, prompt = prompt, stream = false, context = context, options = options))
                }.body()
            response.response ?: ""
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }

    suspend fun generateEmbeddings(
        model: String,
        prompt: String,
    ): List<Double> {
        return try {
            val response =
                client.post("$baseUrl/api/embeddings") {
                    contentType(ContentType.Application.Json)
                    setBody(EmbeddingRequest(model = model, prompt = prompt))
                }
            val responseBody = response.bodyAsText()
            println("DEBUG: Raw Embedding Response for $model: $responseBody")

            val json =
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
            val embeddingResponse = json.decodeFromString<EmbeddingResponse>(responseBody)
            embeddingResponse.embedding ?: emptyList() // Handle nullable
        } catch (e: Exception) {
            println("OllamaClient: Error generating embeddings for model $model: ${e.message}")
            // e.printStackTrace()
            emptyList()
        }
    }
}
