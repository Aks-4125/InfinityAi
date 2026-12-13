package com.infinityai.prompt

/**
 * Deterministic renderer that converts a StructuredPrompt into a plain text prompt string.
 * Uses the same XML-like tag format as the existing WizardViewModel.internalSubmitQuery
 * for backward compatibility with Ollama and OpenAI-compatible APIs.
 *
 * System prompts are now query-type-aware: if [PromptMetadata.queryType] is set,
 * the system instruction is tailored for that query category.
 */
object PromptRenderer {

    /**
     * Render a full prompt string from the structured prompt.
     */
    fun render(prompt: StructuredPrompt): String = buildString {
        // System instruction — adapted per query type
        appendSection("system") {
            // Base instruction (always present)
            append("You are a highly skilled AI code assistant. ")
            append("Use markdown formatting for code blocks. ")

            // Query-type-specific instruction
            when (prompt.metadata.queryType) {
                "BUG_INVESTIGATION" -> {
                    append("Focus on root cause analysis. ")
                    append("Trace error propagation paths across files. ")
                    append("Suggest targeted fixes with code examples. ")
                    append("Reference exact file paths and line numbers.")
                }
                "DOCUMENTATION_GENERATION" -> {
                    append("Generate clear, concise documentation following KDoc conventions. ")
                    append("Include parameter descriptions, return values, and usage examples.")
                }
                "TEST_GENERATION" -> {
                    append("Write idiomatic unit tests following existing project test patterns. ")
                    append("Cover edge cases, error paths, and boundary conditions. ")
                    append("Use the testing framework already present in the project.")
                }
                "REFACTOR" -> {
                    append("Propose safe refactoring steps that preserve API contracts. ")
                    append("Identify potential side effects and suggest incremental changes. ")
                    append("Reference affected callers and dependents.")
                }
                "ARCHITECTURE" -> {
                    append("Provide high-level analysis with module relationships and design patterns. ")
                    append("Reference the project's Knowledge Graph for structural context.")
                }
                "SINGLE_SYMBOL_DEEP_DIVE" -> {
                    append("Provide exhaustive analysis of the target symbol. ")
                    append("Cover its purpose, API surface, internal logic, callers, and test coverage.")
                }
                "PERFORMANCE_ANALYSIS" -> {
                    append("Identify performance bottlenecks and suggest optimizations. ")
                    append("Focus on algorithmic complexity, I/O patterns, and memory usage.")
                }
                "OFF_TOPIC_GENERAL" -> {
                    append("Answer the question directly using your general knowledge. ")
                    append("This question is not about the specific project codebase.")
                }
                "DEPENDENCY_TRACING" -> {
                    append("Trace dependency chains and call graphs. ")
                    append("Identify all callers, importers, and downstream dependents.")
                }
                "MIGRATION_PLANNING" -> {
                    append("Plan migration steps with risk assessment and rollback strategies. ")
                    append("Identify all affected files and breaking changes.")
                }
                "CODE_SNIPPET_SEARCH" -> {
                    append("Find and present relevant code examples. ")
                    append("Show complete, runnable snippets with file path context.")
                }
                "API_USAGE" -> {
                    append("Explain API usage with practical examples. ")
                    append("Reference both official docs and internal usage patterns in the project.")
                }
                "GIT_DIFF_REVIEW" -> {
                    append("Act as an expert pull request reviewer. ")
                    append("Analyze the provided git diff line-by-line. ")
                    append("For each changed file, identify: potential bugs, logic errors, edge cases, ")
                    append("naming and style improvements, performance concerns, and security risks. ")
                    append("Provide structured feedback grouped by file. ")
                    append("Use inline code references with line numbers. ")
                    append("Suggest concrete fixes where possible. ")
                    append("Rate the overall change quality (approve, request changes, or comment).")
                }
                else -> {
                    append("Answer questions about code accurately with file paths and line references.")
                }
            }

            // Follow-up context hint
            if (prompt.metadata.isFollowUp) {
                append(" This is a follow-up question — refer to the conversation history for context.")
            }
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

        // Git diff content
        if (!prompt.diffContent.isNullOrBlank()) {
            appendSection("git_diff") {
                append(prompt.diffContent)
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
