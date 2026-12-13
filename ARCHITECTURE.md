# Architecture

## Modules and runtime

InfinityAI is a Kotlin Multiplatform project configured for a Compose Desktop JVM application. `:composeApp` contains the UI, workspace/indexing integration, and desktop adapters; `:reasoning-core` contains backend abstractions, prompts, query orchestration, retrieval components, and config parsing.

```mermaid
flowchart TD
    UI["Compose Desktop UI"] --> VM["WizardViewModel"]
    VM --> WS["Workspace and chat state"]
    VM --> IDX["IndexingService"]
    VM --> WATCH["FileWatcherService"]
    VM --> QO["QueryOrchestrator"]
    IDX --> WALK["FileWalker"]
    WALK --> CHUNK["TextChunker (regex heuristics)"]
    CHUNK --> EMB["Ollama embeddings"]
    EMB --> VDB["Local JSON vector database"]
    QO --> VDB
    QO --> PLAN["QueryPlanner and retrieval strategy"]
    PLAN --> PROMPT["PromptBuilder / PromptRenderer"]
    PROMPT --> ENGINE["ReasoningEngine"]
    ENGINE --> OLLAMA["OllamaBackend"]
    ENGINE -. "experimental; auth currently broken" .-> GH["GitHubModelsBackend"]
    IDX --> KG["Knowledge graph generation"]
    KG --> PROMPT
    WATCH --> VM
```

## Indexing and query flow

1. The workspace flow selects project files and an index location in application data.
2. `IndexingService` walks source files, checks modification times, embeds only new or changed files, removes deleted records, and persists the vector database.
3. `TextChunker` uses regex patterns for declaration boundaries, with line-based fallback for oversized blocks. It does not use a language AST.
4. Ollama generates embeddings with `qwen3-embedding:0.6b` by default. Chat defaults to `qwen3.5:9b`; `qwen3:14b` is also offered.
5. `QueryOrchestrator` classifies the query, selects a strategy, searches the vector database, adds selected code and optional project structure/knowledge graph/history, and sends a structured prompt through `ReasoningEngine`.
6. File watcher events can call incremental index or removal operations.

`HybridRetriever`, `KeywordIndex`, BM25 scoring, and `SymbolGraph` are implemented in `reasoning-core`, but current `WizardViewModel` wiring does not populate/pass those indexes into the active query path. The current retrieval path should therefore be described as query-planned semantic vector retrieval, not active hybrid/BM25/symbol ranking.

## Backends and privacy boundary

- **Ollama:** Local chat and embeddings are supported by the active app flow.
- **GitHub Models:** Provider selection and a backend implementation exist, but `GitHubModelsBackend` currently sends a placeholder `Authorization` header rather than the configured token. Cloud authentication is not functional as checked in.
- Cloud prompts include the user query and may include retrieved source snippets. Local embeddings and storage do not prevent those prompt contents from being sent to a cloud provider.
- `SecurityGuard` and `MetricsCollector` exist in `reasoning-core` but are not connected to the active chat request flow. `secure_mode` must not be presented as active PII/secret redaction.

## Persistence and platform boundary

Workspace metadata, chat data, vector indexes, and generated project knowledge maps use local storage. Runtime file locations are selected by platform storage implementations; do not assume project-root paths unless the relevant code explicitly writes there (the knowledge graph is written under the workspace's `.ai` directory).

Desktop filesystem, process, and watcher behavior is implemented behind shared APIs and desktop `actual` implementations. The current Gradle setup targets desktop JVM; other platforms are not configured.

## Known gaps

- GitHub Models auth is blocked by a placeholder authorization value.
- Hybrid keyword/symbol retrieval components are not connected to the active app.
- Security scanning and metrics are not wired into requests.
- Chunking is heuristic, not AST-aware.
- The source supports workspace chats/tabs, but screenshots and design snapshots may depict older flows.

Keep this document aligned with application wiring, not merely available classes or planned features.
