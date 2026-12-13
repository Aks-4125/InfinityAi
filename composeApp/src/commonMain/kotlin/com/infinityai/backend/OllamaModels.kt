package com.infinityai.backend

import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@InternalSerializationApi
@Serializable
data class TagsResponse(val models: List<ModelModel>)

@InternalSerializationApi
@Serializable
data class ModelModel(val name: String)

@InternalSerializationApi
@Serializable
data class PullRequest(val name: String)

@InternalSerializationApi
@Serializable
data class GenerateRequest(val model: String, val prompt: String, val stream: Boolean, val think: Boolean? = null, val context: List<Int>? = null, val options: Map<String, JsonElement>? = null)

@InternalSerializationApi
@Serializable
// Add thinking field for DeepSeek-R1 and other reasoning models
data class GenerateResponse(val response: String? = null, val thinking: String? = null, val context: List<Int>? = null, val prompt_eval_count: Int? = null, val eval_count: Int? = null, val total_duration: Long? = null)

@InternalSerializationApi
@Serializable
data class EmbeddingRequest(val model: String, val prompt: String)

@InternalSerializationApi
@Serializable
data class EmbeddingResponse(val embedding: List<Double>? = null)

@InternalSerializationApi
@Serializable
data class PullResponse(
    val status: String,
    val digest: String? = null,
    val total: Long? = null,
    val completed: Long? = null,
)

sealed class PullProgress {
    data class Status(val status: String) : PullProgress()

    data class Downloading(val progress: Double, val status: String, val completedBytes: Long = 0, val totalBytes: Long = 0) : PullProgress()

    object Completed : PullProgress()

    data class Error(val message: String) : PullProgress()
}
