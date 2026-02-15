package com.infinityai.backend.indexing

/**
 * AST-aware text chunker.
 * Detects function/class boundaries via regex heuristics to keep logical units together.
 * Falls back to line-based chunking for non-code or very large blocks.
 */
object TextChunker {

    /** Regex patterns that indicate a new logical code block (function, class, etc.) */
    private val blockStartPatterns = listOf(
        // Kotlin/Java
        Regex("""^\s*(fun |class |interface |object |enum |data class |sealed |abstract |override fun |private fun |internal fun |public fun |protected fun |companion object)"""),
        // JavaScript/TypeScript
        Regex("""^\s*(function |const \w+ = (?:async )?\(|export (?:default )?(?:class|function)|class \w+)"""),
        // Python
        Regex("""^\s*(def |class |async def )"""),
        // Go
        Regex("""^\s*func """),
        // General (top-level declarations after blank lines)
        Regex("""^\s*@\w+""") // Annotations often precede declarations
    )

    /**
     * Chunk code into segments, respecting logical boundaries where possible.
     * Backward compatible with the original API.
     */
    fun chunk(
        code: String,
        maxTokens: Int = 512,
    ): List<String> {
        val maxChars = maxTokens * 4
        val lines = code.lines()

        // For very small files, return as-is
        if (code.length <= maxChars) {
            return listOf(code)
        }

        // Phase 1: Split into logical blocks
        val blocks = splitIntoBlocks(lines)

        // Phase 2: Merge small adjacent blocks / split large ones to fit maxChars
        return mergeAndFitBlocks(blocks, maxChars)
    }

    /**
     * Split lines into logical blocks based on code structure detection.
     * Each block is a list of lines that belong together (e.g., a function body).
     */
    private fun splitIntoBlocks(lines: List<String>): List<List<String>> {
        val blocks = mutableListOf<List<String>>()
        var currentBlock = mutableListOf<String>()

        for (line in lines) {
            val isBlockStart = blockStartPatterns.any { it.containsMatchIn(line) }

            if (isBlockStart && currentBlock.isNotEmpty()) {
                // Check if previous line is an annotation â€” if so, keep them together
                val lastLine = currentBlock.lastOrNull()?.trim() ?: ""
                if (lastLine.startsWith("@") && !lastLine.contains("(")) {
                    // Annotation line â€” keep with the new block
                    val annotation = currentBlock.removeLast()
                    if (currentBlock.isNotEmpty()) {
                        blocks.add(currentBlock.toList())
                    }
                    currentBlock = mutableListOf(annotation, line)
                } else {
                    blocks.add(currentBlock.toList())
                    currentBlock = mutableListOf(line)
                }
            } else {
                currentBlock.add(line)
            }
        }

        if (currentBlock.isNotEmpty()) {
            blocks.add(currentBlock)
        }

        return blocks
    }

    /**
     * Merge small blocks together and split oversized blocks to stay within maxChars.
     */
    private fun mergeAndFitBlocks(blocks: List<List<String>>, maxChars: Int): List<String> {
        val overlapLines = 3
        val result = mutableListOf<String>()
        var currentChunk = mutableListOf<String>()
        var currentSize = 0

        for (block in blocks) {
            val blockText = block.joinToString("\n")
            val blockSize = blockText.length + 1

            if (blockSize > maxChars) {
                // Block is too large â€” flush current, then split the big block with line-based fallback
                if (currentChunk.isNotEmpty()) {
                    result.add(currentChunk.joinToString("\n"))
                    currentChunk.clear()
                    currentSize = 0
                }
                result.addAll(lineFallbackChunk(block, maxChars, overlapLines))
            } else if (currentSize + blockSize > maxChars) {
                // Adding this block would exceed budget â€” flush current chunk
                result.add(currentChunk.joinToString("\n"))
                // Start new chunk with overlap from previous
                val overlap = currentChunk.takeLast(overlapLines)
                currentChunk = (overlap + block).toMutableList()
                currentSize = currentChunk.sumOf { it.length + 1 }
            } else {
                // Fits in current chunk
                currentChunk.addAll(block)
                currentSize += blockSize
            }
        }

        if (currentChunk.isNotEmpty()) {
            result.add(currentChunk.joinToString("\n"))
        }

        return result
    }

    /**
     * Fallback: line-based chunking for oversized blocks (preserves original behavior).
     */
    private fun lineFallbackChunk(lines: List<String>, maxChars: Int, overlapLines: Int): List<String> {
        val chunks = mutableListOf<String>()
        val currentChunk = mutableListOf<String>()
        var currentSize = 0

        for (line in lines) {
            currentChunk.add(line)
            currentSize += line.length + 1

            if (currentSize >= maxChars) {
                chunks.add(currentChunk.joinToString("\n"))
                val overlap = currentChunk.takeLast(overlapLines)
                currentChunk.clear()
                currentChunk.addAll(overlap)
                currentSize = overlap.sumOf { it.length + 1 }
            }
        }

        if (currentChunk.isNotEmpty() && (chunks.isEmpty() || currentChunk.size > overlapLines)) {
            chunks.add(currentChunk.joinToString("\n"))
        }

        return chunks
    }
}
