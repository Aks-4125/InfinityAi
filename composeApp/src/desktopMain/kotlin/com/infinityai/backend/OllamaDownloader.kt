package com.infinityai.backend

import com.infinityai.platform.PlatformStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.util.zip.ZipInputStream

/**
 * Desktop (JVM) implementation of OllamaDownloader.
 *
 * Downloads the platform-specific Ollama binary from GitHub releases on first launch.
 * - Windows: Downloads ollama-windows-amd64.zip, extracts ollama.exe
 * - macOS: Downloads Ollama-darwin.zip, extracts the binary
 * - Writes a .version file for upgrade detection
 */
actual object OllamaDownloader {

    private const val OLLAMA_VERSION = "v0.17.7"
    private const val GITHUB_RELEASE_BASE =
        "https://github.com/ollama/ollama/releases/download"

    /** Where the extracted binary lives. */
    private val ollamaDir: File
        get() = File(PlatformStorage.getAppDataDir(), "ollama")

    // ── Public API ──────────────────────────────────────────────────────

    /**
     * Returns true if the Ollama binary has already been downloaded
     * and its version matches the pinned version.
     */
    actual fun isAlreadyDownloaded(): Boolean {
        val binary = getBinaryFile() ?: return false
        if (!binary.exists()) return false
        val versionFile = File(ollamaDir, ".version")
        return versionFile.exists() && versionFile.readText().trim() == OLLAMA_VERSION
    }

    /**
     * Returns the absolute path to the Ollama binary, or null if not downloaded.
     */
    actual fun getBinaryPath(): String? {
        val binary = getBinaryFile() ?: return null
        return if (binary.exists()) binary.absolutePath else null
    }

    /**
     * Downloads and extracts the correct Ollama binary for the current platform.
     * Emits [OllamaDownloadState] updates for UI progress.
     */
    actual fun download(gpuType: GpuType): Flow<OllamaDownloadState> = flow {
        emit(OllamaDownloadState.Downloading(0f, "Preparing download…"))

        try {
            ollamaDir.mkdirs()

            val os = System.getProperty("os.name").lowercase()
            val isWindows = os.contains("win")
            val isMac = os.contains("mac")

            // ── Determine download URL ──────────────────────────────
            val zipFileName = when {
                isWindows -> "ollama-windows-amd64.zip"
                isMac -> "Ollama-darwin.zip"
                else -> "ollama-linux-amd64.tgz"
            }
            val downloadUrl = "$GITHUB_RELEASE_BASE/$OLLAMA_VERSION/$zipFileName"

                // ── Download ────────────────────────────────────────────
                val zipFile = File(ollamaDir, zipFileName)
                emit(OllamaDownloadState.Downloading(0.05f, "Downloading Ollama $OLLAMA_VERSION…"))

                downloadFile(downloadUrl, zipFile) { p, filename ->
                    emit(OllamaDownloadState.Downloading(p, "Downloading Ollama $OLLAMA_VERSION…", filename))
                }

                emit(OllamaDownloadState.Downloading(0.80f, "Download complete. Extracting…", zipFileName))

                // ── Extract ─────────────────────────────────────────────
                emit(OllamaDownloadState.Extracting)
                if (isWindows || isMac) {
                    extractZip(zipFile, ollamaDir)
                }

                // ── Set permissions (macOS/Linux) ───────────────────────
                if (!isWindows) {
                    val binary = getBinaryFile()
                    binary?.let {
                        ProcessBuilder("chmod", "+x", it.absolutePath)
                            .start()
                            .waitFor()
                    }
                }

                // ── Write version file ──────────────────────────────────
                File(ollamaDir, ".version").writeText(OLLAMA_VERSION)

                // ── Cleanup ZIP ─────────────────────────────────────────
                zipFile.delete()

                // ── Optional: AMD ROCm secondary download ───────────────
                if (isWindows && gpuType == GpuType.AMD) {
                    emit(OllamaDownloadState.Downloading(0.90f, "Downloading AMD ROCm libraries…", "ollama-windows-amd64-rocm.zip"))
                    try {
                        val rocmUrl = "$GITHUB_RELEASE_BASE/$OLLAMA_VERSION/ollama-windows-amd64-rocm.zip"
                        val rocmZip = File(ollamaDir, "ollama-windows-amd64-rocm.zip")

                        downloadFile(rocmUrl, rocmZip) { p, filename ->
                            // Map ROCm progress from 0.90 -> 0.99
                            val scaledProgress = 0.90f + (p * 0.09f)
                            emit(OllamaDownloadState.Downloading(scaledProgress, "Downloading AMD ROCm libraries…", filename))
                        }
                        extractZip(rocmZip, ollamaDir)
                        rocmZip.delete()
                    } catch (e: Exception) {
                        println("OllamaDownloader: ROCm download failed (non-critical): ${e.message}")
                        // Non-critical — CUDA/CPU will still work
                    }
                }

                emit(OllamaDownloadState.Completed)

            } catch (e: Exception) {
                // Ignore CancellationException so it aborts properly gracefully
                if (e is kotlinx.coroutines.CancellationException) throw e

                println("OllamaDownloader: Download failed: ${e.message}")
                e.printStackTrace()
                emit(OllamaDownloadState.Error(e.message ?: "Unknown download error"))
            }
        }.flowOn(Dispatchers.IO)

    // ── Private helpers ─────────────────────────────────────────────────

    private fun getBinaryFile(): File? {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> File(ollamaDir, "ollama.exe")
            os.contains("mac") -> File(ollamaDir, "Ollama.app/Contents/Resources/ollama")
            os.contains("nux") || os.contains("nix") -> File(ollamaDir, "ollama")
            else -> null
        }
    }

    /**
     * Downloads a file from [url] to [destination] using HttpURLConnection.
     * Emits progress back via [onProgress] callback.
     */
    private suspend fun downloadFile(
        url: String,
        destination: File,
        onProgress: suspend (progress: Float, message: String) -> Unit
    ) {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000

        // GitHub releases redirect — follow manually if needed
        var finalConnection = connection
        var responseCode = finalConnection.responseCode
        var redirectCount = 0

        while (responseCode in 301..302 && redirectCount < 5) {
            val newUrl = finalConnection.getHeaderField("Location")
            finalConnection.disconnect()
            finalConnection = URI(newUrl).toURL().openConnection() as HttpURLConnection
            finalConnection.instanceFollowRedirects = true
            finalConnection.connectTimeout = 30_000
            finalConnection.readTimeout = 60_000
            responseCode = finalConnection.responseCode
            redirectCount++
        }

        if (responseCode != 200) {
            throw Exception("Download failed: HTTP $responseCode from $url")
        }

        val totalBytes = finalConnection.contentLengthLong
        var downloadedBytes = 0L
        val buffer = ByteArray(8192)

        finalConnection.inputStream.use { input ->
            FileOutputStream(destination).use { output ->
                var bytesRead: Int
                var lastProgressTime = 0L
                val filename = destination.name

                while (input.read(buffer).also { bytesRead = it } != -1) {
                    // Check for coroutine cancellation natively via kotlinx.coroutines
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    
                    output.write(buffer, 0, bytesRead)
                    downloadedBytes += bytesRead

                    val now = System.currentTimeMillis()
                    // Throttle UI updates to roughly 10Hz to avoid overwhelming Compose
                    if (now - lastProgressTime > 100 || downloadedBytes == totalBytes) {
                        lastProgressTime = now
                        val progress = if (totalBytes > 0) downloadedBytes.toFloat() / totalBytes else 0f
                        onProgress(progress, filename)
                    }
                }
            }
        }
        finalConnection.disconnect()
    }

    /**
     * Extracts a ZIP file to the given directory.
     */
    private fun extractZip(zipFile: File, destDir: File) {
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)

                // Security: prevent zip-slip
                if (!outFile.canonicalPath.startsWith(destDir.canonicalPath)) {
                    throw SecurityException("Zip entry is outside target dir: ${entry.name}")
                }

                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        zis.copyTo(fos)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}
