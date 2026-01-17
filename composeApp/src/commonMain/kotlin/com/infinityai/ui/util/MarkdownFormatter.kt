package com.infinityai.ui.util

sealed class MdBlock {
    data class Header(val level: Int, val text: String) : MdBlock()
    data class Paragraph(val text: String) : MdBlock()
    data class CodeBlock(val code: String, val language: String? = null) : MdBlock()
    data class Bullet(val text: String) : MdBlock()
    data class Divider(val title: String? = null) : MdBlock()
}

/**
 * A structured, block-based Markdown parser designed for AI-generated responses.
 * Not fully CommonMark compliant. Optimized for scan-ability and progressive disclosure.
 */
object MarkdownParser {
    
    fun parse(text: String): List<MdBlock> {
        val blocks = mutableListOf<MdBlock>()
        val lines = text.lines()
        val lineIterator = lines.iterator()
        
        var currentParagraphBuffer = StringBuilder()
        
        fun flushParagraph() {
            if (currentParagraphBuffer.isNotEmpty()) {
                blocks.add(MdBlock.Paragraph(currentParagraphBuffer.toString().trim()))
                currentParagraphBuffer.clear()
            }
        }
        
        while (lineIterator.hasNext()) {
            val line = lineIterator.next()
            val trimmed = line.trim()
            
            when {
                // Code Block Start
                trimmed.startsWith("```") -> {
                    flushParagraph()
                    val language = trimmed.removePrefix("```").trim().takeIf { it.isNotEmpty() }
                    val codeContent = StringBuilder()
                    var codeBlockClosed = false
                    
                    while (lineIterator.hasNext()) {
                        val codeLine = lineIterator.next()
                        if (codeLine.trim().startsWith("```")) {
                            codeBlockClosed = true
                            break
                        }
                        codeContent.append(codeLine).append("\n")
                    }
                    
                    blocks.add(MdBlock.CodeBlock(codeContent.toString().trimEnd(), language))
                }
                
                // Header
                trimmed.startsWith("#") -> {
                    flushParagraph()
                    val level = trimmed.takeWhile { it == '#' }.length
                    val headerText = trimmed.drop(level).trim()
                    if (level in 1..6 && headerText.isNotEmpty()) {
                         blocks.add(MdBlock.Header(level, headerText))
                    } else {
                        // Not a valid header (e.g. ########), treat as text
                        // Although for simplicity, let's just treat anything starting with # as header if structured nicely, 
                        // but specification says "Detect headers using #, ##, ### syntax".
                        // Use permissive parsing.
                        blocks.add(MdBlock.Header(level.coerceAtMost(6), headerText))
                    }
                }
                
                // Bullet
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    flushParagraph()
                    val bulletText = trimmed.drop(2).trim()
                    blocks.add(MdBlock.Bullet(bulletText))
                }
                
                // Horizontal Rule / Divider (--- or ***)
                (trimmed.all { it == '-' } && trimmed.length >= 3) || (trimmed.all { it == '*' } && trimmed.length >= 3) -> {
                    flushParagraph()
                     // Optionally treat "---" followed by title as Divider with title? 
                     // User specified "Divider(title: String?)".
                     // Standard markdown doesn't have titled dividers, but AI might output them?
                     // Or maybe the user wants us to infer it. The goals say "Divider(title: String?)".
                     // Let's just support plain dividers for now, title null.
                     blocks.add(MdBlock.Divider(null))
                }
                
                // Empty Line
                trimmed.isEmpty() -> {
                    flushParagraph()
                    // Do not add empty paragraphs
                }
                
                // Normal Text (Paragraph)
                else -> {
                    if (currentParagraphBuffer.isNotEmpty()) {
                        currentParagraphBuffer.append(" ")
                    }
                    currentParagraphBuffer.append(trimmed)
                }
            }
        }
        
        flushParagraph() // Flush remaining text
        
        return blocks
    }
}
