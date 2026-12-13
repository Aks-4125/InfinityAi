package com.infinityai.config

import com.infinityai.retrieval.RetrievalConfig

/**
 * Supported reasoning backends.
 */
enum class BackendType {
    OLLAMA,
    GITHUB_MODELS;

    companion object {
        fun fromString(value: String): BackendType {
            return when (value.lowercase().trim()) {
                "copilot" -> GITHUB_MODELS // Use GitHub Models as replacement for legacy Copilot config
                "github-models", "github_models" -> GITHUB_MODELS
                else -> OLLAMA
            }
        }
    }
}

/**
 * Application configuration for the cloud reasoning architecture.
 * Loaded from <project>/.ai/config.yaml (or defaults if not present).
 */
data class AppConfig(
    /** Active backend. */
    val activeBackend: BackendType = BackendType.GITHUB_MODELS,
    /** GitHub PAT for cloud backends (Copilot Chat + GitHub Models). */
    val githubToken: String = "",
    /** Model name for GitHub Models backend (e.g., "openai/gpt-4o"). */
    val cloudModel: String = "gpt-4o",
    /** Local Ollama chat model. */
    val ollamaChatModel: String = ModelDefaults.CHAT_MODEL,
    /** Local Ollama embedding model. */
    val ollamaEmbeddingModel: String = ModelDefaults.EMBEDDING_MODEL,
    /** Embedding dimension. */
    val embeddingDimension: Int = 1024,
    /** Context window size in tokens. */
    val contextWindowSize: Int = 32768,
    /** Retrieval configuration. */
    val retrieval: RetrievalConfig = RetrievalConfig(),
    /** Whether to enable secure mode (filters sensitive files from cloud prompts). */
    val secureMode: Boolean = true,
    /** Whether to enable metrics collection. */
    val metricsEnabled: Boolean = true
) {
    companion object {
        /** Create config from a simple key-value map (parsed from YAML). */
        fun fromMap(map: Map<String, String>): AppConfig {
            return AppConfig(
                activeBackend = BackendType.fromString(map["backend"] ?: "ollama"),
                githubToken = map["github_token"] ?: "",
                cloudModel = map["cloud_model"] ?: "openai/gpt-4o",
                ollamaChatModel = map["ollama_chat_model"] ?: ModelDefaults.CHAT_MODEL,
                ollamaEmbeddingModel = map["ollama_embedding_model"] ?: ModelDefaults.EMBEDDING_MODEL,
                embeddingDimension = map["embedding_dimension"]?.toIntOrNull() ?: 1024,
                contextWindowSize = map["context_window"]?.toIntOrNull() ?: 32768,
                secureMode = map["secure_mode"]?.toBooleanStrictOrNull() ?: true,
                metricsEnabled = map["metrics_enabled"]?.toBooleanStrictOrNull() ?: true
            )
        }

        /**
         * Parse a simple YAML-like config file.
         * Supports flat key: value pairs (no nesting).
         */
        fun parseSimpleYaml(content: String): Map<String, String> {
            return content.lines()
                .filter { it.contains(":") && !it.trimStart().startsWith("#") }
                .associate { line ->
                    val (key, value) = line.split(":", limit = 2)
                    key.trim() to value.trim().removeSurrounding("\"")
                }
        }

        /** Default config file path for a project root. */
        fun configFilePath(projectRoot: String): String {
            val sep = if (projectRoot.contains("\\")) "\\" else "/"
            val root = projectRoot.trimEnd('/', '\\')
            return "${root}${sep}.ai${sep}config.yaml"
        }
    }
}
