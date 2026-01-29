package com.infinityai.backend.models

import java.io.File

/**
 * Desktop implementation of ModelStorage using local file system.
 */
actual class ModelStorage {
    
    private val modelsDir: File
    
    init {
        modelsDir = File(getModelsDirectory())
        if (!modelsDir.exists()) {
            modelsDir.mkdirs()
            println("ModelStorage: Created models directory at ${modelsDir.absolutePath}")
        }
    }
    
    actual fun getModelsDirectory(): String {
        // Platform-specific app data directory
        val userHome = System.getProperty("user.home")
        val osName = System.getProperty("os.name").lowercase()
        
        val baseDir = when {
            osName.contains("win") -> {
                // Windows: %APPDATA%\InfinityAI\models
                System.getenv("APPDATA") + File.separator + "InfinityAI"
            }
            osName.contains("mac") -> {
                // macOS: ~/Library/Application Support/InfinityAI
                "$userHome/Library/Application Support/InfinityAI"
            }
            else -> {
                // Linux/Other: ~/.infinityai
                "$userHome/.infinityai"
            }
        }
        
        return baseDir + File.separator + "models"
    }
    
    actual fun getModelPath(modelId: String): String {
        val modelInfo = ModelRegistry.getModelById(modelId)
            ?: throw IllegalArgumentException("Unknown model ID: $modelId")
        
        return modelsDir.absolutePath + File.separator + modelInfo.ggufFileName
    }
    
    actual fun isModelDownloaded(modelId: String): Boolean {
        return try {
            val modelPath = getModelPath(modelId)
            val file = File(modelPath)
            file.exists() && file.length() > 0
        } catch (e: Exception) {
            false
        }
    }
    
    actual fun deleteModel(modelId: String): Boolean {
        return try {
            val modelPath = getModelPath(modelId)
            val file = File(modelPath)
            if (file.exists()) {
                file.delete()
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    actual fun listDownloadedModels(): List<String> {
        if (!modelsDir.exists()) return emptyList()
        
        val downloadedFiles = modelsDir.listFiles()?.map { it.name } ?: emptyList()
        
        return ModelRegistry.AVAILABLE_MODELS
            .filter { modelInfo ->
                downloadedFiles.contains(modelInfo.ggufFileName)
            }
            .map { it.id }
    }
    
    actual fun getAvailableDiskSpace(): Long {
        return modelsDir.usableSpace
    }
}
