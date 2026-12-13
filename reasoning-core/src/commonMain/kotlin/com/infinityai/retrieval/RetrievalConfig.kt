package com.infinityai.retrieval

/**
 * Configurable weights for hybrid retrieval scoring.
 * FinalScore = (embeddingWeight × embeddingScore) + (keywordWeight × keywordScore) + (symbolWeight × symbolBoost)
 */
data class RetrievalConfig(
    /** Weight for vector/embedding similarity score. */
    val embeddingWeight: Double = 0.6,
    /** Weight for BM25 keyword score. */
    val keywordWeight: Double = 0.2,
    /** Weight for symbol match boosting. */
    val symbolWeight: Double = 0.2,
    /** Maximum number of results to return. */
    val topK: Int = 10,
    /** Minimum score threshold — results below this are filtered out. */
    val minScore: Double = 0.1
) {
    init {
        val total = embeddingWeight + keywordWeight + symbolWeight
        require(topK == 0 || total in 0.99..1.01) {
            "Weights must sum to 1.0 (got $total). Use topK=0 for no-retrieval strategies."
        }
        require(embeddingWeight >= 0.0 && keywordWeight >= 0.0 && symbolWeight >= 0.0) {
            "Weights must be non-negative."
        }
    }
}
