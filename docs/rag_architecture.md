# InfinityAi RAG Architecture Diagram

## Mermaid Diagram Code

```mermaid
flowchart LR
    %% Styling
    classDef inputStyle fill:#4A90E2,stroke:#2E5C8A,stroke-width:2px,color:#fff
    classDef processingStyle fill:#9B59B6,stroke:#6C3483,stroke-width:2px,color:#fff
    classDef retrievalStyle fill:#27AE60,stroke:#1E8449,stroke-width:2px,color:#fff
    classDef contextStyle fill:#E67E22,stroke:#CA6F1E,stroke-width:2px,color:#fff
    classDef reasoningStyle fill:#E74C3C,stroke:#C0392B,stroke-width:2px,color:#fff
    classDef outputStyle fill:#16A085,stroke:#117A65,stroke-width:2px,color:#fff
    
    %% User Input
    User["👤 User Query<br/>'How does auth work?'"]:::inputStyle
    
    %% Query Processing
    User --> QueryPlanner["🎯 Query Planner<br/>Complexity: MODERATE<br/>Strategy: HYBRID"]:::processingStyle
    QueryPlanner --> EmbedGen["🔢 Embedding Provider<br/>qwen3-embedding:0.6b<br/>1024 dimensions"]:::processingStyle
    
    %% Hybrid Retrieval - Three Parallel Paths
    EmbedGen --> VectorDB["💾 Vector Database<br/>Cosine Similarity"]:::retrievalStyle
    EmbedGen --> KeywordIdx["📝 Keyword Index<br/>BM25 Search"]:::retrievalStyle
    EmbedGen --> SymbolGraph["🕸️ Symbol Graph<br/>Symbol Boosting"]:::retrievalStyle
    
    %% Scoring
    VectorDB --> Score1["Score: 0.85"]:::retrievalStyle
    KeywordIdx --> Score2["Score: 0.72"]:::retrievalStyle
    SymbolGraph --> Score3["Score: 0.68"]:::retrievalStyle
    
    %% Fusion
    Score1 --> HybridRetriever["⚡ Hybrid Retriever<br/>w1×embed + w2×keyword + w3×symbol"]:::retrievalStyle
    Score2 --> HybridRetriever
    Score3 --> HybridRetriever
    
    %% Context Assembly
    HybridRetriever --> TopChunks["📄 Top Ranked Chunks<br/>(5-10 code snippets)"]:::contextStyle
    TopChunks --> PromptBuilder["🔨 Prompt Builder"]:::contextStyle
    
    KnowledgeGraph["🧠 Knowledge Graph<br/>(Hive Mind)"]:::contextStyle --> PromptBuilder
    ProjectStructure["📁 Project Structure"]:::contextStyle --> PromptBuilder
    ConversationHistory["💬 Conversation History"]:::contextStyle --> PromptBuilder
    
    %% Prompt Assembly
    PromptBuilder --> StructuredPrompt["📋 Structured Prompt<br/>(XML-tagged format)"]:::contextStyle
    
    %% Reasoning
    StructuredPrompt --> ReasoningEngine["🤖 Reasoning Engine"]:::reasoningStyle
    ReasoningEngine --> Backend["☁️ Active Backend<br/>Ollama / GitHub Models"]:::reasoningStyle
    
    %% Streaming Response
    Backend --> StreamTokens["⚡ Streaming Tokens<br/>(Real-time)"]:::reasoningStyle
    
    %% Output
    StreamTokens --> MarkdownRenderer["🎨 Markdown Renderer<br/>Code blocks, formatting"]:::outputStyle
    MarkdownRenderer --> Response["💬 AI Response<br/>(Context-aware answer)"]:::outputStyle
    Response --> UserOutput["👤 User receives answer"]:::outputStyle
```

## Architecture Description

### 1. **User Input Stage**
- User submits a natural language query about their codebase

### 2. **Query Processing Stage**
- **Query Planner**: Analyzes query complexity (SIMPLE/MODERATE/COMPLEX) and selects retrieval strategy
- **Embedding Provider**: Generates 1024-dimensional vector using `qwen3-embedding:0.6b`

### 3. **Hybrid Retrieval Stage** (Core Innovation)
Three parallel retrieval signals:
- **Vector Database**: Semantic similarity using cosine distance on embeddings
- **Keyword Index (BM25)**: Lexical matching for exact identifiers and error messages
- **Symbol Graph**: Boosts files containing symbols mentioned in the query

Signals are fused using weighted linear combination:
```
Final Score = w1 × embedding_score + w2 × keyword_score + w3 × symbol_score
```

### 4. **Context Assembly Stage**
- Top-ranked code chunks (5-10 snippets)
- Knowledge Graph (Hive Mind) - architectural map of the project
- Project structure (file tree)
- Conversation history for multi-turn context

All assembled into a **Structured Prompt** with XML tags for clarity.

### 5. **Reasoning Stage**
- **Reasoning Engine**: Routes to active backend
- **Backend**: Ollama (local), GitHub Models (cloud), or Copilot (dev)
- Streams response tokens in real-time

### 6. **Output Stage**
- **Markdown Renderer**: Formats response with code blocks, syntax highlighting
- User receives context-aware, project-specific answer

---

## Key Differentiators

✅ **Hybrid Retrieval**: Combines semantic + lexical + structural signals  
✅ **Knowledge Graph**: AI-generated architectural understanding  
✅ **Streaming**: Real-time token-by-token responses  
✅ **Pluggable Backends**: Switch between local and cloud models  
✅ **Privacy-First**: Embeddings always generated locally
