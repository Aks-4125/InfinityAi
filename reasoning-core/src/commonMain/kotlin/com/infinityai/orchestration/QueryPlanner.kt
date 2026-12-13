package com.infinityai.orchestration

import com.infinityai.prompt.ConversationTurn

/**
 * Classifies user queries to determine optimal retrieval strategy, context allocation,
 * and system prompt adaptation.
 *
 * Enhanced from simple keyword matching to multi-signal analysis with:
 * - 12 specialized query types
 * - Confidence scoring (0.0–1.0)
 * - Multi-label classification (secondary types)
 * - Entity extraction (files, symbols, error patterns)
 * - Conversation-aware follow-up detection
 * - Active file context boosting
 */
class QueryPlanner {

    enum class QueryType {
        // ── Original types (backward compatible) ──
        /** Query about a single specific file. */
        SINGLE_FILE,
        /** Query involving cross-file relationships. */
        CROSS_FILE,
        /** Request to refactor or restructure code. */
        REFACTOR,
        /** High-level architectural question. */
        ARCHITECTURE,
        /** General project-related question. */
        GENERAL,

        // ── New specialized types ──
        /** Deep analysis of a single function, class, or symbol. */
        SINGLE_SYMBOL_DEEP_DIVE,
        /** Error messages, stack traces, debugging. */
        BUG_INVESTIGATION,
        /** Generate or explain comments, README, docs. */
        DOCUMENTATION_GENERATION,
        /** "Show me examples of X" — exact code pattern search. */
        CODE_SNIPPET_SEARCH,
        /** "What depends on X?" — import/call-graph tracing. */
        DEPENDENCY_TRACING,
        /** Optimization and performance analysis. */
        PERFORMANCE_ANALYSIS,
        /** "Write tests for X". */
        TEST_GENERATION,
        /** "How do I use X library/API?" */
        API_USAGE,
        /** Version upgrade, library replacement planning. */
        MIGRATION_PLANNING,
        /** Git diff pasted for pull-request-style code review. */
        GIT_DIFF_REVIEW,
        /** General question NOT related to the project (e.g. "What is Kotlin?"). */
        OFF_TOPIC_GENERAL
    }

    // ── Pattern lists ──────────────────────────────────────────────────────

    companion object {
        val BUG_PATTERNS = listOf(
            "error", "exception", "crash", "bug", "fix", "broken",
            "not working", "fails", "throws", "stack trace", "debug",
            "nullpointer", "outofmemory", "classnotfound", "nosuchmethod",
            "timeout", "deadlock", "race condition", "segfault"
        )

        val REFACTOR_PATTERNS = listOf(
            "refactor", "restructure", "reorganize", "rename", "extract",
            "move to", "split into", "merge", "clean up", "simplify",
            "consolidate", "decouple", "reduce duplication"
        )

        val ARCHITECTURE_PATTERNS = listOf(
            "architecture", "design pattern", "module structure", "overall structure",
            "high-level", "system design", "dependency graph", "layer",
            "how is the project organized", "codebase overview"
        )

        val DOCUMENTATION_PATTERNS = listOf(
            "document", "documentation", "generate docs", "write docs",
            "readme", "javadoc", "kdoc", "comment", "explain this code",
            "add comments", "describe this"
        )

        val TEST_PATTERNS = listOf(
            "test", "unit test", "write test", "add test", "test case",
            "test coverage", "mock", "assert", "verify"
        )

        val PERFORMANCE_PATTERNS = listOf(
            "performance", "optimize", "slow", "fast", "speed up",
            "memory", "cpu", "bottleneck", "profil", "benchmark",
            "complexity", "big o", "efficient"
        )

        val DEPENDENCY_PATTERNS = listOf(
            "depends on", "dependency", "who calls", "references to",
            "imports", "used by", "callers of", "all places", "which files",
            "call graph", "import graph"
        )

        val SNIPPET_SEARCH_PATTERNS = listOf(
            "example", "examples of", "show me", "how to use",
            "sample code", "usage of", "pattern for"
        )

        val API_USAGE_PATTERNS = listOf(
            "how do i use", "api for", "library", "sdk",
            "tutorial", "getting started with"
        )

        val MIGRATION_PATTERNS = listOf(
            "migrate", "migration", "upgrade", "update version",
            "replace", "switch from", "move from", "deprecat"
        )

        val GIT_DIFF_PATTERNS = listOf(
            "git diff", "diff --git", "review this diff", "review this pr",
            "code review", "pull request review", "review my changes",
            "review these changes", "review this change"
        )

        val SINGLE_FILE_PATTERNS = listOf(
            "this file", "current file", "this function", "this class",
            "this method", "explain this", "line "
        )

        val CROSS_FILE_PATTERNS = listOf(
            "how does", "where is", "which files", "all places",
            "who calls", "references to", "used by"
        )

        /** Union of all code-related patterns — used for off-topic detection. */
        val ALL_CODE_PATTERNS = (
                BUG_PATTERNS + REFACTOR_PATTERNS + ARCHITECTURE_PATTERNS +
                        DOCUMENTATION_PATTERNS + TEST_PATTERNS + PERFORMANCE_PATTERNS +
                        DEPENDENCY_PATTERNS + SNIPPET_SEARCH_PATTERNS + API_USAGE_PATTERNS +
                        MIGRATION_PATTERNS + GIT_DIFF_PATTERNS + SINGLE_FILE_PATTERNS +
                        CROSS_FILE_PATTERNS +
                        listOf(
                            "function", "class", "method", "variable", "code",
                            "implement", "build", "compile", "run", "deploy",
                            "file", "module", "package", "import"
                        )
                ).distinct()
    }

    // ── Public API ──────────────────────────────────────────────────────────

    /**
     * Classify a query and produce a full [QueryPlan].
     *
     * @param query             The user's natural language query.
     * @param activeFilePath    Path of the currently open file (or null).
     * @param indexedFiles      List of all indexed file paths.
     * @param conversationHistory Recent conversation turns for follow-up detection.
     */
    fun plan(
        query: String,
        activeFilePath: String? = null,
        indexedFiles: List<String> = emptyList(),
        conversationHistory: List<ConversationTurn> = emptyList()
    ): QueryPlan {
        val lower = query.lowercase()
        val entities = extractEntities(query, indexedFiles)

        // Multi-pattern matching with confidence scoring
        val typeScores = mutableMapOf<QueryType, Double>()

        // Bug investigation (high priority — error strings are very distinctive)
        if (lower.containsAny(BUG_PATTERNS)) {
            typeScores[QueryType.BUG_INVESTIGATION] = 0.9
        }
        // Boost further if error patterns (Exception, stacktrace line) are present
        if (entities.errorPatterns.isNotEmpty()) {
            typeScores[QueryType.BUG_INVESTIGATION] =
                maxOf(typeScores.getOrDefault(QueryType.BUG_INVESTIGATION, 0.0), 0.95)
        }

        // Single symbol deep dive
        if (entities.mentionedSymbols.size == 1 &&
            lower.containsAny("explain", "what does", "how does", "detail", "deep dive", "analyze")
        ) {
            typeScores[QueryType.SINGLE_SYMBOL_DEEP_DIVE] = 0.85
        }

        // Architecture questions
        if (lower.containsAny(ARCHITECTURE_PATTERNS)) {
            typeScores[QueryType.ARCHITECTURE] = 0.85
        }

        // Refactoring requests
        if (lower.containsAny(REFACTOR_PATTERNS)) {
            typeScores[QueryType.REFACTOR] = 0.85
        }

        // Documentation generation
        if (lower.containsAny(DOCUMENTATION_PATTERNS)) {
            typeScores[QueryType.DOCUMENTATION_GENERATION] = 0.85
        }

        // Test generation
        if (lower.containsAny(TEST_PATTERNS)) {
            typeScores[QueryType.TEST_GENERATION] = 0.85
        }

        // Performance analysis
        if (lower.containsAny(PERFORMANCE_PATTERNS)) {
            typeScores[QueryType.PERFORMANCE_ANALYSIS] = 0.8
        }

        // Dependency tracing
        if (lower.containsAny(DEPENDENCY_PATTERNS)) {
            typeScores[QueryType.DEPENDENCY_TRACING] = 0.85
        }

        // Code snippet search
        if (lower.containsAny(SNIPPET_SEARCH_PATTERNS)) {
            typeScores[QueryType.CODE_SNIPPET_SEARCH] = 0.8
        }

        // API usage
        if (lower.containsAny(API_USAGE_PATTERNS)) {
            typeScores[QueryType.API_USAGE] = 0.8
        }

        // Migration planning
        if (lower.containsAny(MIGRATION_PATTERNS)) {
            typeScores[QueryType.MIGRATION_PLANNING] = 0.8
        }

        // Git diff review — keyword + structural detection
        val hasGitDiffKeyword = lower.containsAny(GIT_DIFF_PATTERNS)
        val hasStructuralDiff = DIFF_HEADER_REGEX.containsMatchIn(query)
        if (hasGitDiffKeyword && hasStructuralDiff) {
            typeScores[QueryType.GIT_DIFF_REVIEW] = 0.95
        } else if (hasGitDiffKeyword) {
            typeScores[QueryType.GIT_DIFF_REVIEW] = 0.90
        } else if (hasStructuralDiff) {
            typeScores[QueryType.GIT_DIFF_REVIEW] = 0.85
        }

        // Cross-file patterns
        if (lower.containsAny(CROSS_FILE_PATTERNS)) {
            typeScores[QueryType.CROSS_FILE] =
                maxOf(typeScores.getOrDefault(QueryType.CROSS_FILE, 0.0), 0.7)
        }

        // ── Active file context boost ──
        if (activeFilePath != null) {
            if (lower.containsAny("this file", "current file")) {
                typeScores[QueryType.SINGLE_FILE] = 0.95
            }
            if (lower.containsAny("this function", "this class", "this method")) {
                typeScores[QueryType.SINGLE_SYMBOL_DEEP_DIVE] =
                    maxOf(typeScores.getOrDefault(QueryType.SINGLE_SYMBOL_DEEP_DIVE, 0.0), 0.9)
            }
            // If exactly one symbol mentioned and it matches the active file name, boost
            if (entities.mentionedSymbols.size == 1) {
                val activeFileName = activeFilePath.replace("\\", "/").split("/").last()
                    .substringBeforeLast(".")
                if (entities.mentionedSymbols.first().equals(activeFileName, ignoreCase = true)) {
                    typeScores[QueryType.SINGLE_SYMBOL_DEEP_DIVE] =
                        maxOf(typeScores.getOrDefault(QueryType.SINGLE_SYMBOL_DEEP_DIVE, 0.0) + 0.1, 0.9)
                }
            }
        }

        // ── Off-topic detection ──
        if (entities.mentionedFiles.isEmpty() && entities.mentionedSymbols.isEmpty() &&
            !lower.containsAny(ALL_CODE_PATTERNS)
        ) {
            typeScores[QueryType.OFF_TOPIC_GENERAL] = 0.6
        }

        // ── Follow-up detection ──
        val isFollowUp = conversationHistory.isNotEmpty() &&
                lower.containsAny("it", "that", "this", "the same", "now", "also") &&
                query.length < 80

        // ── Select winner ──
        val (primaryType, confidence) = typeScores.maxByOrNull { it.value }
            ?.let { it.key to it.value }
            ?: (QueryType.GENERAL to 0.5)

        val secondaryTypes = typeScores
            .filter { it.key != primaryType && it.value > 0.5 }
            .keys.toList()

        val strategy = RetrievalStrategySelector.selectStrategy(primaryType, entities, confidence)
        val budgetProfile = selectBudgetProfile(primaryType)
        val complexity = estimateComplexity(query, entities)

        return QueryPlan(
            primaryType = primaryType,
            confidence = confidence,
            secondaryTypes = secondaryTypes,
            extractedEntities = entities,
            retrievalStrategy = strategy,
            contextBudgetProfile = budgetProfile,
            estimatedComplexity = complexity,
            isFollowUp = isFollowUp
        )
    }

    /**
     * Backward-compatible: simple classification returning just a [QueryType].
     */
    fun classify(query: String): QueryType = plan(query).primaryType

    /**
     * Backward-compatible: suggest retrieval limit based on query type.
     */
    fun suggestRetrievalLimit(type: QueryType): Int =
        RetrievalStrategySelector.getConfigForStrategy(
            RetrievalStrategySelector.selectStrategy(type, QueryEntities(), 0.8)
        ).topK

    // ── Internal helpers ────────────────────────────────────────────────────

    /**
     * Extract entities (files, symbols, error patterns, keywords) from a query.
     */
    private fun extractEntities(query: String, indexedFiles: List<String>): QueryEntities {
        // Mentioned files
        val mentionedFiles = indexedFiles.filter { file ->
            val fileName = file.replace("\\", "/").split("/").last()
            val nameWithoutExt = fileName.substringBeforeLast(".")
            query.contains(fileName, ignoreCase = true) ||
                    (nameWithoutExt.length >= 3 && query.contains(nameWithoutExt, ignoreCase = true))
        }

        // CamelCase / PascalCase identifiers (potential class/function names)
        val mentionedSymbols = extractCamelCaseIdentifiers(query)

        // Error/exception patterns
        val errorPatterns = ERROR_REGEX.findAll(query).map { it.value }.toList()

        // General keywords (> 3 chars)
        val keywords = query.lowercase()
            .split(WORD_SPLIT_REGEX)
            .filter { it.length > 3 }

        return QueryEntities(mentionedFiles, mentionedSymbols, errorPatterns, keywords)
    }

    /**
     * Extract CamelCase or PascalCase identifiers from a query.
     * Filters out common English words.
     */
    private fun extractCamelCaseIdentifiers(query: String): List<String> {
        return CAMEL_CASE_REGEX.findAll(query)
            .map { it.value }
            .filter { it !in COMMON_WORDS && it.length > 2 }
            .toList()
    }

    /**
     * Select a context budget profile name based on query type.
     */
    private fun selectBudgetProfile(type: QueryType): String = when (type) {
        QueryType.SINGLE_SYMBOL_DEEP_DIVE -> "symbol_deep_dive"
        QueryType.BUG_INVESTIGATION -> "bug_investigation"
        QueryType.DOCUMENTATION_GENERATION -> "documentation"
        QueryType.TEST_GENERATION -> "symbol_deep_dive" // similar: need impl + test patterns
        QueryType.GIT_DIFF_REVIEW -> "git_diff_review"
        QueryType.OFF_TOPIC_GENERAL -> "balanced" // minimal budget (NONE strategy anyway)
        else -> "balanced"
    }

    /**
     * Estimate query complexity based on scope indicators.
     */
    private fun estimateComplexity(query: String, entities: QueryEntities): QueryComplexity {
        val lower = query.lowercase()
        return when {
            // Multiple files or broad scope
            entities.mentionedFiles.size > 2 ||
                    lower.containsAny("all", "every", "across", "entire", "whole project") ->
                QueryComplexity.COMPLEX

            // Single file or simple question
            entities.mentionedFiles.size <= 1 && query.length < 60 ->
                QueryComplexity.SIMPLE

            else -> QueryComplexity.MODERATE
        }
    }

    // ── Utility extensions ──────────────────────────────────────────────────

    private fun String.containsAny(terms: List<String>): Boolean =
        terms.any { this.contains(it) }

    private fun String.containsAny(vararg terms: String): Boolean =
        terms.any { this.contains(it) }

    private val ERROR_REGEX = Regex("""(Exception|Error|Failed|at\s+[\w.]+:\d+)""")
    private val WORD_SPLIT_REGEX = Regex("""[^a-zA-Z0-9]+""")
    private val DIFF_HEADER_REGEX = Regex("""(diff --git\s|---\s+a/|\+\+\+\s+b/|@@\s+-\d+)""")
    private val CAMEL_CASE_REGEX = Regex("""\b[A-Z][a-z]+(?:[A-Z][a-z]+)+\b""")

    private val COMMON_WORDS = setOf(
        "The", "This", "That", "What", "Where", "Which", "How",
        "Can", "Could", "Would", "Should", "Does", "Are", "Was"
    )
}
