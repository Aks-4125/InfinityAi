package com.infinityai.observability

/**
 * Collects and aggregates query metrics.
 * Integrates with the ViewModel's existing log() function via a logger lambda.
 */
class MetricsCollector(
    private val logger: (String) -> Unit = {},
    private val maxHistory: Int = 100
) {
    private val history = mutableListOf<QueryMetrics>()

    /**
     * Record a completed query's metrics.
     */
    fun record(metrics: QueryMetrics) {
        history.add(metrics)
        if (history.size > maxHistory) {
            history.removeAt(0)
        }
        logMetrics(metrics)
    }

    /**
     * Get recent query metrics.
     */
    fun getHistory(limit: Int = 10): List<QueryMetrics> =
        history.takeLast(limit)

    /**
     * Get aggregate stats.
     */
    fun getAggregateStats(): AggregateStats {
        if (history.isEmpty()) return AggregateStats()
        val successful = history.filter { it.success }
        return AggregateStats(
            totalQueries = history.size,
            successfulQueries = successful.size,
            avgTotalLatencyMs = successful.map { it.totalLatencyMs }.average().toLong(),
            avgPromptTokens = successful.map { it.estimatedPromptTokens }.average().toInt(),
            avgRetrievedFiles = successful.map { it.retrievedFileCount }.average().toInt()
        )
    }

    private fun logMetrics(m: QueryMetrics) {
        logger("[METRICS] ${m.queryPreview.take(50)} | " +
                "backend=${m.backendName} | " +
                "total=${m.totalLatencyMs}ms | " +
                "embedding=${m.embeddingLatencyMs}ms | " +
                "retrieval=${m.retrievalLatencyMs}ms | " +
                "generation=${m.generationLatencyMs}ms | " +
                "tokens≈${m.estimatedPromptTokens} | " +
                "files=${m.retrievedFileCount} | " +
                "success=${m.success}" +
                (m.queryType?.let { " | type=$it" } ?: "") +
                (m.retrievalStrategy?.let { " | strategy=$it" } ?: "") +
                (if (m.fallbacksUsed > 0) " | fallbacks=${m.fallbacksUsed}" else ""))
    }

    data class AggregateStats(
        val totalQueries: Int = 0,
        val successfulQueries: Int = 0,
        val avgTotalLatencyMs: Long = 0,
        val avgPromptTokens: Int = 0,
        val avgRetrievedFiles: Int = 0
    )
}
