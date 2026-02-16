package com.infinityai.orchestration

import com.infinityai.retrieval.RetrievalConfig

/**
 * Maps [RetrievalStrategy] to concrete [RetrievalConfig] weight presets.
 *
 * Each strategy defines how much to weight embedding similarity, BM25 keyword matching,
 * and symbol-graph boosting — plus the number of results to retrieve.
 */
object RetrievalStrategySelector {

    /**
     * Returns a [RetrievalConfig] with weights tuned for the given strategy.
     *
     * Note: [RetrievalStrategy.NONE] uses a sentinel config (topK = 0) that
     * satisfies [RetrievalConfig]'s sum-to-1.0 validation but produces no results.
     * [QueryOrchestrator] should short-circuit before calling the retriever.
     */
    fun getConfigForStrategy(strategy: RetrievalStrategy): RetrievalConfig {
        return when (strategy) {
            // Sentinel — satisfies weight validation but topK=0 means no results.
            RetrievalStrategy.NONE -> RetrievalConfig(
                embeddingWeight = 0.34,
                keywordWeight = 0.33,
                symbolWeight = 0.33,
                topK = 0
            )

            RetrievalStrategy.KEYWORD_ONLY -> RetrievalConfig(
                embeddingWeight = 0.0,
                keywordWeight = 1.0,
                symbolWeight = 0.0,
                topK = 15
            )

            RetrievalStrategy.EMBEDDING_ONLY -> RetrievalConfig(
                embeddingWeight = 1.0,
                keywordWeight = 0.0,
                symbolWeight = 0.0,
                topK = 10
            )

            RetrievalStrategy.HYBRID_BALANCED -> RetrievalConfig(
                embeddingWeight = 0.6,
                keywordWeight = 0.2,
                symbolWeight = 0.2,
                topK = 10
            )

            RetrievalStrategy.HYBRID_SYMBOL_HEAVY -> RetrievalConfig(
                embeddingWeight = 0.3,
                keywordWeight = 0.1,
                symbolWeight = 0.6,
                topK = 8
            )

            RetrievalStrategy.HYBRID_KEYWORD_HEAVY -> RetrievalConfig(
                embeddingWeight = 0.2,
                keywordWeight = 0.6,
                symbolWeight = 0.2,
                topK = 20
            )

            RetrievalStrategy.HYBRID_SEMANTIC_HEAVY -> RetrievalConfig(
                embeddingWeight = 0.8,
                keywordWeight = 0.1,
                symbolWeight = 0.1,
                topK = 5,
                minScore = 0.3
            )

            // Initial attempt uses balanced; QueryOrchestrator handles cascading fallback.
            RetrievalStrategy.CASCADING -> RetrievalConfig(
                embeddingWeight = 0.6,
                keywordWeight = 0.2,
                symbolWeight = 0.2,
                topK = 10
            )
        }
    }

    /**
     * Select the best retrieval strategy for a given query classification.
     */
    fun selectStrategy(
        queryType: QueryPlanner.QueryType,
        entities: QueryEntities,
        confidence: Double
    ): RetrievalStrategy {
        return when (queryType) {
            QueryPlanner.QueryType.BUG_INVESTIGATION -> RetrievalStrategy.HYBRID_KEYWORD_HEAVY
            QueryPlanner.QueryType.SINGLE_SYMBOL_DEEP_DIVE -> RetrievalStrategy.HYBRID_SYMBOL_HEAVY
            QueryPlanner.QueryType.DOCUMENTATION_GENERATION -> RetrievalStrategy.HYBRID_SEMANTIC_HEAVY
            QueryPlanner.QueryType.CODE_SNIPPET_SEARCH -> RetrievalStrategy.HYBRID_KEYWORD_HEAVY
            QueryPlanner.QueryType.ARCHITECTURE -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.REFACTOR -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.DEPENDENCY_TRACING -> RetrievalStrategy.HYBRID_SYMBOL_HEAVY
            QueryPlanner.QueryType.PERFORMANCE_ANALYSIS -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.TEST_GENERATION -> RetrievalStrategy.HYBRID_SYMBOL_HEAVY
            QueryPlanner.QueryType.API_USAGE -> RetrievalStrategy.HYBRID_SEMANTIC_HEAVY
            QueryPlanner.QueryType.MIGRATION_PLANNING -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.GIT_DIFF_REVIEW -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.OFF_TOPIC_GENERAL -> RetrievalStrategy.NONE
            QueryPlanner.QueryType.SINGLE_FILE -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.CROSS_FILE -> RetrievalStrategy.HYBRID_BALANCED
            QueryPlanner.QueryType.GENERAL -> {
                // Low-confidence general queries cascade through multiple strategies
                if (confidence < 0.6) RetrievalStrategy.CASCADING
                else RetrievalStrategy.HYBRID_BALANCED
            }
        }
    }
}
