package com.infinityai.backend.llamacpp

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.ServerSocket


/**
 * Desktop implementation of LlamaCppRuntime using subprocess management.
 * 
 * This implementation:
 * - Spawns llama.cpp as a separate process
 * - Manages process lifecycle (start, stop, cleanup)
 * - Parses stdout for streaming tokens and embeddings
 * - Handles graceful shutdown
 */
actual class LlamaCppRuntime {
    
    private val binaryManager = LlamaCppBinaryManager()
    private var currentProcess: Process? = null
    private var currentConfig: ModelLoadConfig? = null
    private var currentStatus: LlamaCppStatus = LlamaCppStatus.Idle
    
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { 
                ignoreUnknownKeys = true 
                prettyPrint = true
            })
        }
    }
    
    actual suspend fun loadModel(config: ModelLoadConfig): Boolean = withContext(Dispatchers.IO) {
        try {
            // Unload any existing model
            if (currentProcess != null) {
                unloadModel()
            }
            
            currentStatus = LlamaCppStatus.Loading(config.modelPath)
            
            // Validate model file exists
            val modelFile = File(config.modelPath)
            if (!modelFile.exists()) {
                currentStatus = LlamaCppStatus.Error("Model file not found: ${config.modelPath}")
                return@withContext false
            }
            
            // Get binary path
            val binaryPath = binaryManager.getBinaryPath()
            
            // Build command arguments
            val command = buildLoadCommand(binaryPath, config)
            
            println("LlamaCppRuntime: Loading model with command: ${command.joinToString(" ")}")
            
            // Start process in server mode (we'll implement interactive mode first)
            // For now, we'll use a simple approach: spawn process per request
            // This can be optimized later to use interactive mode
            
            currentConfig = config
            currentStatus = LlamaCppStatus.Ready(
                modelName = modelFile.nameWithoutExtension,
                contextSize = config.contextSize,
                gpuLayersLoaded = config.gpuLayers
            )
            
            println("LlamaCppRuntime: Model loaded successfully")
            true
            
        } catch (e: Exception) {
            currentStatus = LlamaCppStatus.Error("Failed to load model", e.message)
            e.printStackTrace()
            false
        }
    }
    
    actual fun generateStream(
        prompt: String,
        options: GenerationOptions
    ): Flow<TokenChunk> = flow {
        if (currentConfig == null) {
            emit(TokenChunk("Error: No model loaded", isDone = true))
            return@flow
        }
        
        var promptFile: File? = null
        
        try {
                currentStatus = LlamaCppStatus.Generating(0)
                
                // Write prompt to temp file to avoid command line limits/issues
                // Normalize line endings for safety
                val safePrompt = prompt.replace("\r\n", "\n")
                promptFile = File.createTempFile("llama_prompt_", ".txt")
                promptFile.writeText(safePrompt, Charsets.UTF_8)
                // promptFile.deleteOnExit() // Fail-safe
                
                println("LlamaCppRuntime: Prompt written to: ${promptFile.absolutePath} (${safePrompt.length} chars)")
                
                val binaryPath = binaryManager.getBinaryPath()
                val command = buildGenerateCommand(binaryPath, currentConfig!!, promptFile.absolutePath, options)
                
                println("LlamaCppRuntime: Full command: ${command.joinToString(" ")}")
                println("LlamaCppRuntime: Generating...")
                
                val processBuilder = ProcessBuilder(command)
                // Don't redirect error stream - we want to read both separately
                processBuilder.redirectErrorStream(false)
                
                val process = processBuilder.start()
                currentProcess = process
                
                // Read both stdout and stderr
                val stdoutReader = BufferedReader(InputStreamReader(process.inputStream))
                val stderrReader = BufferedReader(InputStreamReader(process.errorStream))
                var tokensGenerated = 0
                var inThinkingBlock = false
                val fullOutput = StringBuilder()
                
                // Read stderr in background to see errors
                val stderrThread = Thread {
                    try {
                        stderrReader.forEachLine { line ->
                            println("LlamaCppRuntime: [STDERR] $line")
                        }
                    } catch (e: Exception) {
                        // Ignore
                    }
                }
                stderrThread.start()
                
                // Read stdout for actual output
                var line: String?
                while (stdoutReader.readLine().also { line = it } != null) {
                    val currentLine = line ?: continue
                    
                    println("LlamaCppRuntime: Output line: $currentLine")
                    
                    // Filter garbage from llama.cpp startup
                    if (currentLine.trim().isEmpty() || 
                        currentLine.startsWith("??") || 
                        currentLine.startsWith("build") || 
                        currentLine.startsWith("model") || 
                        currentLine.startsWith("system info") ||
                        currentLine.startsWith(">") || // Prompt echo
                        currentLine == "available commands:" ||
                        currentLine.trim().startsWith("/") // Command help
                        ) {
                        continue
                    }
                    
                    // Check for thinking tags
                    if (currentLine.contains("<think>")) {
                        inThinkingBlock = true
                    }
                    if (currentLine.contains("</think>")) {
                        inThinkingBlock = false
                    }
                    
                    // Emit the line as a token chunk
                    if (currentLine.isNotBlank()) {
                        emit(TokenChunk(
                            text = currentLine + "\n",
                            isThinking = inThinkingBlock,
                            isDone = false,
                            tokensGenerated = ++tokensGenerated
                        ))
                        
                        fullOutput.append(currentLine).append("\n")
                        currentStatus = LlamaCppStatus.Generating(tokensGenerated)
                        
                        println("LlamaCppRuntime: Emitted token chunk: ${currentLine.take(50)}...")
                    }
                }
                
                process.waitFor()
                currentProcess = null
                
                // Emit final done chunk
                emit(TokenChunk("", isDone = true, tokensGenerated = tokensGenerated))
                
                currentStatus = LlamaCppStatus.Ready(
                    modelName = currentConfig!!.modelPath,
                    contextSize = currentConfig!!.contextSize
                )
                
                println("LlamaCppRuntime: Generation completed, $tokensGenerated tokens")
                
        } catch (e: Exception) {
            currentStatus = LlamaCppStatus.Error("Generation failed", e.message)
            emit(TokenChunk("Error: ${e.message}", isDone = true))
            e.printStackTrace()
        } finally {
            // Cleanup prompt file
            try {
                if (promptFile?.exists() == true) {
                    promptFile.delete()
                    println("LlamaCppRuntime: Deleted prompt file")
                }
            } catch (e: Exception) {
                println("LlamaCppRuntime: Failed to delete prompt file: ${e.message}")
            }
        }
    }.flowOn(Dispatchers.IO)
    
    // ...
    
    private fun buildGenerateCommand(
        binaryPath: String,
        config: ModelLoadConfig,
        promptFilePath: String,
        options: GenerationOptions
    ): List<String> {
        val command = mutableListOf<String>()
        command.add(binaryPath)
        
        // Model
        command.add("-m")
        command.add(config.modelPath)
        
        // Context setup
        command.add("-c")
        command.add(config.contextSize.toString())
        
        // Generation params
        command.add("-n")
        command.add(options.maxTokens.toString())
        
        command.add("--temp")
        command.add(options.temperature.toString())
        
        command.add("--top-p")
        command.add(options.topP.toString())
        
        command.add("--top-k")
        command.add(options.topK.toString())
        
        command.add("--repeat-penalty")
        command.add(options.repeatPenalty.toString())
        
        // Threads
        if (config.threads > 0) {
            command.add("-t")
            command.add(config.threads.toString())
        }
        
        // Reverse prompts (Stop sequences)
        options.stopSequences.forEach { stop ->
            if (stop.isNotEmpty()) {
                command.add("--reverse-prompt")
                command.add(stop)
            }
        }
        
        // Prompt file
        command.add("-f")
        command.add(promptFilePath)
        
        return command
    }
    
    actual suspend fun generateEmbedding(text: String): List<Double> = withContext(Dispatchers.IO) {
        if (currentConfig == null) {
            println("LlamaCppRuntime: Cannot generate embedding - no model loaded")
            return@withContext emptyList()
        }
        
        var serverProcess: Process? = null
        try {
            val binaryPath = binaryManager.getServerBinaryPath()
            val port = findFreePort()
            
            // Start llama-server restricted to embeddings
            val command = listOf(
                binaryPath,
                "-m", currentConfig!!.modelPath,
                "--embedding",
                "--port", port.toString(),
                "--ctx-size", currentConfig!!.contextSize.toString(),
                "-ngl", "0" // Force CPU for stability unless configured otherwise
            )
            
            println("LlamaCppRuntime: Starting embedding server on port $port...")
            val pb = ProcessBuilder(command)
            pb.redirectErrorStream(true)
            serverProcess = pb.start()
            
            // Read stdout in background to avoid buffer filling and for debugging
            val reader = BufferedReader(InputStreamReader(serverProcess.inputStream))
            val logThread = Thread {
                try {
                    reader.forEachLine { line ->
                        // println("LlamaServer: $line") // Uncomment for verbose logs
                    }
                } catch (e: Exception) {}
            }
            logThread.start()
            
            // Wait for server to be ready
            if (!waitForServer(port)) {
                println("LlamaCppRuntime: Server failed to start within timeout")
                return@withContext emptyList()
            }
            
            println("LlamaCppRuntime: Generating embedding via HTTP...")
            
            // Llama.cpp server embedding endpoint
            val response = client.post("http://127.0.0.1:$port/embedding") {
                contentType(ContentType.Application.Json)
                setBody(EmbeddingRequest(content = text))
            }
            
            if (response.status != HttpStatusCode.OK) {
                println("LlamaCppRuntime: Server returned error: ${response.status}")
                return@withContext emptyList()
            }
            
            val result = response.body<List<EmbeddingResponseItem>>()
            if (result.isEmpty()) {
                println("LlamaCppRuntime: Empty embedding response")
                return@withContext emptyList()
            }
            
            val item = result[0]
            val embeddingJson = item.embedding
            
            val vector = if (embeddingJson is JsonArray) {
                // Check if it's a list of doubles or list of list of doubles
                if (embeddingJson.isNotEmpty() && embeddingJson[0] is JsonArray) {
                    // Nested array [[0.1, ...]] - take first
                    (embeddingJson[0] as JsonArray).map { it.jsonPrimitive.double }
                } else {
                    // Flat array [0.1, ...]
                    embeddingJson.map { it.jsonPrimitive.double }
                }
            } else {
                emptyList()
            }
            
            println("LlamaCppRuntime: Generated embedding with ${vector.size} dimensions")
            return@withContext vector
            
        } catch (e: Exception) {
            println("LlamaCppRuntime: Failed to generate embedding: ${e.message}")
            e.printStackTrace()
            return@withContext emptyList()
        } finally {
            serverProcess?.destroy()
            // serverProcess?.waitFor() // Don't block independently, let basic cleanup happen
            try {
                // Give it a moment to die gracefully
                delay(100)
                if (serverProcess?.isAlive == true) {
                    serverProcess.destroyForcibly()
                }
            } catch (e: Exception) {}
        }
    }

    private suspend fun waitForServer(port: Int, timeoutMs: Long = 10000): Boolean {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            try {
                val response = client.get("http://127.0.0.1:$port/health")
                if (response.status == HttpStatusCode.OK) return true
            } catch (e: Exception) {
                // Ignore connection reuse errors
            }
            delay(500)
        }
        return false
    }

    private fun findFreePort(): Int {
        try {
            ServerSocket(0).use { return it.localPort }
        } catch (e: Exception) {
            return 8089 // Fallback
        }
    }
    
    actual suspend fun unloadModel() = withContext(Dispatchers.IO) {
        currentProcess?.destroy()
        currentProcess = null
        currentConfig = null
        currentStatus = LlamaCppStatus.Idle
        println("LlamaCppRuntime: Model unloaded")
    }
    
    actual fun isModelLoaded(): Boolean {
        return currentConfig != null
    }
    
    actual fun getStatus(): LlamaCppStatus {
        return currentStatus
    }
    
    actual fun getCurrentModelName(): String? {
        return currentConfig?.modelPath?.let { File(it).nameWithoutExtension }
    }
    
    // --- Helper Methods ---
    
    private fun buildLoadCommand(binaryPath: String, config: ModelLoadConfig): List<String> {
        // For subprocess mode, we don't actually "load" separately
        // We pass model params with each generation request
        // This is a placeholder for future interactive mode
        return listOf(binaryPath, "--version")
    }
    
}

@Serializable
private data class EmbeddingRequest(
    val content: String
)

@Serializable
private data class EmbeddingResponseItem(
    val embedding: JsonElement
)

