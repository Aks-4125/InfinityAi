package com.infinityai.config

/**
 * Single source of truth for default model identifiers.
 *
 * When changing the default model, update only this file.
 * All consumers (AppConfig, OllamaBackend, WizardViewModel) reference these constants.
 */
object ModelDefaults {
    /** Default Ollama chat model. */
    const val CHAT_MODEL = "qwen3:8b"

    /** Default Ollama embedding model. */
    const val EMBEDDING_MODEL = "qwen3-embedding:0.6b"

    /**
     * Model prefixes that support thinking/reasoning mode.
     * Ollama's `think` parameter will be enabled for any model whose ID
     * starts with one of these prefixes (case-insensitive).
     *
     * Add or remove entries here as new reasoning models are introduced.
     */
    val THINKING_PREFIXES = listOf("qwen3", "deepseek-r1")

    /** Check whether a model ID supports thinking mode. */
    fun supportsThinking(modelId: String): Boolean =
        THINKING_PREFIXES.any { modelId.startsWith(it, ignoreCase = true) }
}
