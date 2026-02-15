package com.infinityai.orchestration

/**
 * Classifies user queries to determine optimal retrieval strategy and context allocation.
 */
class QueryPlanner {

    enum class QueryType {
        /** Query about a single specific file. */
        SINGLE_FILE,
        /** Query involving cross-file relationships. */
        CROSS_FILE,
        /** Request to refactor or restructure code. */
        REFACTOR,
        /** High-level architectural question. */
        ARCHITECTURE,
        /** General question (not code-specific). */
        GENERAL
    }

    /**
     * Classify a query based on simple heuristic patterns.
     */
    fun classify(query: String): QueryType {
        val lower = query.lowercase()
        return when {
            // Architecture patterns
            lower.containsAny("architecture", "design pattern", "module structure", "overall structure",
                "high-level", "system design", "dependency graph") -> QueryType.ARCHITECTURE

            // Refactoring patterns
            lower.containsAny("refactor", "restructure", "reorganize", "rename", "extract",
                "move to", "split into", "merge", "clean up") -> QueryType.REFACTOR

            // Cross-file patterns
            lower.containsAny("how does", "where is", "which files", "all places",
                "who calls", "references to", "imports", "depends on", "used by") -> QueryType.CROSS_FILE

            // Single-file patterns (explicit file mention or specific function)
            lower.containsAny("this file", "this function", "this class", "line ",
                "current file", "explain this") -> QueryType.SINGLE_FILE

            else -> QueryType.GENERAL
        }
    }

    /**
     * Determine how many retrieval results to request based on query type.
     */
    fun suggestRetrievalLimit(type: QueryType): Int = when (type) {
        QueryType.SINGLE_FILE -> 5
        QueryType.CROSS_FILE -> 15
        QueryType.REFACTOR -> 15
        QueryType.ARCHITECTURE -> 20
        QueryType.GENERAL -> 10
    }

    private fun String.containsAny(vararg terms: String): Boolean =
        terms.any { this.contains(it) }
}
