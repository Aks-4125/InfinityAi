package com.infinityai.backend.models

/**
 * Model metadata and download information
 */
data class ModelInfo(
    val id: String,
    val displayName: String,
    val description: String,
    val size: String,
    val sizeBytes: Long,
    val recommendedFor: String,
    val ggufFileName: String,
    val downloadUrl: String,
    val sha256Checksum: String,
    val contextSize: Int,
    val requiredRamGb: Int,
    val licenseName: String,
    val licenseDescription: String,
    val type: ModelType
)

enum class ModelType {
    CHAT,
    EMBEDDING
}

/**
 * Registry of available models with download information.
 * 
 * IMPORTANT: Before deploying, update downloadUrl fields with actual
 * HuggingFace or direct download links to GGUF files.
 */
object ModelRegistry {
    
    val AVAILABLE_MODELS = listOf(
        // Chat Models
        ModelInfo(
            id = "deepseek-r1-7b-q4",
            displayName = "DeepSeek-R1 7B (Q4)",
            description = "Reasoning model with thinking process, 4-bit quantized for efficiency",
            size = "~4.5 GB",
            sizeBytes = 4_500_000_000L,
            recommendedFor = "Balanced speed and quality, good for most tasks",
            ggufFileName = "deepseek-r1-7b-q4_k_m.gguf",
            // TODO: Replace with actual download URL
            downloadUrl = "https://huggingface.co/deepseek-ai/DeepSeek-R1-7B-GGUF/resolve/main/deepseek-r1-7b-q4_k_m.gguf",
            sha256Checksum = "", // TODO: Calculate actual checksum
            contextSize = 8192,
            requiredRamGb = 8,
            licenseName = "MIT",
            licenseDescription = "Open source - Free for commercial and personal use",
            type = ModelType.CHAT
        ),
        
        ModelInfo(
            id = "deepseek-r1-14b-q4",
            displayName = "DeepSeek-R1 14B (Q4)",
            description = "Larger reasoning model with enhanced capabilities, 4-bit quantized",
            size = "~8.5 GB",
            sizeBytes = 8_500_000_000L,
            recommendedFor = "Higher quality responses, requires more RAM",
            ggufFileName = "deepseek-r1-14b-q4_k_m.gguf",
            // TODO: Replace with actual download URL
            downloadUrl = "https://huggingface.co/deepseek-ai/DeepSeek-R1-14B-GGUF/resolve/main/deepseek-r1-14b-q4_k_m.gguf",
            sha256Checksum = "", // TODO: Calculate actual checksum
            contextSize = 8192,
            requiredRamGb = 16,
            licenseName = "MIT",
            licenseDescription = "Open source - Free for commercial and personal use",
            type = ModelType.CHAT
        ),
        
        ModelInfo(
            id = "qwen2.5-coder-14b-q4",
            displayName = "Qwen2.5-Coder 14B (Q4)",
            description = "Specialized coding model optimized for programming tasks, 4-bit quantized",
            size = "~8.7 GB",
            sizeBytes = 8_700_000_000L,
            recommendedFor = "Code generation and understanding",
            ggufFileName = "qwen2.5-coder-14b-q4_k_m.gguf",
            // TODO: Replace with actual download URL
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-14B-Instruct-GGUF/resolve/main/qwen2.5-coder-14b-instruct-q4_k_m.gguf",
            sha256Checksum = "", // TODO: Calculate actual checksum
            contextSize = 32768,
            requiredRamGb = 16,
            licenseName = "Apache 2.0",
            licenseDescription = "Open source - Free for commercial and personal use",
            type = ModelType.CHAT
        ),
        
        // Embedding Model
        ModelInfo(
            id = "nomic-embed-text-v1.5",
            displayName = "Nomic Embed Text v1.5",
            description = "High-quality text embedding model for semantic search and RAG",
            size = "~550 MB",
            sizeBytes = 550_000_000L,
            recommendedFor = "Embedding generation for code indexing",
            ggufFileName = "nomic-embed-text-v1.5-q8_0.gguf",
            // TODO: Replace with actual download URL
            downloadUrl = "https://huggingface.co/nomic-ai/nomic-embed-text-v1.5-GGUF/resolve/main/nomic-embed-text-v1.5.Q8_0.gguf",
            sha256Checksum = "", // TODO: Calculate actual checksum
            contextSize = 2048,
            requiredRamGb = 2,
            licenseName = "Apache 2.0",
            licenseDescription = "Open source - Free for commercial and personal use",
            type = ModelType.EMBEDDING
        )
    )
    
    /**
     * Get model by ID
     */
    fun getModelById(id: String): ModelInfo? {
        return AVAILABLE_MODELS.find { it.id == id }
    }
    
    /**
     * Get all chat models
     */
    fun getChatModels(): List<ModelInfo> {
        return AVAILABLE_MODELS.filter { it.type == ModelType.CHAT }
    }
    
    /**
     * Get all embedding models
     */
    fun getEmbeddingModels(): List<ModelInfo> {
        return AVAILABLE_MODELS.filter { it.type == ModelType.EMBEDDING }
    }
    
    /**
     * Get default embedding model
     */
    fun getDefaultEmbeddingModel(): ModelInfo {
        return getModelById("nomic-embed-text-v1.5")!!
    }
}
