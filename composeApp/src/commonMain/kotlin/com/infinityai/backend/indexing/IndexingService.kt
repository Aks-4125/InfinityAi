package com.infinityai.backend.indexing

import com.infinityai.backend.OllamaClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay

sealed class IndexingStatus {
    data class Progress(val filesIndexed: Int, val totalFiles: Int, val currentFile: String) : IndexingStatus()

    object Completed : IndexingStatus()

    data class Error(val message: String) : IndexingStatus()
}

class IndexingService(
    private val ollamaClient: OllamaClient,
    private val vectorDb: VectorDatabase,
    private val embeddingModel: String,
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

                val semaphore = Semaphore(2) // Balanced concurrency to avoid CPU exhaustion
                val mutex = Mutex()
                var processed = 0

                val jobs =
                    files.map { file ->
                        launch {
                            semaphore.withPermit {
                                val chunks = TextChunker.chunk(file.content)

                                for ((index, chunk) in chunks.withIndex()) {
                                    try {
                                        // Generate embedding
                                        val embedding = ollamaClient.generateEmbeddings(embeddingModel, chunk, maxRetries = 2) // Reduced retries for fail-fast
                                        if (embedding.isNotEmpty()) {
                                            val doc =
                                                VectorDocument(
                                                    id = "${file.path}#$index",
                                                    filePath = file.path,
                                                    content = chunk,
                                                    embedding = embedding,
                                                )
                                            // vectorDb.add == thread safe? check later
                                            mutex.withLock {
                                                vectorDb.add(doc)
                                            }
                                            if (index == 0) logger("Indexed chunk 0 for ${file.path.takeLast(20)}...")
                                        } else {
                                            logger("Failed to generate embedding for ${file.path.takeLast(20)} chunk $index (Empty response)")
                                        }
                                    } catch (e: Exception) {
                                        logger("Skipping chunk $index of ${file.path.takeLast(20)} due to error: ${e.message}")
                                        // Continue to next chunk/file. Do not crash.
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
