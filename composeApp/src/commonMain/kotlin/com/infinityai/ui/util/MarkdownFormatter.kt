package com.infinityai.ui.util

sealed class MdBlock {
    data class Header(val level: Int, val text: String) : MdBlock()

    data class Paragraph(val text: String) : MdBlock()

    data class CodeBlock(val code: String, val language: String? = null) : MdBlock()

    data class Bullet(val text: String) : MdBlock()

    data class OrderedListItem(val index: Int, val text: String) : MdBlock()

    data class Blockquote(val text: String) : MdBlock()

    data class Divider(val title: String? = null) : MdBlock()

    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock()
}

/**
 * A structured, block-based Markdown parser designed for AI-generated responses.
 * Not fully CommonMark compliant. Optimized for scan-ability and progressive disclosure.
 */
object MarkdownParser {
    fun parse(text: String): List<MdBlock> {
        val blocks = mutableListOf<MdBlock>()
        val lines = text.lines()
        var i = 0

        var currentParagraphBuffer = StringBuilder()

        fun flushParagraph() {
            if (currentParagraphBuffer.isNotEmpty()) {
                blocks.add(MdBlock.Paragraph(currentParagraphBuffer.toString().trim()))
                currentParagraphBuffer.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            when {
                // Code Block Start
                trimmed.startsWith("```") -> {
                    flushParagraph()
                    val language = trimmed.removePrefix("```").trim().takeIf { it.isNotEmpty() }
                    val codeContent = StringBuilder()
                    i++ // Move past start marker
                    
                    while (i < lines.size) {
                        val codeLine = lines[i]
                        if (codeLine.trim().startsWith("```")) {
                            break
                        }
                        codeContent.append(codeLine).append("\n")
                        i++
                    }
                    blocks.add(MdBlock.CodeBlock(codeContent.toString().trimEnd(), language))
                }

                // Header
                trimmed.startsWith("#") -> {
                    flushParagraph()
                    val level = trimmed.takeWhile { it == '#' }.length
                    val headerText = trimmed.drop(level).trim()
                    blocks.add(MdBlock.Header(level.coerceIn(1, 6), headerText))
                }

                // Bullet
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    flushParagraph()
                    val bulletText = trimmed.drop(2).trim()
                    blocks.add(MdBlock.Bullet(bulletText))
                }

                // Ordered List Item (1. text, 2. text, etc.)
                trimmed.matches(Regex("""^\d+\.\s.*""")) -> {
                    flushParagraph()
                    val dotIndex = trimmed.indexOf('.')
                    val index = trimmed.substring(0, dotIndex).toIntOrNull() ?: 1
                    val itemText = trimmed.substring(dotIndex + 1).trim()
                    blocks.add(MdBlock.OrderedListItem(index, itemText))
                }

                // Blockquote (> text) — merges consecutive quote lines
                trimmed.startsWith("> ") || trimmed == ">" -> {
                    flushParagraph()
                    val quoteLines = StringBuilder()
                    while (i < lines.size) {
                        val qLine = lines[i].trim()
                        if (qLine.startsWith("> ") || qLine == ">") {
                            if (quoteLines.isNotEmpty()) quoteLines.append("\n")
                            quoteLines.append(if (qLine == ">") "" else qLine.removePrefix("> "))
                            i++
                        } else {
                            break
                        }
                    }
                    blocks.add(MdBlock.Blockquote(quoteLines.toString().trim()))
                    i-- // Step back so main loop i++ picks up next line
                }

                // Horizontal Rule / Divider
                (trimmed.all { it == '-' } && trimmed.length >= 3) || (trimmed.all { it == '*' } && trimmed.length >= 3) -> {
                    flushParagraph()
                    blocks.add(MdBlock.Divider(null))
                }

                // Table Start (starts with |)
                trimmed.startsWith("|") -> {
                    flushParagraph()
                    val tableLines = mutableListOf<String>()
                    
                    // Consume contiguous lines starting with |
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        tableLines.add(lines[i].trim())
                        i++
                    }
                    
                    // Parse table structure
                    // Need at least header, separator, and one row theoretically, but let's be lenient
                    if (tableLines.size >= 2) {
                        val headerRow = tableLines[0]
                        val separatorRow = tableLines[1]
                        
                        // Basic validation: separator should contain dashes
                        if (separatorRow.contains("-")) {
                            val headers = parseTableRow(headerRow)
                            val rows = tableLines.drop(2).map { parseTableRow(it) }
                            blocks.add(MdBlock.Table(headers, rows))
                        } else {
                            // Valid-looking start but invalid separator? Treat as paragraph lines
                            tableLines.forEach { 
                                if (currentParagraphBuffer.isNotEmpty()) currentParagraphBuffer.append(" ")
                                currentParagraphBuffer.append(it)
                            }
                        }
                    } else {
                         // Not enough lines for a table, treat as text
                         tableLines.forEach { 
                            if (currentParagraphBuffer.isNotEmpty()) currentParagraphBuffer.append(" ")
                            currentParagraphBuffer.append(it)
                        }
                    }
                    // Decrement i because the outer loop increments (wait, we control i manually)
                    // We incremented i in the inner loop until it didn't match. 
                    // So i is currently at the first NON-table line. 
                    // We should decrement by 1 so the main loop processes this non-table line?
                    // Actually, let's just continue carefully.
                    i-- // Step back one so the main loop i++ picks up the non-matching line correctly
                }

                // Empty Line
                trimmed.isEmpty() -> {
                    flushParagraph()
                }

                // Normal Text
                else -> {
                    if (currentParagraphBuffer.isNotEmpty()) {
                        currentParagraphBuffer.append(" ")
                    }
                    currentParagraphBuffer.append(trimmed)
                }
            }
            i++
        }

        flushParagraph()
        return blocks
    }

    private fun parseTableRow(row: String): List<String> {
        // Remove leading/trailing pipes and split
        return row.trim().trim('|').split('|').map { it.trim() }
    }
}
