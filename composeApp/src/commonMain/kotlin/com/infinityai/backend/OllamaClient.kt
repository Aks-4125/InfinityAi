package com.infinityai.backend

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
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
import com.infinityai.common.AppConstants

    private suspend fun <T> safeCall(
        operationName: String,
        default: T,
        block: suspend () -> T
    ): T {
        return try {
            block()
        } catch (e: io.ktor.client.plugins.ClientRequestException) {
            println("OllamaClient: $operationName failed: HTTP ${e.response.status}")
            default
        } catch (e: io.ktor.client.plugins.ServerResponseException) {
            println("OllamaClient: $operationName failed: Server Error ${e.response.status}")
            default
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            println("OllamaClient: $operationName timed out")
            default
        } catch (e: Exception) {
            println("OllamaClient: $operationName failed: ${e.message}")
            e.printStackTrace()
            default
        }
    }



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
                requestTimeoutMillis = HttpTimeout.INFINITE_TIMEOUT_MS
                connectTimeoutMillis = AppConstants.TIMEOUT_CONNECT
                socketTimeoutMillis = HttpTimeout.INFINITE_TIMEOUT_MS
            }
        }

    private val baseUrl = AppConstants.OLLAMA_BASE_URL

    suspend fun checkHealth(): Boolean {
        return safeCall("checkHealth", false) {
            println("OllamaClient: Checking Ollama health...")
            System.out.flush()
            val response = client.get("$baseUrl/api/tags")
            response.status.value == 200 && !response.toString().contains("error")
        }
    }

    suspend fun getTags(): List<String> {
        return safeCall("getTags", emptyList()) {
            val response: TagsResponse = client.get("$baseUrl/api/tags").body()
            response.models.map { it.name }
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
                                emit(PullProgress.Downloading(percent, status.status, status.completed, status.total))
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

    suspend fun warmupModel(model: String): Boolean {
        return try {
            println("OllamaClient: Warming up model $model with extended timeout...")
            System.out.flush()

            // Ensure model is present locally. If not, pull it first (may take long).
            val tags = try {
                getTags()
            } catch (e: Exception) {
                println("OllamaClient: Failed to list tags before warmup: ${e.message}")
                emptyList<String>()
            }

            val modelBase = model.split(":").firstOrNull() ?: model
            val modelPresent = tags.any { it.equals(model, ignoreCase = true) || it.contains(modelBase, ignoreCase = true) }

            if (!modelPresent) {
                println("OllamaClient: Model $model not found locally. Pulling model before warmup...")
                System.out.flush()
                val pulled = try {
                    pullModel(model)
                } catch (e: Exception) {
                    println("OllamaClient: Model pull failed: ${e.message}")
                    System.out.flush()
                    false
                }

                if (!pulled) {
                    println("OllamaClient: Model pull did not succeed. Warmup aborted.")
                    System.out.flush()
                    return false
                }
            }

            // After ensuring model files exist, attempt a generate to load into memory
            kotlinx.coroutines.withTimeoutOrNull(240000L) { // 240s (4 minutes) total timeout for warmup
                val response: GenerateResponse = client.post("$baseUrl/api/generate") {
                    contentType(ContentType.Application.Json)
                    timeout {
                        socketTimeoutMillis = 240000 // 240s socket timeout for warmup
                        connectTimeoutMillis = 15000  // 15s connect
                    }
                    setBody(GenerateRequest(
                        model = model,
                        prompt = ".",
                        stream = false
                    ))
                }.body()
                println("OllamaClient: Model $model is now loaded in memory (warmup succeeded)")
                System.out.flush()
                true
            } ?: run {
                println("OllamaClient: Model warmup timed out after 240s - model may still be loading in background")
                System.out.flush()
                false
            }
        } catch (e: Exception) {
            println("OllamaClient: Model warmup failed: ${e.message}")
            System.out.flush()
            e.printStackTrace()
            false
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
            println("model = $model")
            println("prompt = $prompt")
            println("OllamaClient: Starting generateStream flow...")
            System.out.flush()
            var retries = 0
            var lastError: Exception? = null
            
            while (retries < 3) {
                var responseReceived = false
                try {
                    val attemptNum = retries + 1
                    val timeoutMs = if (retries == 0) 30000L else 60000L // 30s first, 60s for retries
                    
                    println("OllamaClient: Preparing POST request to $baseUrl/api/generate (Attempt $attemptNum/3)")
                    System.out.flush()
                    
                    try {
                        println("OllamaClient: Executing POST request (timeout: ${timeoutMs/1000}s)...")
                        System.out.flush()
                        
                            val request = client.preparePost("$baseUrl/api/generate") {
                                contentType(ContentType.Application.Json)
                                setBody(GenerateRequest(model = model, prompt = prompt, stream = true, think = think, context = context, options = options))
                                timeout {
                                    socketTimeoutMillis = HttpTimeout.INFINITE_TIMEOUT_MS
                                    connectTimeoutMillis = 30000
                                }
                            }
                            
                            request.execute { response ->
                                responseReceived = true
                                println("OllamaClient: Got HTTP response. Status: ${response.status}")
                                System.out.flush()
                                
                                if (response.status.value != 200) {
                                    val errorBody = response.bodyAsText()
                                    println("OllamaClient: HTTP Error ${response.status.value} - $errorBody")
                                    System.out.flush()
                                    emit(GenerateResponse(response = "Error: HTTP ${response.status.value} - $errorBody"))
                                    return@execute
                                }

                                println("OllamaClient: Reading response stream...")
                                System.out.flush()
                                val channel = response.bodyAsChannel()
                                var lineReadAttempts = 0
                                var lastReadTime = System.currentTimeMillis()
                                
                                while (!channel.isClosedForRead) {
                                    try {
                                        val line = channel.readUTF8Line() ?: break
                                        lastReadTime = System.currentTimeMillis()
                                        
                                        if (line.isBlank()) continue
                                        lineReadAttempts++

                                        try {
                                            val json = Json {
                                                ignoreUnknownKeys = true
                                                isLenient = true
                                            }
                                            val res = json.decodeFromString<GenerateResponse>(line)
                                            emit(res)
                                        } catch (e: Exception) {
                                            println("OllamaClient Stream Parse Error: ${e.message} | Line: $line")
                                            System.out.flush()
                                        }
                                    } catch (e: Exception) {
                                        println("OllamaClient: Error reading stream line: ${e.message}")
                                        System.out.flush()
                                        break
                                    }
                                }
                                println("OllamaClient: Stream channel closed. Read $lineReadAttempts lines.")
                                System.out.flush()
                            }
                        
                        if (!responseReceived) {
                            throw Exception("POST request timed out after ${timeoutMs/1000} seconds - Ollama did not respond")
                        }
                        
                        println("OllamaClient: Flow completed successfully")
                        System.out.flush()
                        return@flow
                        
                    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                        lastError = Exception("Request execution timed out after ${timeoutMs/1000}s")
                        println("OllamaClient: Execution timeout (Attempt $attemptNum) - ${lastError.message}")
                        System.out.flush()
                    }
                    
                } catch (e: Exception) {
                    lastError = e
                    println("OllamaClient: Exception in generateStream (Attempt ${retries + 1}/3): ${e.message}")
                    System.out.flush()
                    e.printStackTrace()
                    
                    if (retries < 2) {
                        val delayMs = (1000L * (retries + 1))
                        println("OllamaClient: Retrying in ${delayMs}ms...")
                        System.out.flush()
                        kotlinx.coroutines.delay(delayMs)
                    }
                }
                retries++
            }
            
            // All retries exhausted
            val errorMsg = "Failed to connect to Ollama after 3 attempts: ${lastError?.message ?: "Unknown error"}"
            println("OllamaClient: $errorMsg")
            System.out.flush()
            emit(GenerateResponse(response = "Error: $errorMsg"))
        }

    suspend fun generate(
        model: String,
        prompt: String,
        options: Map<String, kotlinx.serialization.json.JsonElement>? = null,
    ): String {
        return try {
            val response: GenerateResponse =
                client.post("$baseUrl/api/generate") {
                    contentType(ContentType.Application.Json)
                    setBody(GenerateRequest(model = model, prompt = prompt, stream = false, options = options))
                }.body()
            response.response ?: ""
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }

    suspend fun generateEmbeddings(model: String, prompt: String, maxRetries: Int = 3): List<Double> {
        var lastException: Exception? = null
        
        repeat(maxRetries) { attempt ->
            try {
                val response = client.post("$baseUrl/api/embeddings") {
                    contentType(ContentType.Application.Json)
                    setBody(EmbeddingRequest(model = model, prompt = prompt))
                }
                val responseBody = response.bodyAsText()
                val json = Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
                val embeddingResponse = json.decodeFromString<EmbeddingResponse>(responseBody)
                println("OllamaClient: Successfully generated embeddings (${embeddingResponse.embedding?.size ?: 0} dimensions)")
                System.out.flush()
                return embeddingResponse.embedding ?: emptyList()
            } catch (e: Exception) {
                lastException = e
                println("OllamaClient: Error generating embeddings for model $model (Attempt ${attempt + 1}/$maxRetries): ${e.message}")
                System.out.flush()
                if (attempt < maxRetries - 1) {
                    val delayMs = (2000L * (attempt + 1)) // Start at 2s, then 4s, 6s, 8s, 10s
                    println("OllamaClient: Retrying in ${delayMs}ms...")
                    System.out.flush()
                    kotlinx.coroutines.delay(delayMs)
                }
            }
        }
        
        throw lastException ?: Exception("Failed to generate embeddings after $maxRetries attempts")
    }

    /**
     * Closes the underlying HTTP client, releasing all connections and threads.
     * Call this on app exit.
     */
    fun close() {
        try {
            client.close()
        } catch (_: Exception) {}
    }
}
