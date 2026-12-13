# Retrieval and generation architecture

This document describes the code currently wired into the application. It replaces older design diagrams that showed BM25 and symbol-graph retrieval as active paths.

## Indexing path

1. `IndexingService` asks `FileWalker` for supported workspace files.
2. The service compares current file modification times against the local vector store, re-embeds changed/new files, and removes records for deleted files.
3. `TextChunker` uses regex patterns to identify likely declaration boundaries. Large blocks fall back to line-based chunks; no AST parser is used.
4. Chunks are embedded using Ollama and `qwen3-embedding:0.6b` by default, then saved in the desktop JSON-backed vector database.
5. The service builds a project knowledge map and writes it to `.ai/knowledge_graph.json` under the selected workspace.

```mermaid
flowchart LR
    Files["Workspace files"] --> Walker["FileWalker"]
    Walker --> Diff["Modification-time diff / deleted-file cleanup"]
    Diff --> Chunk["Regex chunking + line fallback"]
    Chunk --> Embed["Ollama embedding model"]
    Embed --> VDB["Local JSON vector store"]
    Walker --> KG["Knowledge graph generation"]
    KG --> Workspace["Workspace .ai/knowledge_graph.json"]
```

## Query path

`WizardViewModel` delegates to `QueryOrchestrator`. It classifies the request, selects a retrieval strategy, generates an embedding, retrieves semantically similar vector documents, and assembles the prompt with relevant source snippets, explicitly referenced files, project structure, optional knowledge graph, and recent conversation turns. `ReasoningEngine` sends the prompt to the active backend.

```mermaid
flowchart LR
    Query["User query"] --> Plan["QueryPlanner"]
    Plan --> Emb["Ollama embedding"]
    Emb --> Vector["Semantic vector search"]
    Vector --> Context["Prompt context assembly"]
    Files["Explicit file / project structure"] --> Context
    KG["Optional knowledge graph"] --> Context
    History["Recent conversation"] --> Context
    Context --> Backend["ReasoningEngine"]
    Backend --> Local["OllamaBackend"]
    Backend -. "cloud auth incomplete" .-> Cloud["GitHubModelsBackend"]
```

## Integration gaps and privacy notes

- `HybridRetriever`, `KeywordIndex`, BM25 scoring, and `SymbolGraph` are implemented in `reasoning-core`, but the application does not currently inject/populate those components in the active query pipeline. Do not represent BM25 or symbol boosting as live retrieval signals.
- `SecurityGuard` and `MetricsCollector` exist but have no active chat-request integration.
- GitHub Models backend selection exists, but its HTTP request currently uses a placeholder `Authorization` header instead of the configured token.
- If cloud auth is fixed/enabled, query text and any retrieved source snippets included in the prompt leave the device for the provider. Embeddings and the vector index are local; that does not make the prompt local.
- `TextChunker` is heuristic rather than AST-aware.

See [Architecture](../ARCHITECTURE.md) for broader module and persistence details.
