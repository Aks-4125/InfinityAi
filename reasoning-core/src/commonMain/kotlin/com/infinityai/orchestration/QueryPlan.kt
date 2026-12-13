package com.infinityai.orchestration

import com.infinityai.retrieval.RetrievalConfig

/**
 * Output of [QueryPlanner.plan] — describes the classification, retrieval strategy,
 * and extracted metadata for a single user query.
 */
data class QueryPlan(
    /** Primary classified query type. */
    val primaryType: QueryPlanner.QueryType,
    /** Classification confidence (0.0–1.0). */
    val confidence: Double,
    /** Additional query types detected (confidence > 0.5). */
    val secondaryTypes: List<QueryPlanner.QueryType> = emptyList(),
    /** Entities extracted from the query text. */
    val extractedEntities: QueryEntities = QueryEntities(),
    /** Selected retrieval strategy for this query. */
    val retrievalStrategy: RetrievalStrategy = RetrievalStrategy.HYBRID_BALANCED,
    /** Budget profile key used by [ContextBudgetManager.allocateBudgets]. */
    val contextBudgetProfile: String = "balanced",
    /** Estimated complexity of the query. */
    val estimatedComplexity: QueryComplexity = QueryComplexity.MODERATE,
    /** Whether this query is a follow-up referencing previous conversation context. */
    val isFollowUp: Boolean = false
)

/**
 * Entities extracted from the user query during planning.
 */
data class QueryEntities(
    /** File paths or names mentioned in the query. */
    val mentionedFiles: List<String> = emptyList(),
    /** CamelCase or PascalCase identifiers (potential class/function names). */
    val mentionedSymbols: List<String> = emptyList(),
    /** Error/exception patterns detected in the query. */
    val errorPatterns: List<String> = emptyList(),
    /** General keywords extracted from the query. */
    val keywords: List<String> = emptyList()
)

/** Estimated query complexity for context sizing. */
enum class QueryComplexity {
    /** Simple lookup or single-file question. */
    SIMPLE,
    /** Multi-file or moderate-scope question. */
    MODERATE,
    /** Cross-cutting, architecture-level question. */
    COMPLEX
}

/**
 * Retrieval strategies that map to different [RetrievalConfig] weight presets.
 * Selected by [QueryPlanner] based on query classification.
 */
enum class RetrievalStrategy {
    /** No retrieval — pure LLM reasoning (off-topic / general knowledge). */
    NONE,
    /** BM25 keyword-only (error messages, exact identifier matches). */
    KEYWORD_ONLY,
    /** Embedding-only semantic search (conceptual questions). */
    EMBEDDING_ONLY,
    /** Standard balanced hybrid: 60% embedding, 20% keyword, 20% symbol. */
    HYBRID_BALANCED,
    /** Symbol-heavy hybrid: 30% embedding, 10% keyword, 60% symbol. */
    HYBRID_SYMBOL_HEAVY,
    /** Keyword-heavy hybrid: 20% embedding, 60% keyword, 20% symbol. */
    HYBRID_KEYWORD_HEAVY,
    /** Semantic-heavy hybrid: 80% embedding, 10% keyword, 10% symbol. */
    HYBRID_SEMANTIC_HEAVY,
    /** Cascading: tries hybrid → keyword → embedding until sufficient results. */
    CASCADING
}
