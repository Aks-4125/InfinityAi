package com.infinityai.orchestration

/**
 * Manages token budgets for context injection.
 * Ensures the assembled prompt fits within the model's context window.
 */
class ContextBudgetManager(
    /** Total context window size in tokens. */
    private val contextWindowSize: Int = 32768,
    /** Reserved tokens for the system prompt + user query. */
    private val reservedTokens: Int = 2000,
    /** Reserved tokens for the model's response generation. */
    private val responseReserve: Int = 4096
) {
    /** Approximate chars-per-token ratio (rough heuristic for code). */
    private val charsPerToken = 4

    /** Available tokens for context (files, history, knowledge graph). */
    val availableContextTokens: Int
        get() = contextWindowSize - reservedTokens - responseReserve

    /** Available characters for context. */
    val availableContextChars: Int
        get() = availableContextTokens * charsPerToken

    /**
     * Estimate the token count for a given text.
     */
    fun estimateTokens(text: String): Int = text.length / charsPerToken

    /**
     * Trim a list of content strings to fit within the available budget.
     * Returns the subset that fits, in order.
     *
     * @param items Content items to fit (e.g., file contents)
     * @param maxBudgetChars Max characters allowed (defaults to full available budget)
     * @return Items that fit within the budget
     */
    fun <T> fitWithinBudget(
        items: List<T>,
        contentExtractor: (T) -> String,
        maxBudgetChars: Int = availableContextChars
    ): List<T> {
        var usedChars = 0
        val result = mutableListOf<T>()
        for (item in items) {
            val content = contentExtractor(item)
            val itemChars = content.length
            if (usedChars + itemChars > maxBudgetChars) break
            result.add(item)
            usedChars += itemChars
        }
        return result
    }

    /**
     * Truncate a single text to fit within a character limit.
     */
    fun truncateToFit(text: String, maxChars: Int = availableContextChars): String {
        return if (text.length > maxChars) {
            text.take(maxChars) + "\n...(truncated)"
        } else {
            text
        }
    }

    /**
     * Allocate token budgets for different context sections.
     * Returns a map of section → max characters.
     */
    fun allocateBudgets(): Map<String, Int> {
        val total = availableContextChars
        return mapOf(
            "code_context" to (total * 0.45).toInt(),     // 45% for retrieved files
            "explicit_files" to (total * 0.20).toInt(),    // 20% for explicitly mentioned files
            "history" to (total * 0.15).toInt(),           // 15% for conversation history
            "project_structure" to (total * 0.10).toInt(), // 10% for file tree
            "knowledge_graph" to (total * 0.10).toInt()    // 10% for hive mind
        )
    }
}
