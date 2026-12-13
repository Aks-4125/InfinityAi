package com.infinityai.prompt

/**
 * Type-safe structured prompt representing all context needed for a reasoning request.
 * Replaces the inline prompt string construction that was in WizardViewModel.
 */
data class StructuredPrompt(
    /** The user's natural language query. */
    val query: String,
    /** Files ranked by relevance from the retrieval layer. */
    val rankedFiles: List<RankedFile> = emptyList(),
    /** Extracted code snippets with relevance scores. */
    val codeSnippets: List<CodeChunk> = emptyList(),
    /** Project directory structure for context. */
    val projectStructure: List<String> = emptyList(),
    /** Knowledge graph / Hive Mind JSON, if available. */
    val knowledgeGraph: String? = null,
    /** Conversation history for multi-turn context. */
    val conversationHistory: List<ConversationTurn> = emptyList(),
    /** Raw git diff content for code review queries. */
    val diffContent: String? = null,
    /** Metadata about the request. */
    val metadata: PromptMetadata = PromptMetadata()
)

/** A file ranked by the retrieval layer. */
data class RankedFile(
    val path: String,
    val content: String,
    val score: Double,
    /** Source that contributed this file (e.g. "embedding", "keyword", "symbol"). */
    val source: String = "embedding"
)

/** A code chunk extracted during retrieval. */
data class CodeChunk(
    val filePath: String,
    val content: String,
    val score: Double
)

/** A single turn in the conversation history. */
data class ConversationTurn(
    val role: String,  // "user" or "assistant"
    val content: String
)

/** Metadata about the prompt request context. */
data class PromptMetadata(
    val mode: QueryMode = QueryMode.PROJECT,
    val modelName: String = "",
    val contextWindowSize: Int = 32768,
    /** Query type name for system prompt adaptation (e.g. "BUG_INVESTIGATION"). Null = generic. */
    val queryType: String? = null,
    /** Whether this is a follow-up query referencing prior conversation context. */
    val isFollowUp: Boolean = false
)

/** Query modes matching the existing app behavior. */
enum class QueryMode {
    /** Full project context with retrieval. */
    PROJECT,
    /** Single active file only. */
    SINGLE_FILE
}
