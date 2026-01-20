package com.infinityai.backend.indexing

import com.infinityai.backend.OllamaClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class IndexingStatus {
    data class Progress(val filesIndexed: Int, val totalFiles: Int, val currentFile: String) : IndexingStatus()

    object Completed : IndexingStatus()

    data class Error(val message: String) : IndexingStatus()
}

class IndexingService(
    private val ollamaClient: OllamaClient,
    private val vectorDb: VectorDatabase,
    private val logger: (String) -> Unit = {},
) {
    private val fileWalker = FileWalker()

    fun startIndexing(rootPath: String): Flow<IndexingStatus> =
        channelFlow {
            try {
                send(IndexingStatus.Progress(0, 0, "Scanning files..."))
                logger("Scanning files in $rootPath")
                val files = fileWalker.walk(rootPath)
                val totalFiles = files.size
                logger("Found $totalFiles files to index.")

                val semaphore = kotlinx.coroutines.sync.Semaphore(5) // Limit concurrent embedding requests
                val mutex = kotlinx.coroutines.sync.Mutex()
                var processed = 0

                val jobs =
                    files.map { file ->
                        launch {
                            semaphore.withPermit {
                                // Chunk text
                                val chunks = TextChunker.chunk(file.content)

                                for ((index, chunk) in chunks.withIndex()) {
                                    // Generate embedding
                                    val embedding = ollamaClient.generateEmbeddings("nomic-embed-text", chunk)
                                    if (embedding.isNotEmpty()) {
                                        val doc =
                                            VectorDocument(
                                                id = "${file.path}#$index",
                                                filePath = file.path,
                                                content = chunk,
                                                embedding = embedding,
                                            )
                                        // vectorDb.add might not be thread safe? 
                                        // Let's assume we need to sync it or make VectorDatabase thread safe. 
                                        // For now, sync it here.
                                        mutex.withLock {
                                            vectorDb.add(doc)
                                        }
                                        if (index == 0) logger("Indexed chunk 0 for ${file.path.takeLast(20)}...")
                                    } else {
                                        logger("Failed to generate embedding for ${file.path.takeLast(20)} chunk $index")
                                    }
                                }

                                mutex.withLock {
                                    processed++
                                    send(IndexingStatus.Progress(processed, totalFiles, file.path))
                                }
                            }
                        }
                    }

                jobs.forEach { it.join() }

                vectorDb.save()
                logger("Indexing completed. Saved ${vectorDb.count()} docs to DB.")
                send(IndexingStatus.Completed)
            } catch (e: Exception) {
                logger("Indexing Error: ${e.message}")
                send(IndexingStatus.Error(e.message ?: "Unknown error"))
            }
        }
}
