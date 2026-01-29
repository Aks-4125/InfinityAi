package com.infinityai.backend.models

import java.io.File

/**
 * Platform-specific storage operations for GGUF model files.
 * 
 * Handles:
 * - Model directory creation and management
 * - File existence checks
 * - Model deletion
 * - Path resolution
 */
expect class ModelStorage() {
    /**
     * Get the absolute path to the models directory.
     * Platform-specific location (e.g., AppData on Windows, ~/Library on macOS)
     */
    fun getModelsDirectory(): String
    
    /**
     * Get the absolute path to a specific model file.
     * @param modelId Model identifier from ModelRegistry
     * @return Absolute path to the GGUF file
     */
    fun getModelPath(modelId: String): String
    
    /**
     * Check if a model is downloaded and exists.
     * @param modelId Model identifier
     * @return True if model file exists locally
     */
    fun isModelDownloaded(modelId: String): Boolean
    
    /**
     * Delete a model file from local storage.
     * @param modelId Model identifier
     * @return True if deletion was successful
     */
    fun deleteModel(modelId: String): Boolean
    
    /**
     * List all downloaded model IDs.
     * @return List of model IDs that are currently downloaded
     */
    fun listDownloadedModels(): List<String>
    
    /**
     * Get available disk space in bytes.
     * @return Available space on the partition where models are stored
     */
    fun getAvailableDiskSpace(): Long
}
