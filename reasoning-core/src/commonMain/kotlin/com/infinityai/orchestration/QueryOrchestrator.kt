package com.infinityai.orchestration

import com.infinityai.config.AppConfig
import com.infinityai.prompt.*
import com.infinityai.reasoning.*
import com.infinityai.retrieval.*
import kotlinx.coroutines.flow.Flow
import kotlin.math.log

/**
 * Central query pipeline orchestrator.
 * Absorbs the core reasoning logic from WizardViewModel.internalSubmitQuery:
 *   embedding → retrieval → context assembly → prompt building → reasoning
 *
 * The ViewModel remains responsible for UI state updates (tabs, messages, loading).
 * This class is pure logic with no UI/Compose dependencies.
 */
class QueryOrchestrator(
    private val reasoningEngine: ReasoningEngine,
    private var embeddingProvider: EmbeddingProvider,
    private val hybridRetriever: HybridRetriever = HybridRetriever(),
    private val queryPlanner: QueryPlanner = QueryPlanner(),
    private val budgetManager: ContextBudgetManager = ContextBudgetManager()
) {
    /** Update the embedding provider at runtime (e.g. when config reloads with a different model). */
    fun updateEmbeddingProvider(provider: EmbeddingProvider) {
        embeddingProvider = provider
    }

    /**
     * Input context provided by the ViewModel for a query.
     * Bridges UI state (which the ViewModel knows) into the orchestrator.
     */
    data class QueryContext(
        val query: String,
        val mode: QueryMode = QueryMode.PROJECT,
        /** Currently open file path and content (for single-file mode). */
        val activeFilePath: String? = null,
        val activeFileContent: String? = null,
        /** Conversation history from the chat tab. */
        val conversationHistory: List<ConversationTurn> = emptyList(),
        /** All indexed file paths (from VectorDatabase.listFiles()). */
        val indexedFiles: List<String> = emptyList(),
        /** Knowledge graph JSON (from .ai/knowledge_graph.json). */
        val knowledgeGraphJson: String? = null,
        /** Model name and context window for generation options. */
        val modelName: String = "",
        val contextWindowSize: Int = 32768,
        val useThinking: Boolean = false
    )

    /**
     * Execute the full query pipeline.
     * Returns a Flow of ReasoningChunks for the ViewModel to collect and display.
     *
     * @param context Query context provided by the ViewModel
     * @param vectorSearch Lambda to search the VectorDatabase (injected to avoid circular dep)
     * @param fileReader Lambda to read file contents by path (for explicit file retrieval)
     * @param logger Lambda for structured logging
     */
    suspend fun execute(
        context: QueryContext,
        vectorSearch: suspend (List<Double>, Int) -> List<HybridRetriever.ScoredDocument>,
        fileReader: (String) -> String?,
        logger: (String) -> Unit = {}
    ): Flow<ReasoningChunk> {
        logger("--- QueryOrchestrator Start ---")

        // 1. Plan: classify query, select strategy, extract entities
        val queryPlan = queryPlanner.plan(
            query = context.query,
            activeFilePath = context.activeFilePath,
            indexedFiles = context.indexedFiles,
            conversationHistory = context.conversationHistory
        )
        val retrievalConfig = RetrievalStrategySelector.getConfigForStrategy(queryPlan.retrievalStrategy)
        logger("[PLAN] Type=${queryPlan.primaryType} (${"%.2f".format(queryPlan.confidence)}), " +
                "Strategy=${queryPlan.retrievalStrategy}, FollowUp=${queryPlan.isFollowUp}")
        if (queryPlan.secondaryTypes.isNotEmpty()) {
            logger("[PLAN] Secondary types: ${queryPlan.secondaryTypes}")
        }
        if (queryPlan.extractedEntities.mentionedSymbols.isNotEmpty()) {
            logger("[PLAN] Symbols: ${queryPlan.extractedEntities.mentionedSymbols}")
        }

        // 2. Short-circuit: skip retrieval for OFF_TOPIC / NONE strategy
        if (queryPlan.retrievalStrategy == RetrievalStrategy.NONE) {
            logger("[PLAN] No retrieval needed — pure LLM response")
            val prompt = PromptBuilder()
                .query(context.query)
                .mode(context.mode)
                .modelName(context.modelName)
                .queryPlan(queryPlan)
                .conversationHistory(context.conversationHistory.takeLast(10))
                .build()
            val renderedPrompt = PromptRenderer.render(prompt)
            val estTokens = budgetManager.estimateTokens(renderedPrompt)
            logger("[STEP 3] Prompt built (no retrieval): ~$estTokens tokens")

            val options = GenerationOptions(
                contextWindowSize = context.contextWindowSize,
                temperature = 0.7,
                useThinking = context.useThinking
            )
            return reasoningEngine.generate(prompt, options)
        }

        // 3. Generate query embedding
        logger("[STEP 1] Generating query embedding...")
        val queryEmbedding = try {
            embeddingProvider.generateEmbedding(context.query)
        } catch (e: Exception) {
            logger("[STEP 1] Embedding failed: ${e.message}. Proceeding without vector search.")
            emptyList()
        }
        logger("[STEP 1] Embedding: ${queryEmbedding.size} dimensions")

        // 4. Retrieve context via hybrid retrieval (with dynamic config)
        logger("[STEP 2] Hybrid retrieval (strategy=${queryPlan.retrievalStrategy})...")
        val embeddingResults = if (queryEmbedding.isNotEmpty()) {
            vectorSearch(queryEmbedding, retrievalConfig.topK)
        } else {
            emptyList()
        }

        // Cascading fallback for low-confidence queries
        val rankedFiles = if (queryPlan.retrievalStrategy == RetrievalStrategy.CASCADING) {
            var results = hybridRetriever.retrieve(context.query, embeddingResults, retrievalConfig)

            if (results.size < 3) {
                logger("[FALLBACK] Hybrid returned ${results.size} results. Trying keyword-only...")
                val keywordConfig = RetrievalStrategySelector.getConfigForStrategy(RetrievalStrategy.KEYWORD_ONLY)
                results = hybridRetriever.retrieve(context.query, embeddingResults, keywordConfig)
            }

            if (results.isEmpty()) {
                logger("[FALLBACK] Keyword-only returned 0 results. Trying embedding-only...")
                val embeddingConfig = RetrievalStrategySelector.getConfigForStrategy(RetrievalStrategy.EMBEDDING_ONLY)
                results = hybridRetriever.retrieve(context.query, embeddingResults, embeddingConfig)
            }

            results
        } else {
            hybridRetriever.retrieve(context.query, embeddingResults, retrievalConfig)
        }
        logger("[STEP 2] Retrieved ${rankedFiles.size} files")

        // 5. Build structured prompt
        logger("[STEP 3] Building structured prompt...")
        val budgets = budgetManager.allocateBudgets(queryPlan.contextBudgetProfile)

        val builder = PromptBuilder()
            .query(context.query)
            .mode(context.mode)
            .modelName(context.modelName)
            .queryPlan(queryPlan)  // Thread plan into prompt metadata
        logger("model = ${context.modelName}")

        // Add ranked files (within budget)
        val fittedFiles = budgetManager.fitWithinBudget(
            rankedFiles, { it.content }, budgets["code_context"] ?: 0
        )
        builder.addRankedFiles(fittedFiles)

        // Handle single-file mode: add active file as top-priority context
        if (context.activeFilePath != null && context.activeFileContent != null) {
            builder.addCodeSnippet(
                context.activeFilePath,
                budgetManager.truncateToFit(
                    context.activeFileContent,
                    budgets["explicit_files"] ?: 20000
                ),
                1.0 // highest score
            )
        }

        // Git diff review: extract referenced files and pass diff content
        if (queryPlan.primaryType == QueryPlanner.QueryType.GIT_DIFF_REVIEW) {
            logger("[STEP 3.0] Git diff detected — extracting referenced files")
            builder.diffContent(context.query)

            val diffFilePaths = extractDiffFilePaths(context.query)
            logger("[STEP 3.0] Diff references ${diffFilePaths.size} file(s): $diffFilePaths")

            val referencedBudget = budgets["referenced_files"] ?: 30000
            var usedRefChars = 0
            for (diffPath in diffFilePaths.take(8)) {
                // Try to match diff path against indexed files (diff uses relative paths)
                val matchingFile = context.indexedFiles.find { indexed ->
                    val normalizedIndexed = indexed.replace("\\", "/")
                    normalizedIndexed.endsWith(diffPath) ||
                            normalizedIndexed.contains(diffPath, ignoreCase = true)
                }
                if (matchingFile != null) {
                    val content = fileReader(matchingFile) ?: continue
                    val safeContent = budgetManager.truncateToFit(
                        content, minOf(20000, referencedBudget - usedRefChars)
                    )
                    builder.addCodeSnippet(matchingFile, safeContent, 0.95)
                    usedRefChars += safeContent.length
                    logger("[STEP 3.0] Loaded full context for: $matchingFile")
                }
            }
        }

        // Explicit file retrieval (anti-hallucination: if query mentions a filename, include it)
        val explicitFiles = findExplicitlyMentionedFiles(context.query, context.indexedFiles)
        if (explicitFiles.isNotEmpty()) {
            logger("[STEP 3.1] Explicitly retrieving ${explicitFiles.size} mentioned files")
            val explicitBudget = budgets["explicit_files"] ?: 20000
            var usedChars = 0
            for (filePath in explicitFiles.take(3)) {
                val content = fileReader(filePath) ?: continue
                val safeContent = budgetManager.truncateToFit(content, minOf(20000, explicitBudget - usedChars))
                builder.addCodeSnippet(filePath, safeContent, 0.9)
                usedChars += safeContent.length
            }
        }

        // Project structure
        if (context.indexedFiles.isNotEmpty()) {
            val structureBudget = budgets["project_structure"] ?: 5000
            val limitedFiles = context.indexedFiles.take(800)
            val structureStr = limitedFiles.joinToString("\n")
            builder.projectStructure(
                listOf(budgetManager.truncateToFit(structureStr, structureBudget))
            )
        }

        // Knowledge graph
        if (!context.knowledgeGraphJson.isNullOrBlank()) {
            val kgBudget = budgets["knowledge_graph"] ?: 5000
            builder.knowledgeGraph(
                budgetManager.truncateToFit(context.knowledgeGraphJson, kgBudget)
            )
        }

        // Conversation history
        val historyBudget = budgets["history"] ?: 5000
        val historyTurns = context.conversationHistory.takeLast(10)
        val fittedHistory = budgetManager.fitWithinBudget(
            historyTurns, { it.content }, historyBudget
        )
        builder.conversationHistory(fittedHistory)

        val structuredPrompt = builder.build()

        // Log token estimate
        val renderedPrompt = PromptRenderer.render(structuredPrompt)
        val estTokens = budgetManager.estimateTokens(renderedPrompt)
        logger("[STEP 3] Prompt built: ~$estTokens tokens")
        logger("[STEP 3.1] Context: ~${context.contextWindowSize}")

        // 5. Generate response via reasoning engine
        logger("[STEP 4] Generating response via ${reasoningEngine.currentBackendName}...")
        val options = GenerationOptions(
            contextWindowSize = context.contextWindowSize,
            temperature = 0.7,
            useThinking = context.useThinking
        )
        logger("prompt = $structuredPrompt")

        return reasoningEngine.generate(structuredPrompt, options)
    }

    /**
     * Find files that are explicitly mentioned by name in the query.
     * Anti-hallucination measure: ensures the model sees the actual file content.
     */
    private fun findExplicitlyMentionedFiles(query: String, indexedFiles: List<String>): List<String> {
        return indexedFiles.filter { file ->
            val fileName = file.replace("\\", "/").split("/").last()
            val nameWithoutExt = fileName.substringBeforeLast(".")
            query.contains(fileName, ignoreCase = true) ||
                    (nameWithoutExt.length >= 3 && query.contains(nameWithoutExt, ignoreCase = true))
        }
    }

    /**
     * Extract file paths referenced in a unified diff.
     * Parses "diff --git a/path b/path" and "--- a/path" / "+++ b/path" headers.
     */
    private fun extractDiffFilePaths(diffText: String): List<String> {
        val paths = mutableSetOf<String>()
        DIFF_FILE_REGEX.findAll(diffText).forEach { match ->
            match.groupValues.drop(1).forEach { path ->
                if (path.isNotBlank() && path != "/dev/null") {
                    paths.add(path.trim())
                }
            }
        }
        return paths.toList()
    }

    companion object {
        /** Matches "diff --git a/path b/path", "--- a/path", "+++ b/path" */
        private val DIFF_FILE_REGEX = Regex(
            """(?:diff --git a/(\S+) b/(\S+)|---\s+a/(\S+)|\+\+\+\s+b/(\S+))"""
        )
    }
}
