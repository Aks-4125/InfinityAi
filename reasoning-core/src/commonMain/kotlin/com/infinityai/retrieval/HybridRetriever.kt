package com.infinityai.retrieval

import com.infinityai.prompt.RankedFile

/**
 * Hybrid retriever combining three signals:
 * 1. Embedding similarity (from VectorDatabase)
 * 2. BM25 keyword scoring (from KeywordIndex)
 * 3. Symbol match boosting (from SymbolGraph)
 *
 * FinalScore = (embeddingWeight × embeddingScore) + (keywordWeight × keywordScore) + (symbolWeight × symbolBoost)
 *
 * This class is in :reasoning-core; it depends on interfaces, not implementations.
 * The actual VectorDatabase and EmbeddingProvider are injected via lambdas.
 */
class HybridRetriever(
    private val config: RetrievalConfig = RetrievalConfig(),
    private val keywordIndex: KeywordIndex = KeywordIndex(),
    private val symbolGraph: SymbolGraph = SymbolGraph()
) {
    /**
     * Result from a single retrieval signal, before fusion.
     */
    data class ScoredDocument(
        val filePath: String,
        val content: String,
        val score: Double,
        val source: String
    )

    /**
     * Perform hybrid retrieval by fusing three signals.
     *
     * @param query The user's natural language query
     * @param embeddingResults Pre-computed embedding results from VectorDatabase (passed in to avoid circular dep)
     * @param config Dynamic retrieval configuration. Defaults to the constructor-provided config.
     * @return Ranked list of files with fused scores
     */
    fun retrieve(
        query: String,
        embeddingResults: List<ScoredDocument>,
        config: RetrievalConfig = this.config
    ): List<RankedFile> {
        // Short-circuit: no retrieval needed (NONE strategy)
        if (config.topK == 0) return emptyList()

        // 1. Normalize embedding scores to [0, 1]
        val embeddingScores = normalizeScores(embeddingResults.associate { it.filePath to it.score })

        // 2. BM25 keyword search
        val keywordHits = keywordIndex.search(query, limit = config.topK * 2)
        val keywordScores = normalizeScores(keywordHits.toMap())

        // 3. Symbol match boost
        val queryTerms = query.split(Regex("[^a-zA-Z0-9]+")).filter { it.length > 1 }.toSet()
        val allSymbols = symbolGraph.getAllSymbolNames()
        val matchedSymbols = queryTerms.filter { term ->
            allSymbols.any { it.equals(term, ignoreCase = true) }
        }.toSet()
        val symbolFileScores = if (matchedSymbols.isNotEmpty()) {
            val rawScores = symbolGraph.findFilesForSymbols(matchedSymbols)
                .mapValues { it.value.toDouble() }
            normalizeScores(rawScores)
        } else {
            emptyMap()
        }

        // 4. Gather all candidate file paths
        val allFilePaths = (embeddingScores.keys + keywordScores.keys + symbolFileScores.keys).toSet()

        // 5. Content map for output
        val contentMap = embeddingResults.associate { it.filePath to it.content }

        // 6. Fuse scores
        val fusedResults = allFilePaths.map { filePath ->
            val embScore = embeddingScores[filePath] ?: 0.0
            val kwScore = keywordScores[filePath] ?: 0.0
            val symScore = symbolFileScores[filePath] ?: 0.0

            val finalScore = (config.embeddingWeight * embScore) +
                    (config.keywordWeight * kwScore) +
                    (config.symbolWeight * symScore)

            // Determine primary source
            val source = when {
                embScore >= kwScore && embScore >= symScore -> "embedding"
                kwScore >= symScore -> "keyword"
                else -> "symbol"
            }

            RankedFile(
                path = filePath,
                content = contentMap[filePath] ?: "",
                score = finalScore,
                source = source
            )
        }
            .filter { it.score >= config.minScore }
            .sortedByDescending { it.score }
            .take(config.topK)

        return fusedResults
    }

    /**
     * Normalize a map of scores to [0, 1] using min-max normalization.
     */
    private fun normalizeScores(scores: Map<String, Double>): Map<String, Double> {
        if (scores.isEmpty()) return emptyMap()
        val min = scores.values.min()
        val max = scores.values.max()
        val range = max - min
        return if (range == 0.0) {
            scores.mapValues { 1.0 } // All scores equal → normalize to 1.0
        } else {
            scores.mapValues { (_, v) -> (v - min) / range }
        }
    }
}
