package com.infinityai.backend.indexing

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

actual class VectorDatabase actual constructor(private val storagePath: String) {
    private val documents = mutableListOf<VectorDocument>()
    private val json =
        Json {
            ignoreUnknownKeys = true
        }

    actual fun getDimension(): Int {
        return if (documents.isNotEmpty()) documents.first().embedding.size else 0
    }

    actual fun add(doc: VectorDocument) {
        documents.add(doc)
    }

    actual fun search(
        queryEmbedding: List<Double>,
        limit: Int,
    ): List<VectorDocument> {
        if (documents.isEmpty() || queryEmbedding.isEmpty()) {
            println("VectorDatabase: Search aborted. Docs=${documents.size}, QueryDim=${queryEmbedding.size}")
            return emptyList()
        }

        val results = documents.map { doc ->
            val score = cosineSimilarity(queryEmbedding, doc.embedding)
            doc to score
        }
        .sortedByDescending { it.second }
        .take(limit)

        if (results.isNotEmpty()) {
            println("VectorDatabase: Top match score: ${results.first().second} for ${results.first().first.filePath.takeLast(30)}")
            println("VectorDatabase: Lowest match score (of top $limit): ${results.last().second}")
        } else {
            println("VectorDatabase: No matches found.")
        }

        return results.map { it.first }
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
            file.parentFile?.mkdirs()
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
                if (data.isBlank()) {
                    documents.clear()
                    return
                }
                
                try {
                    val loaded = json.decodeFromString<List<VectorDocument>>(data)
                    documents.clear() // Clear before loading to avoid duplicates
                    documents.addAll(loaded)
                    println("VectorDatabase loaded ${documents.size} documents from $storagePath")
                } catch (e: Exception) {
                    println("VectorDatabase: CORRUPTION DETECTED in $storagePath. Error: ${e.message}")
                    // Backup corrupt file
                    val backupFile = File("$storagePath.bak")
                    file.copyTo(backupFile, overwrite = true)
                    println("VectorDatabase: Backed up corrupt DB to ${backupFile.absolutePath}")
                    
                    // Reset DB
                    documents.clear()
                    file.delete() // Delete corrupt file so we start fresh
                }
            } else {
                println("VectorDatabase: No existing index found at $storagePath")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Ensure we don't crash, start empty
            documents.clear()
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

    actual fun getLastModified(filePath: String): Long? {
        // Can be optimized with a Map lookup if size grows
        return documents.find { it.filePath == filePath }?.lastModified
    }
    
    actual fun remove(filePath: String) {
        val removed = documents.removeIf { it.filePath == filePath }
        if (removed) {
            println("VectorDatabase: Removed $filePath")
        }
    }
}
