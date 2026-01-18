package com.infinityai.backend

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

actual class OllamaManager {
    actual suspend fun isOllamaRunning(): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("http://localhost:11434")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 1000 // 1 second timeout
                connection.readTimeout = 1000
                val code = connection.responseCode
                code == 200
            } catch (e: Exception) {
                false
            }
        }

    actual suspend fun isOllamaInstalled(): Boolean =
        withContext(Dispatchers.IO) {
            // 1. Try generic command
            try {
                val process = ProcessBuilder("ollama", "--version").start()
                val exitCode = process.waitFor()
                if (exitCode == 0) return@withContext true
            } catch (e: Exception) {
                // Ignore and try specific paths
            }

            // 2. Try Windows specific default path
            val os = System.getProperty("os.name").lowercase()
            if (os.contains("win")) {
                val userProfile = System.getenv("USERPROFILE")
                val defaultPath = "$userProfile\\AppData\\Local\\Programs\\Ollama\\ollama.exe"
                val file = java.io.File(defaultPath)
                if (file.exists()) return@withContext true
            } else if (os.contains("mac")) {
                // Check common mac paths like /usr/local/bin/ollama or /opt/homebrew/bin/ollama
                val commonPaths = listOf("/usr/local/bin/ollama", "/opt/homebrew/bin/ollama")
                if (commonPaths.any { java.io.File(it).exists() }) return@withContext true
            }

            false
        }

    actual suspend fun startOllama(): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val os = System.getProperty("os.name").lowercase()
                val command =
                    if (os.contains("win")) {
                        listOf("cmd.exe", "/c", "start", "ollama", "serve")
                    } else {
                        listOf("ollama", "serve")
                    }

                ProcessBuilder(command).start()

                var attempts = 0
                while (attempts < 10) {
                    if (isOllamaRunning()) return@withContext true
                    Thread.sleep(1000)
                    attempts++
                }
                false
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
}
