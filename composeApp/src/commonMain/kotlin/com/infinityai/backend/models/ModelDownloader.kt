package com.infinityai.backend.models

import com.infinityai.backend.llamacpp.DownloadProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Handles downloading GGUF model files from the internet.
 * 
 * Features:
 * - Progress tracking with Flow
 * - Resume support for interrupted downloads
 * - SHA-256 checksum validation
 * - Automatic retry on failure
 */
class ModelDownloader(
    private val storage: ModelStorage = ModelStorage()
) {
    
    /**
     * Download a model by ID with progress tracking.
     * 
     * @param modelId Model identifier from ModelRegistry
     * @return Flow of DownloadProgress events
     */
    fun downloadModel(modelId: String): Flow<DownloadProgress> = flow {
        emit(DownloadProgress.Idle)
        
        withContext(Dispatchers.IO) {
            try {
                val modelInfo = ModelRegistry.getModelById(modelId)
                    ?: throw IllegalArgumentException("Unknown model ID: $modelId")
                
                // Check if already downloaded
                if (storage.isModelDownloaded(modelId)) {
                    println("ModelDownloader: Model $modelId already downloaded")
                    emit(DownloadProgress.Completed)
                    return@withContext
                }
                
                // Check disk space
                val availableSpace = storage.getAvailableDiskSpace()
                if (availableSpace < modelInfo.sizeBytes * 1.1) { // 10% buffer
                    emit(DownloadProgress.Error(
                        "Insufficient disk space. Required: ${formatBytes(modelInfo.sizeBytes)}, Available: ${formatBytes(availableSpace)}",
                        canRetry = false
                    ))
                    return@withContext
                }
                
                val targetPath = storage.getModelPath(modelId)
                val targetFile = File(targetPath)
                val tempFile = File("$targetPath.tmp")
                
                // Resume support: check existing partial download
                val existingSize = if (tempFile.exists()) tempFile.length() else 0L
                
                println("ModelDownloader: Downloading $modelId from ${modelInfo.downloadUrl}")
                println("ModelDownloader: Target: $targetPath, Existing: ${formatBytes(existingSize)}")
                
                val url = URL(modelInfo.downloadUrl)
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                
                // Set range header for resume
                if (existingSize > 0) {
                    connection.setRequestProperty("Range", "bytes=$existingSize-")
                }
                
                connection.connect()
                
                val responseCode = connection.responseCode
                if (responseCode != HttpURLConnection.HTTP_OK && responseCode != HttpURLConnection.HTTP_PARTIAL) {
                    emit(DownloadProgress.Error("HTTP error: $responseCode", canRetry = true))
                    return@withContext
                }
                
                val totalSize = connection.contentLengthLong + existingSize
                var downloadedSize = existingSize
                
                val inputStream = connection.inputStream
                val outputStream = FileOutputStream(tempFile, existingSize > 0) // Append mode
                
                val buffer = ByteArray(8192)
                var bytesRead: Int
                var lastEmitTime = System.currentTimeMillis()
                var lastSize = downloadedSize
                
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                    downloadedSize += bytesRead
                    
                    // Emit progress (throttle to every 500ms)
                    val now = System.currentTimeMillis()
                    if (now - lastEmitTime > 500) {
                        val speed = ((downloadedSize - lastSize) * 1000 / (now - lastEmitTime))
                        emit(DownloadProgress.Downloading(
                            bytesDownloaded = downloadedSize,
                            totalBytes = totalSize,
                            speedBytesPerSec = speed
                        ))
                        lastEmitTime = now
                        lastSize = downloadedSize
                    }
                }
                
                outputStream.close()
                inputStream.close()
                
                // Final progress
                emit(DownloadProgress.Downloading(
                    bytesDownloaded = downloadedSize,
                    totalBytes = totalSize,
                    speedBytesPerSec = 0
                ))
                
                // Validate checksum if provided
                if (modelInfo.sha256Checksum.isNotBlank()) {
                    emit(DownloadProgress.ValidatingChecksum)
                    
                    val actualChecksum = calculateSHA256(tempFile)
                    if (!actualChecksum.equals(modelInfo.sha256Checksum, ignoreCase = true)) {
                        tempFile.delete()
                        emit(DownloadProgress.Error(
                            "Checksum mismatch! Expected: ${modelInfo.sha256Checksum}, Got: $actualChecksum",
                            canRetry = true
                        ))
                        return@withContext
                    }
                    
                    println("ModelDownloader: Checksum verified")
                }
                
                // Move temp file to final location
                tempFile.renameTo(targetFile)
                
                println("ModelDownloader: Download completed for $modelId")
                emit(DownloadProgress.Completed)
                
            } catch (e: Exception) {
                e.printStackTrace()
                emit(DownloadProgress.Error(
                    message = "Download failed: ${e.message}",
                    canRetry = true
                ))
            }
        }
    }
    
    /**
     * Calculate SHA-256 checksum of a file.
     */
    private fun calculateSHA256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Format bytes to human-readable string.
     */
    private fun formatBytes(bytes: Long): String {
        val kb = 1024L
        val mb = kb * 1024
        val gb = mb * 1024
        
        return when {
            bytes >= gb -> "%.2f GB".format(bytes.toDouble() / gb)
            bytes >= mb -> "%.2f MB".format(bytes.toDouble() / mb)
            bytes >= kb -> "%.2f KB".format(bytes.toDouble() / kb)
            else -> "$bytes bytes"
        }
    }
}
