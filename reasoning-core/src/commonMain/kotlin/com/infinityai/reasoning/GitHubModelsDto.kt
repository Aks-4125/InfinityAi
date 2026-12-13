package com.infinityai.reasoning

import kotlinx.serialization.Serializable

/**
 * Request body for GitHub Models API (OpenAI-compatible).
 */
@Serializable
data class GitHubCompletionRequest(
    val model: String,
    val messages: List<GitHubMessage>,
    val stream: Boolean = true,
    val temperature: Double? = null,
    val max_tokens: Int? = null
)

@Serializable
data class GitHubMessage(
    val role: String,
    val content: String
)

/**
 * Response chunk for streaming.
 */
@Serializable
data class GitHubCompletionChunk(
    val id: String? = null,
    val choices: List<GitHubChoice>,
    val usage: GitHubUsage? = null
)

@Serializable
data class GitHubChoice(
    val delta: GitHubDelta,
    val index: Int
)

@Serializable
data class GitHubDelta(
    val content: String? = null,
    val role: String? = null
)

@Serializable
data class GitHubUsage(
    val prompt_tokens: Int,
    val completion_tokens: Int,
    val total_tokens: Int
)

/**
 * Non-streaming response fallback.
 */
@Serializable
data class GitHubCompletionResponse(
    val choices: List<GitHubResponseChoice>
)

@Serializable
data class GitHubResponseChoice(
    val message: GitHubResponseMessage
)

@Serializable
data class GitHubResponseMessage(
    val content: String?
)
