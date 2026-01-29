package com.infinityai.backend.llamacpp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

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
        
        try {
                currentStatus = LlamaCppStatus.Generating(0)
                
                val binaryPath = binaryManager.getBinaryPath()
                val command = buildGenerateCommand(binaryPath, currentConfig!!, prompt, options)
                
                println("LlamaCppRuntime: Full command: ${command.joinToString(" ")}")
                println("LlamaCppRuntime: Prompt length: ${prompt.length} chars")
                println("LlamaCppRuntime: Generating with command: ${command.take(5).joinToString(" ")}...")
                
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
        }
    }.flowOn(Dispatchers.IO)
    
    actual suspend fun generateEmbedding(text: String): List<Double> = withContext(Dispatchers.IO) {
        if (currentConfig == null) {
            println("LlamaCppRuntime: Cannot generate embedding - no model loaded")
            return@withContext emptyList()
        }
        
        try {
            val binaryPath = binaryManager.getBinaryPath()
            val command = buildEmbeddingCommand(binaryPath, currentConfig!!, text)
            
            println("LlamaCppRuntime: Generating embedding...")
            
            val processBuilder = ProcessBuilder(command)
            processBuilder.redirectErrorStream(true)
            
            val process = processBuilder.start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            
            val output = reader.readText()
            process.waitFor()
            
            println("LlamaCppRuntime: Embedding command output:\n$output")
            
            // Parse embedding output - llama.cpp outputs embeddings as space-separated floats
            // Format: "0.123 -0.456 0.789 ..."
            val embedding = parseEmbeddingOutput(output)
            
            println("LlamaCppRuntime: Generated embedding with ${embedding.size} dimensions")
            embedding
            
        } catch (e: Exception) {
            println("LlamaCppRuntime: Failed to generate embedding: ${e.message}")
            e.printStackTrace()
            emptyList()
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
    
    private fun buildGenerateCommand(
        binaryPath: String,
        config: ModelLoadConfig,
        prompt: String,
        options: GenerationOptions
    ): List<String> {
        val command = mutableListOf(
            binaryPath,
            "-m", config.modelPath,
            "-c", config.contextSize.toString(),
            "-n", options.maxTokens.toString(),
            "--temp", options.temperature.toString(),
            "--top-p", options.topP.toString(),
            "--top-k", options.topK.toString(),
            "--repeat-penalty", options.repeatPenalty.toString()
        )
        
        // GPU layers
        // GPU layers - disabled for now to fix invalid argument error
        /*if (config.gpuLayers != 0) {
            command.add("-ngl")
            command.add(if (config.gpuLayers == -1) "999" else config.gpuLayers.toString())
        }*/
        
        // Threads
        if (config.threads > 0) {
            command.add("-t")
            command.add(config.threads.toString())
        }
        
        // Stop sequences
        options.stopSequences.forEach { stop ->
            command.add("--reverse-prompt")
            command.add(stop)
        }
        
        // Prompt must be last
        command.add("-p")
        command.add(prompt)
        
        return command
    }
    
    private fun buildEmbeddingCommand(
        binaryPath: String,
        config: ModelLoadConfig,
        text: String
    ): List<String> {
        return listOf(
            binaryPath,
            "--embedding",
            "-m", config.modelPath,
            "-p", text
        )
    }
    
    private fun parseEmbeddingOutput(output: String): List<Double> {
        // llama.cpp with --embedding flag outputs vectors in the format:
        // "embedding 0: 0.123 -0.456 0.789 ..."
        // We need to extract the numbers
        
        val lines = output.lines()
        for (line in lines) {
            if (line.trim().startsWith("embedding") || line.contains("vector")) {
                // Extract numbers after the colon or other delimiter
                val vectorPart = line.substringAfter(":")
                    .trim()
                    .split(Regex("\\s+"))
                    .mapNotNull { it.toDoubleOrNull() }
                
                if (vectorPart.isNotEmpty()) {
                    return vectorPart
                }
            }
        }
        
        // Fallback: try to parse entire output as space-separated numbers
        return output.trim()
            .split(Regex("\\s+"))
            .mapNotNull { it.toDoubleOrNull() }
    }
}
