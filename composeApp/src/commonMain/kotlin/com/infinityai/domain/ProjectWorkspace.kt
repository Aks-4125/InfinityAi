package com.infinityai.domain

import kotlinx.serialization.Serializable

@Serializable
data class ProjectWorkspace(
    val id: String,          // Stable hash of the root path
    val name: String,        // Display name (folder name)
    val rootPath: String,    // Absolute path
    val embeddingDbPath: String, // Path to the lanceDB for this project
    val lastOpened: Long,    // Timestamp
    val lastIndexed: Long,   // Timestamp of last successful full index
    val modelName: String = "deepseek-r1:8b" // The model used for embeddings/chat
)
