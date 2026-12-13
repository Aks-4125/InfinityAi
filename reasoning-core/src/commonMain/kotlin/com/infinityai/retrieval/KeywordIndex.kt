package com.infinityai.retrieval

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * BM25-based keyword index for full-text search over indexed documents.
 * Complements vector similarity with lexical matching (exact identifiers, error messages, etc.).
 */
class KeywordIndex {

    // docId → term → frequency
    private val termFrequencies = mutableMapOf<String, MutableMap<String, Int>>()
    // term → set of docIds containing that term
    private val invertedIndex = mutableMapOf<String, MutableSet<String>>()
    // docId → total word count
    private val docLengths = mutableMapOf<String, Int>()

    // BM25 tuning parameters
    private val k1 = 1.5
    private val b = 0.75

    private val totalDocs: Int get() = termFrequencies.size
    private val avgDocLength: Double
        get() = if (docLengths.isEmpty()) 0.0 else docLengths.values.average()

    /**
     * Index a document. Replaces any previous index for the same docId.
     */
    fun index(docId: String, content: String) {
        // Remove previous entry if exists
        remove(docId)

        val terms = tokenize(content)
        val tf = mutableMapOf<String, Int>()
        for (term in terms) {
            tf[term] = (tf[term] ?: 0) + 1
            invertedIndex.getOrPut(term) { mutableSetOf() }.add(docId)
        }
        termFrequencies[docId] = tf
        docLengths[docId] = terms.size
    }

    /**
     * Remove a document from the index.
     */
    fun remove(docId: String) {
        val oldTf = termFrequencies.remove(docId) ?: return
        docLengths.remove(docId)
        for (term in oldTf.keys) {
            invertedIndex[term]?.remove(docId)
            if (invertedIndex[term]?.isEmpty() == true) {
                invertedIndex.remove(term)
            }
        }
    }

    /**
     * Search using BM25 scoring. Returns docId → score pairs, sorted descending.
     */
    fun search(query: String, limit: Int = 10): List<Pair<String, Double>> {
        val queryTerms = tokenize(query)
        if (queryTerms.isEmpty() || totalDocs == 0) return emptyList()

        val scores = mutableMapOf<String, Double>()

        for (term in queryTerms) {
            val docsContainingTerm = invertedIndex[term] ?: continue
            val df = docsContainingTerm.size
            // IDF component: log((N - df + 0.5) / (df + 0.5) + 1)
            val idf = ln((totalDocs - df + 0.5) / (df + 0.5) + 1.0)

            for (docId in docsContainingTerm) {
                val tf = termFrequencies[docId]?.get(term) ?: 0
                val docLen = docLengths[docId] ?: 0
                val numerator = tf * (k1 + 1)
                val denominator = tf + k1 * (1 - b + b * (docLen / avgDocLength))
                val bm25Score = idf * (numerator / denominator)
                scores[docId] = (scores[docId] ?: 0.0) + bm25Score
            }
        }

        return scores.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
    }

    /**
     * Get the number of indexed documents.
     */
    fun size(): Int = totalDocs

    /**
     * Tokenize text into lowercase terms, splitting on non-alphanumeric characters
     * and camelCase/PascalCase boundaries (important for code identifiers).
     */
    private fun tokenize(text: String): List<String> {
        // Split camelCase and PascalCase, then split on non-alphanumeric
        val camelSplit = text.replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1 $2")
        return camelSplit
            .split(Regex("[^a-zA-Z0-9]+"))
            .map { it.lowercase() }
            .filter { it.length > 1 } // Skip single-char tokens
    }
}
