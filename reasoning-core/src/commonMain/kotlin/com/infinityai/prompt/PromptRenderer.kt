package com.infinityai.prompt

/**
 * Deterministic renderer that converts a StructuredPrompt into a plain text prompt string.
 * Uses the same XML-like tag format as the existing WizardViewModel.internalSubmitQuery
 * for backward compatibility with Ollama and OpenAI-compatible APIs.
 */
object PromptRenderer {

    /**
     * Render a full prompt string from the structured prompt.
     */
    fun render(prompt: StructuredPrompt): String = buildString {
        // System instruction
        appendSection("system") {
            append("You are a highly skilled AI code assistant. ")
            append("Answer questions about code accurately with file paths and line references. ")
            append("Use markdown formatting for code blocks.")
        }

        // Project structure
        if (prompt.projectStructure.isNotEmpty()) {
            appendSection("project_structure") {
                prompt.projectStructure.forEach { appendLine(it) }
            }
        }

        // Knowledge graph (Hive Mind)
        if (!prompt.knowledgeGraph.isNullOrBlank()) {
            appendSection("hive_mind_architecture") {
                append(prompt.knowledgeGraph)
            }
        }

        // Ranked file context from retrieval
        if (prompt.rankedFiles.isNotEmpty()) {
            appendSection("code_context") {
                prompt.rankedFiles.forEachIndexed { index, file ->
                    appendLine("--- File ${index + 1}: ${file.path} (score: ${"%.3f".format(file.score)}) ---")
                    appendLine(file.content)
                    appendLine()
                }
            }
        }

        // Explicit code snippets
        if (prompt.codeSnippets.isNotEmpty()) {
            appendSection("explicit_file_context") {
                prompt.codeSnippets.forEach { chunk ->
                    appendLine("--- ${chunk.filePath} ---")
                    appendLine(chunk.content)
                    appendLine()
                }
            }
        }

        // Conversation history
        if (prompt.conversationHistory.isNotEmpty()) {
            appendSection("history") {
                prompt.conversationHistory.forEach { turn ->
                    appendLine("[${turn.role}]: ${turn.content}")
                }
            }
        }

        // User query
        appendSection("user_query") {
            append(prompt.query)
        }
    }

    private fun StringBuilder.appendSection(tag: String, block: StringBuilder.() -> Unit) {
        appendLine("<$tag>")
        block()
        appendLine()
        appendLine("</$tag>")
        appendLine()
    }
}
