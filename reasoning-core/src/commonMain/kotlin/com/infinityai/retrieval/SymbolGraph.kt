package com.infinityai.retrieval

/**
 * Lightweight symbol graph tracking definitions and references across files.
 * Used for symbol-based boosting in hybrid retrieval — if a query mentions
 * a symbol name, files defining/referencing that symbol get a score boost.
 */
class SymbolGraph {

    /** A symbol definition (class, function, etc.) */
    data class SymbolDef(
        val name: String,
        val kind: SymbolKind,
        val filePath: String,
        val lineNumber: Int = 0
    )

    enum class SymbolKind {
        CLASS, INTERFACE, FUNCTION, PROPERTY, ENUM, OBJECT
    }

    /** An edge connecting two symbols (e.g., "uses", "extends") */
    data class SymbolEdge(
        val from: String,  // symbol name
        val to: String,    // symbol name
        val relation: String // "uses", "extends", "implements", "imports"
    )

    // symbol name → list of definitions
    private val definitions = mutableMapOf<String, MutableList<SymbolDef>>()
    // file path → set of symbol names referenced in that file
    private val fileReferences = mutableMapOf<String, MutableSet<String>>()
    // edges
    private val edges = mutableListOf<SymbolEdge>()

    /**
     * Register a symbol definition.
     */
    fun addDefinition(def: SymbolDef) {
        definitions.getOrPut(def.name) { mutableListOf() }.add(def)
        fileReferences.getOrPut(def.filePath) { mutableSetOf() }.add(def.name)
    }

    /**
     * Register that a file references a symbol.
     */
    fun addReference(filePath: String, symbolName: String) {
        fileReferences.getOrPut(filePath) { mutableSetOf() }.add(symbolName)
    }

    /**
     * Add a relationship edge between two symbols.
     */
    fun addEdge(edge: SymbolEdge) {
        edges.add(edge)
    }

    /**
     * Remove all symbols and references for a given file.
     */
    fun removeFile(filePath: String) {
        fileReferences.remove(filePath)
        // Remove definitions from that file
        definitions.values.forEach { defs ->
            defs.removeAll { it.filePath == filePath }
        }
        // Clean up empty entries
        definitions.entries.removeAll { it.value.isEmpty() }
    }

    /**
     * Find files that define or reference the given symbol names.
     * Returns file path → match count (how many queried symbols appear in that file).
     */
    fun findFilesForSymbols(symbolNames: Set<String>): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for ((filePath, symbols) in fileReferences) {
            val matchCount = symbols.count { it in symbolNames }
            if (matchCount > 0) {
                result[filePath] = matchCount
            }
        }
        return result
    }

    /**
     * Get all known symbol names (for matching against query terms).
     */
    fun getAllSymbolNames(): Set<String> = definitions.keys.toSet()

    /**
     * Get definitions for a symbol name.
     */
    fun getDefinitions(symbolName: String): List<SymbolDef> =
        definitions[symbolName] ?: emptyList()

    /**
     * Get all symbols referenced in a file.
     */
    fun getSymbolsInFile(filePath: String): Set<String> =
        fileReferences[filePath] ?: emptySet()

    fun totalDefinitions(): Int = definitions.values.sumOf { it.size }
    fun totalFiles(): Int = fileReferences.size
}
