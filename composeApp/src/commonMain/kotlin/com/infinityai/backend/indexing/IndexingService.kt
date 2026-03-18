package com.infinityai.backend.indexing

import com.infinityai.backend.OllamaClient
import com.infinityai.platform.PlatformStorage
import com.infinityai.reasoning.EmbeddingProvider
import com.infinityai.retrieval.KeywordIndex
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

    /** Emitted after all files are embedded but post-processing is still running. */
    data class Finalizing(val message: String) : IndexingStatus()

    object Completed : IndexingStatus()

    data class Error(val message: String) : IndexingStatus()
}

class IndexingService(
    private val ollamaClient: OllamaClient,
    private val vectorDb: VectorDatabase,
    private val embeddingModel: String,
    private val chatModel: String,
    private val projectRoot: String? = null,
    private val logger: (String) -> Unit = {},
    /** Optional: use the reasoning-core EmbeddingProvider instead of direct OllamaClient calls. */
    private val embeddingProvider: EmbeddingProvider? = null,
    /** Optional: build a keyword index during indexing for hybrid retrieval. */
    private val keywordIndex: KeywordIndex? = null
) {
    private val fileWalker = FileWalker()

    fun startIndexing(rootPath: String): Flow<IndexingStatus> =
        channelFlow {
            try {
                send(IndexingStatus.Progress(0, 0, "Scanning files..."))
                logger("Scanning files in $rootPath")
                val files = fileWalker.walk(rootPath)
                
                // Differential Indexing Logic
                val filesToEmbed = mutableListOf<String>()
                val existingFiles = vectorDb.listFiles().toSet()
                val currentFilesMap = files.associate { it.path to it }
                
                // 1. Identify changed/new files
                logger("Checking ${files.size} files for changes...")
                files.forEach { file ->
                    val lastMod = PlatformStorage.getLastModified(file.path)
                    val dbTime = vectorDb.getLastModified(file.path)
                    
                    if (dbTime == null || lastMod > dbTime) {
                         filesToEmbed.add(file.path)
                         // Remove old entry if it exists to avoid stale data
                         if (dbTime != null) {
                             vectorDb.remove(file.path)
                         }
                    }
                }
                
                // 2. Identify deleted files
                val deletedFiles = existingFiles - currentFilesMap.keys
                deletedFiles.forEach { path ->
                    vectorDb.remove(path)
                    logger("Removed deleted file: ${path.takeLast(30)}")
                }
                
                val totalFiles = filesToEmbed.size
                if (totalFiles == 0 && deletedFiles.isEmpty()) {
                      logger("Smart Index: No changes detected. Index is up to date.")
                      // We still generate KG because structure might change even if content didn't? 
                      // Actually KG depends on file list. If file list logic in Walk is same, KG is same.
                      // But let's be safe and allow KG regen or maybe skip?
                      // For now, let's proceed to KG gen to be safe.
                } else {
                      logger("Smart Index: Found $totalFiles new/modified files. Indexing...")
                }

                val semaphore = Semaphore(2) // Balanced concurrency to avoid CPU exhaustion
                val mutex = Mutex()
                var processed = 0

                val jobs =
                    files.filter { it.path in filesToEmbed }.map { file ->
                        launch {
                            semaphore.withPermit {
                                val chunks = TextChunker.chunk(file.content)

                                for ((index, chunk) in chunks.withIndex()) {
                                    try {
                                        // Generate embedding via EmbeddingProvider or fallback to OllamaClient
                                        val embedding = generateEmbeddingForChunk(chunk)
                                        if (embedding.isNotEmpty()) {
                                            val doc =
                                                VectorDocument(
                                                    id = "${file.path}#$index",
                                                    filePath = file.path,
                                                    content = chunk,
                                                    embedding = embedding,
                                                    lastModified = PlatformStorage.getLastModified(file.path)
                                                )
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

                send(IndexingStatus.Finalizing("Saving index…"))
                vectorDb.save()
                logger("Indexing completed. Saved ${vectorDb.count()} docs to DB.")

                // Build keyword index if available
                if (keywordIndex != null) {
                    send(IndexingStatus.Finalizing("Building keyword index…"))
                    logger("Building keyword index...")
                    val allDocs = vectorDb.listFiles()
                    allDocs.forEach { filePath ->
                        val content = PlatformStorage.readText(filePath)
                        if (!content.isNullOrBlank()) {
                            keywordIndex.index(filePath, content)
                        }
                    }
                    logger("Keyword index built: ${allDocs.size} files")
                }

                // Hive Mind: Generate Knowledge Graph
                send(IndexingStatus.Finalizing("Generating code anchors…"))
                logger("Generating Code Anchors (Knowledge Graph)...")
                val kgGenerator = KnowledgeGraphGenerator(ollamaClient, chatModel)
                val filePaths = files.map { it.path }
                val kgJson = kgGenerator.generateGraph(filePaths)
                
                // Save KG to .ai folder
                // rootPath usually points to project root.
                // We need to write to $rootPath/.ai/knowledge_graph.json
                // But we are in commonMain, need PlatformStorage.
                // PlatformStorage is available via expectation.
                try {
                   val aiDir = if (rootPath.endsWith("/") || rootPath.endsWith("\\")) "${rootPath}.ai" else "${rootPath}/.ai"
                   // We need to ensure dir exists - PlatformStorage doesn't have mkdirs exposed in common interface easily except via writeText? 
                   // PlatformStorage.writeText handles parent creation.
                   val kgPath = "$aiDir/knowledge_graph.json"
                   com.infinityai.platform.PlatformStorage.writeText(kgPath, kgJson)
                   logger("Saved Knowledge Graph to $kgPath")
                } catch (e: Exception) {
                   logger("Failed to save Knowledge Graph: ${e.message}")
                }

                send(IndexingStatus.Completed)
            } catch (e: Exception) {
                logger("Indexing Error: ${e.message}")
                send(IndexingStatus.Error(e.message ?: "Unknown error"))
            }
        }


    suspend fun indexFile(path: String) {
        try {
            logger("Incremental Indexing: $path")
            val content = PlatformStorage.readText(path) ?: return
            if (content.isBlank()) return

            // 1. Remove existing entries for this file
            vectorDb.remove(path)

            // 2. Chunk and Embed
            val chunks = TextChunker.chunk(content)
            for ((index, chunk) in chunks.withIndex()) {
                try {
                    val embedding = generateEmbeddingForChunk(chunk)
                    if (embedding.isNotEmpty()) {
                        val doc = VectorDocument(
                            id = "${path}#$index",
                            filePath = path,
                            content = chunk,
                            embedding = embedding,
                            lastModified = PlatformStorage.getLastModified(path)
                        )
                        vectorDb.add(doc)
                    }
                } catch (e: Exception) {
                    logger("Error embedding chunk $index of $path: ${e.message}")
                }
            }
            vectorDb.save()
            logger("Indexed $path. DB count: ${vectorDb.count()}")

            // 3. Update Knowledge Graph
            regenerateKnowledgeGraph(vectorDb.listFiles())

        } catch (e: Exception) {
            logger("Error indexing file $path: ${e.message}")
        }
    }

    suspend fun removeFile(path: String) {
        try {
            logger("Removing from index: $path")
            vectorDb.remove(path)
            vectorDb.save()
            regenerateKnowledgeGraph(vectorDb.listFiles())
        } catch (e: Exception) {
            logger("Error removing file $path: ${e.message}")
        }
    }

    private suspend fun regenerateKnowledgeGraph(filePaths: List<String>) {
        if (projectRoot == null) return
        
        try {
            logger("Regenerating Knowledge Graph...")
            val kgGenerator = KnowledgeGraphGenerator(ollamaClient, chatModel)
            val kgJson = kgGenerator.generateGraph(filePaths)
            
            val aiDir = if (projectRoot.endsWith("/") || projectRoot.endsWith("\\")) "${projectRoot}.ai" else "${projectRoot}/.ai"
            val kgPath = "$aiDir/knowledge_graph.json"
            PlatformStorage.writeText(kgPath, kgJson)
            logger("Updated Knowledge Graph at $kgPath")
        } catch (e: Exception) {
            logger("Failed to regenerate Knowledge Graph: ${e.message}")
        }
    }

    /**
     * Generate embedding for a text chunk.
     * Uses EmbeddingProvider if available, falls back to direct OllamaClient call.
     */
    private suspend fun generateEmbeddingForChunk(chunk: String): List<Double> {
        return if (embeddingProvider != null) {
            try {
                embeddingProvider.generateEmbedding(chunk).map { it.toDouble() }
            } catch (e: Exception) {
                logger("EmbeddingProvider failed, falling back to OllamaClient: ${e.message}")
                ollamaClient.generateEmbeddings(embeddingModel, chunk, maxRetries = 2)
            }
        } else {
            ollamaClient.generateEmbeddings(embeddingModel, chunk, maxRetries = 2)
        }
    }
}
