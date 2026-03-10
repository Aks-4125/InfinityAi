package com.infinityai.backend

import com.infinityai.common.AppConstants
import com.infinityai.platform.PlatformStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI

actual class OllamaManager {

    // ── Bundled process state ───────────────────────────────────────────
    private var bundledProcess: Process? = null
    private var activePort: Int = AppConstants.OLLAMA_PORT

    // ── Existing API (unchanged behavior) ───────────────────────────────

    actual suspend fun isOllamaRunning(): Boolean =
        withContext(Dispatchers.IO) {
            isPortResponsive(activePort)
        }

    actual suspend fun isOllamaInstalled(): Boolean =
        withContext(Dispatchers.IO) {
            // Check if service is responsive
            if (isOllamaRunning()) return@withContext true

            // Fallback: Check if 'ollama' is in PATH
            try {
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
                // Legacy Mode: check connectivity only
                var attempts = 0
                while (attempts < 3) {
                    if (isPortResponsive(activePort)) {
                        println("Ollama HTTP server is responsive.")
                        System.out.flush()
                        return@withContext true
                    }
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

    // ── Bundled Mode API ────────────────────────────────────────────────

    /**
     * Launches the downloaded Ollama binary as a child process.
     *
     * 1. Checks if something is already listening on [port] — if it's Ollama, reuses it.
     * 2. Cleans up any stale process from a previous crash (PID file).
     * 3. Starts `ollama serve` via ProcessBuilder.
     * 4. Registers a JVM shutdown hook to kill the process on exit.
     */
    actual suspend fun startBundled(binaryPath: String, port: Int): Boolean =
        withContext(Dispatchers.IO) {
            try {
                activePort = port

                // ── 1. Check if Ollama is already running on this port ──
                if (isPortResponsive(port)) {
                    println("OllamaManager: Ollama already running on port $port — reusing existing instance.")
                    System.out.flush()
                    return@withContext true
                }

                // ── 2. Clean up stale process from a previous crash ─────
                cleanupStaleProcess()

                // ── 3. Check for port conflict (non-Ollama service) ─────
                if (isPortInUse(port)) {
                    println("OllamaManager: Port $port is in use by another service. Trying fallback port ${AppConstants.OLLAMA_FALLBACK_PORT}.")
                    System.out.flush()
                    activePort = AppConstants.OLLAMA_FALLBACK_PORT
                }

                // ── 4. Validate binary exists ───────────────────────────
                val binaryFile = File(binaryPath)
                if (!binaryFile.exists()) {
                    println("OllamaManager: Binary not found at $binaryPath")
                    System.out.flush()
                    return@withContext false
                }

                // ── 5. Launch process ───────────────────────────────────
                println("OllamaManager: Starting bundled Ollama from $binaryPath on port $activePort")
                System.out.flush()

                val pb = ProcessBuilder(binaryPath, "serve")

                // Environment variables
                pb.environment()["OLLAMA_HOST"] = "127.0.0.1:$activePort"

                // Redirect output to prevent pipe blocking
                pb.redirectErrorStream(true)
                val logFile = File(PlatformStorage.getAppDataDir(), "ollama/ollama.log")
                logFile.parentFile?.mkdirs()
                pb.redirectOutput(ProcessBuilder.Redirect.to(logFile))

                val process = pb.start()
                bundledProcess = process

                // ── 6. Write PID file ───────────────────────────────────
                writePidFile(process)

                // ── 7. Register shutdown hook ───────────────────────────
                Runtime.getRuntime().addShutdownHook(Thread {
                    stopBundledInternal()
                })

                println("OllamaManager: Bundled Ollama process started (PID: ${getProcessId(process)})")
                System.out.flush()
                true

            } catch (e: Exception) {
                println("OllamaManager: Failed to start bundled Ollama: ${e.message}")
                System.out.flush()
                e.printStackTrace()
                false
            }
        }

    actual fun stopBundled() {
        stopBundledInternal()
    }

    actual fun isBundledProcessRunning(): Boolean {
        return bundledProcess?.isAlive == true
    }

    actual fun getActivePort(): Int = activePort

    // ── Private helpers ─────────────────────────────────────────────────

    private fun stopBundledInternal() {
        bundledProcess?.let { process ->
            if (process.isAlive) {
                println("OllamaManager: Stopping bundled Ollama process tree…")
                System.out.flush()

                val pid = getProcessId(process)
                val isWindows = System.getProperty("os.name").lowercase().contains("win")

                if (isWindows && pid > 0) {
                    // Windows: taskkill /F /T kills the entire process tree
                    try {
                        ProcessBuilder("taskkill", "/F", "/T", "/PID", pid.toString())
                            .redirectErrorStream(true)
                            .start()
                            .waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
                    } catch (e: Exception) {
                        println("OllamaManager: taskkill failed, falling back to destroyForcibly: ${e.message}")
                        process.destroyForcibly()
                    }
                } else if (!isWindows && pid > 0) {
                    // Unix: kill the process group
                    try {
                        // Kill process group (negative PID)
                        ProcessBuilder("kill", "-9", "-$pid")
                            .redirectErrorStream(true)
                            .start()
                            .waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
                    } catch (_: Exception) {
                        // Fallback: kill just the process
                        try {
                            ProcessBuilder("kill", "-9", pid.toString())
                                .redirectErrorStream(true)
                                .start()
                                .waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
                        } catch (_: Exception) {}
                    }
                    process.destroyForcibly()
                } else {
                    process.destroyForcibly()
                }

                try {
                    process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
                } catch (_: Exception) {}
            }
            bundledProcess = null
        }
        deletePidFile()
    }

    private fun isPortResponsive(port: Int): Boolean {
        return try {
            val url = URI("http://127.0.0.1:$port").toURL()
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 500
            connection.readTimeout = 500
            connection.responseCode == 200
        } catch (e: Exception) {
            false
        }
    }

    private fun isPortInUse(port: Int): Boolean {
        return try {
            java.net.ServerSocket(port).use { false }
        } catch (e: Exception) {
            true // Port is in use
        }
    }

    // ── PID file management ─────────────────────────────────────────────

    private val pidFile: File
        get() = File(PlatformStorage.getAppDataDir(), "ollama/ollama.pid")

    private fun writePidFile(process: Process) {
        try {
            val pid = getProcessId(process)
            pidFile.parentFile?.mkdirs()
            pidFile.writeText(pid.toString())
        } catch (e: Exception) {
            println("OllamaManager: Failed to write PID file: ${e.message}")
        }
    }

    private fun deletePidFile() {
        try {
            pidFile.delete()
        } catch (_: Exception) {}
    }

    private fun cleanupStaleProcess() {
        if (!pidFile.exists()) return
        try {
            val pid = pidFile.readText().trim().toLongOrNull() ?: return
            println("OllamaManager: Found stale PID file ($pid). Attempting cleanup…")
            System.out.flush()

            val isWindows = System.getProperty("os.name").lowercase().contains("win")
            val killCmd = if (isWindows) {
                listOf("taskkill", "/F", "/T", "/PID", pid.toString())
            } else {
                listOf("kill", "-9", pid.toString())
            }

            try {
                ProcessBuilder(killCmd)
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
            } catch (_: Exception) {}

            deletePidFile()
        } catch (e: Exception) {
            println("OllamaManager: Stale process cleanup failed: ${e.message}")
            deletePidFile()
        }
    }

    private fun getProcessId(process: Process): Long {
        return try {
            process.pid()
        } catch (e: Exception) {
            -1L
        }
    }
}
