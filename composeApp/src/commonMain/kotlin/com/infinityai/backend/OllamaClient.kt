package com.infinityai.backend

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import io.ktor.client.plugins.HttpTimeout

class OllamaClient {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { 
                ignoreUnknownKeys = true 
                isLenient = true
            })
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
        return try {
            val response = client.post("$baseUrl/api/pull") {
                contentType(ContentType.Application.Json)
                setBody(PullRequest(name = model))
            }
            response.status.value == 200
        } catch (e: Exception) {
            println("OllamaClient: Error pulling model $model: ${e.message}")
            e.printStackTrace()
            false
        }
    }

    suspend fun generate(model: String, prompt: String): String {
        return try {
            val response: GenerateResponse = client.post("$baseUrl/api/generate") {
                contentType(ContentType.Application.Json)
                setBody(GenerateRequest(model = model, prompt = prompt, stream = false))
            }.body()
            response.response
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }
    suspend fun generateEmbeddings(model: String, prompt: String): List<Double> {
        return try {
            val response = client.post("$baseUrl/api/embeddings") {
                contentType(ContentType.Application.Json)
                setBody(EmbeddingRequest(model = model, prompt = prompt))
            }
            val responseBody = response.bodyAsText()
            println("DEBUG: Raw Embedding Response for $model: $responseBody")
            
            val json = Json { ignoreUnknownKeys = true; isLenient = true }
            val embeddingResponse = json.decodeFromString<EmbeddingResponse>(responseBody)
            embeddingResponse.embedding ?: emptyList() // Handle nullable
        } catch (e: Exception) {
            println("OllamaClient: Error generating embeddings for model $model: ${e.message}")
            // e.printStackTrace()
            emptyList()
        }
    }
}

@Serializable
data class TagsResponse(val models: List<ModelModel>)

@Serializable
data class ModelModel(val name: String)

@Serializable
data class PullRequest(val name: String)

@Serializable
data class GenerateRequest(val model: String, val prompt: String, val stream: Boolean)

@Serializable
data class GenerateResponse(val response: String)

@Serializable
data class EmbeddingRequest(val model: String, val prompt: String)

@Serializable
data class EmbeddingResponse(val embedding: List<Double>? = null)
