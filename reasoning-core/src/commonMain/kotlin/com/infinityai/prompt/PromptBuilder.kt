package com.infinityai.prompt

import com.infinityai.orchestration.QueryPlan

/**
 * Fluent builder for assembling a StructuredPrompt incrementally.
 */
class PromptBuilder {
    private var query: String = ""
    private val rankedFiles = mutableListOf<RankedFile>()
    private val codeSnippets = mutableListOf<CodeChunk>()
    private val projectStructure = mutableListOf<String>()
    private var knowledgeGraph: String? = null
    private val conversationHistory = mutableListOf<ConversationTurn>()
    private var metadata = PromptMetadata()
    private var diffContent: String? = null

    fun query(query: String) = apply { this.query = query }

    fun addRankedFile(path: String, content: String, score: Double, source: String = "embedding") = apply {
        rankedFiles.add(RankedFile(path, content, score, source))
    }

    fun addRankedFiles(files: List<RankedFile>) = apply {
        rankedFiles.addAll(files)
    }

    fun addCodeSnippet(filePath: String, content: String, score: Double) = apply {
        codeSnippets.add(CodeChunk(filePath, content, score))
    }

    fun projectStructure(structure: List<String>) = apply {
        this.projectStructure.clear()
        this.projectStructure.addAll(structure)
    }

    fun knowledgeGraph(json: String?) = apply { this.knowledgeGraph = json }

    fun addConversationTurn(role: String, content: String) = apply {
        conversationHistory.add(ConversationTurn(role, content))
    }

    fun conversationHistory(history: List<ConversationTurn>) = apply {
        this.conversationHistory.clear()
        this.conversationHistory.addAll(history)
    }

    fun metadata(metadata: PromptMetadata) = apply { this.metadata = metadata }

    fun mode(mode: QueryMode) = apply { this.metadata = this.metadata.copy(mode = mode) }

    fun modelName(name: String) = apply { this.metadata = this.metadata.copy(modelName = name) }

    /**
     * Inject query plan metadata so PromptRenderer can adapt the system prompt.
     */
    fun queryPlan(plan: QueryPlan) = apply {
        this.metadata = this.metadata.copy(
            queryType = plan.primaryType.name,
            isFollowUp = plan.isFollowUp
        )
    }

    fun diffContent(diff: String?) = apply { this.diffContent = diff }

    fun build(): StructuredPrompt = StructuredPrompt(
        query = query,
        rankedFiles = rankedFiles.toList(),
        codeSnippets = codeSnippets.toList(),
        projectStructure = projectStructure.toList(),
        knowledgeGraph = knowledgeGraph,
        conversationHistory = conversationHistory.toList(),
        diffContent = diffContent,
        metadata = metadata
    )
}
