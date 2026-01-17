package com.infinityai.backend.indexing

object TextChunker {
    fun chunk(code: String, maxTokens: Int = 512): List<String> {
        // Simple line-based chunking for now.
        // Approx 4 chars per token.
        val maxChars = maxTokens * 4
        val lines = code.lines()
        val chunks = mutableListOf<String>()
        var currentChunk = StringBuilder()
        
        for (line in lines) {
            if (currentChunk.length + line.length > maxChars) {
                chunks.add(currentChunk.toString())
                currentChunk = StringBuilder()
            }
            currentChunk.append(line).append("\n")
        }
        if (currentChunk.isNotEmpty()) {
            chunks.add(currentChunk.toString())
        }
        return chunks
    }
}
