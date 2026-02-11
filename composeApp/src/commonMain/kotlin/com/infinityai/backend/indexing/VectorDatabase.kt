package com.infinityai.backend.indexing

import kotlinx.serialization.Serializable

@Serializable
data class VectorDocument(
    val id: String,
    val filePath: String,
    val content: String,
    val embedding: List<Double>,
    val lastModified: Long = 0L,
)

expect class VectorDatabase(storagePath: String = "vectors.json") {
    fun getDimension(): Int

    fun add(doc: VectorDocument)

    fun search(
        queryEmbedding: List<Double>,
        limit: Int = 5,
    ): List<VectorDocument>

    fun save()

    fun load()

    fun count(): Int

    fun listFiles(): List<String>

    fun clear()

    fun getLastModified(filePath: String): Long? // Optional metadata not always in DB
    
    fun remove(filePath: String)
}
