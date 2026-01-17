package com.infinityai.backend.indexing

object TextChunker {

    fun chunk(code: String, maxTokens: Int = 512): List<String> {
        // Approx 4 chars per token.
        val maxChars = maxTokens * 4
        val overlapLines = 5 
        
        val lines = code.lines()
        val chunks = mutableListOf<String>()
        val currentChunk = mutableListOf<String>()
        var currentSize = 0
        
        for (line in lines) {
             currentChunk.add(line)
             currentSize += line.length + 1 // +1 for newline
             
             if (currentSize >= maxChars) {
                 chunks.add(currentChunk.joinToString("\n"))
                 
                 // Keep overlap for next chunk
                 val overlap = currentChunk.takeLast(overlapLines)
                 currentChunk.clear()
                 currentChunk.addAll(overlap)
                 currentSize = overlap.sumOf { it.length + 1 }
             }
        }
        
        // Add remaining text if it's new content (more than just the overlap)
        // OR if it's the very first chunk (small file)
        if (currentChunk.isNotEmpty()) {
             if (chunks.isEmpty() || currentChunk.size > overlapLines) {
                 chunks.add(currentChunk.joinToString("\n"))
             }
        }
        
        return chunks
    }

}
