package com.infinityai.backend.indexing

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

actual class VectorDatabase actual constructor(private val storagePath: String) {
    private val documents = mutableListOf<VectorDocument>()
    private val json =
        Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        }

    actual fun add(doc: VectorDocument) {
        documents.add(doc)
    }

    actual fun search(
        queryEmbedding: List<Double>,
        limit: Int,
    ): List<VectorDocument> {
        if (documents.isEmpty() || queryEmbedding.isEmpty()) return emptyList()

        return documents.map { doc ->
            val score = cosineSimilarity(queryEmbedding, doc.embedding)
            doc to score
        }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun cosineSimilarity(
        v1: List<Double>,
        v2: List<Double>,
    ): Double {
        val dotProduct = v1.zip(v2).sumOf { it.first * it.second }
        val normA = Math.sqrt(v1.sumOf { it * it })
        val normB = Math.sqrt(v2.sumOf { it * it })
        return if (normA * normB == 0.0) 0.0 else dotProduct / (normA * normB)
    }

    actual fun save() {
        try {
            val file = File(storagePath)
            val data = json.encodeToString(documents)
            file.writeText(data)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Optional load function if we wanted to persist across runs
    actual fun load() {
        try {
            val file = File(storagePath)
            if (file.exists()) {
                val data = file.readText()
                val loaded = json.decodeFromString<List<VectorDocument>>(data)
                documents.clear() // Clear before loading to avoid duplicates
                documents.addAll(loaded)
                println("VectorDatabase loaded ${documents.size} documents from $storagePath")
            } else {
                println("VectorDatabase: No existing index found at $storagePath")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    actual fun count(): Int = documents.size

    actual fun listFiles(): List<String> {
        return documents.map { it.filePath }.distinct()
    }

    actual fun clear() {
        documents.clear()
        val file = File(storagePath)
        if (file.exists()) {
            file.delete()
        }
    }
}
