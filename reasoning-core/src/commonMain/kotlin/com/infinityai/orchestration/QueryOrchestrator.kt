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

        // 1. Classify query
        val queryType = queryPlanner.classify(context.query)
        val retrievalLimit = queryPlanner.suggestRetrievalLimit(queryType)
        logger("[PLAN] QueryType=$queryType, RetrievalLimit=$retrievalLimit")

        // 2. Generate query embedding
        logger("[STEP 1] Generating query embedding...")
        val queryEmbedding = try {
            embeddingProvider.generateEmbedding(context.query)
        } catch (e: Exception) {
            logger("[STEP 1] Embedding failed: ${e.message}. Proceeding without vector search.")
            emptyList()
        }
        logger("[STEP 1] Embedding: ${queryEmbedding.size} dimensions")

        // 3. Retrieve context via hybrid retrieval
        logger("[STEP 2] Hybrid retrieval...")
        val embeddingResults = if (queryEmbedding.isNotEmpty()) {
            vectorSearch(queryEmbedding, retrievalLimit)
        } else {
            emptyList()
        }
        val rankedFiles = hybridRetriever.retrieve(context.query, embeddingResults)
        logger("[STEP 2] Retrieved ${rankedFiles.size} files")

        // 4. Build structured prompt
        logger("[STEP 3] Building structured prompt...")
        val budgets = budgetManager.allocateBudgets()

        val builder = PromptBuilder()
            .query(context.query)
            .mode(context.mode)
            .modelName(context.modelName)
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
}
