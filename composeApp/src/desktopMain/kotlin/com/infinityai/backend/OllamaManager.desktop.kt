package com.infinityai.backend

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Paths

actual class OllamaManager {
    
    // Legacy: No process management. Assume Ollama is running as a service.

    actual suspend fun isOllamaRunning(): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val url = java.net.URI("http://127.0.0.1:11434").toURL()
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 500
                connection.readTimeout = 500
                connection.responseCode == 200
            } catch (e: Exception) {
                false
            }
        }

    actual suspend fun isOllamaInstalled(): Boolean =
        withContext(Dispatchers.IO) {
            // Check if service is responsive
            if (isOllamaRunning()) return@withContext true

            // Fallback: Check if 'ollama' is in PATH
            try {
                // Use 'where' on Windows, 'which' on Unix
                val checkCmd = if (System.getProperty("os.name").lowercase().contains("win")) {
                    listOf("where", "ollama")
                } else {
                    listOf("which", "ollama")
                }
                val pb = ProcessBuilder(checkCmd)
                val process = pb.start()
                process.waitFor() == 0
            } catch (e: Exception) {
                false
            }
        }

    actual suspend fun startOllama(): Boolean =
        withContext(Dispatchers.IO) {
            try {
                // Legacy Mode: We do NOT start the process. We just check connectivity.
                
                var attempts = 0
                while (attempts < 3) {
                    if (isOllamaRunning()) {
                        println("Ollama HTTP server is responsive. Checking models...")
                        System.out.flush()
                        
                        // Warmup: Try to trigger model load
                        try {
                            val client = java.net.http.HttpClient.newHttpClient()
                            val request = java.net.http.HttpRequest.newBuilder()
                                .uri(java.net.URI("http://localhost:11434/api/embeddings"))
                                .header("Content-Type", "application/json")
                                .POST(java.net.http.HttpRequest.BodyPublishers.ofString("""{"model": "nomic-embed-text", "prompt": "warmup"}"""))
                                .build()
                            client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString())
                            println("Model warmup request sent.")
                            System.out.flush()
                        } catch (e: Exception) {
                            println("Warmup warning: ${e.message}")
                        }

                        // List installed models
                        try {
                            val client = java.net.http.HttpClient.newHttpClient()
                            val request = java.net.http.HttpRequest.newBuilder()
                                .uri(java.net.URI("http://localhost:11434/api/tags"))
                                .GET()
                                .build()
                            val response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString())
                            println("Installed Models: ${response.body()}")
                            System.out.flush()
                        } catch (e: Exception) {
                            println("Failed to list models: ${e.message}")
                        }
                        
                        println("Ollama connection verified.")
                        System.out.flush()
                        return@withContext true
                    }
                    // Wait a bit in case user just started it
                    Thread.sleep(1000)
                    attempts++
                }
                
                println("Ollama is not running. Please start the Ollama service manually.")
                System.out.flush()
                false
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    
    // Legacy: Nothing to stop
    private fun stopOllama() {
        // No-op
    }
}
