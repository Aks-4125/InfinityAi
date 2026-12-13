# Project guide

This guide maps the checked-in source. Screenshots, demo videos, and files under `snapshots/` may describe behavior that is planned, historical, or not fully integrated.

## Repository map

| Path | Responsibility |
|---|---|
| `composeApp/src/commonMain/kotlin/App.kt` | Compose root and wizard-step routing |
| `composeApp/src/commonMain/kotlin/com/infinityai/ui/wizard/` | Onboarding, project selection, indexing/chat UI, and `WizardViewModel` |
| `composeApp/src/commonMain/kotlin/com/infinityai/backend/` | Ollama client and shared platform declarations |
| `composeApp/src/commonMain/kotlin/com/infinityai/backend/indexing/` | File walking, heuristic chunking, indexing, knowledge-map generation, vector database API |
| `composeApp/src/desktopMain/kotlin/` | Desktop entry point and `actual` platform implementations |
| `reasoning-core/src/commonMain/kotlin/com/infinityai/config/` | Model defaults and workspace config parsing |
| `reasoning-core/src/commonMain/kotlin/com/infinityai/reasoning/` | Reasoning backend and embedding abstractions |
| `reasoning-core/src/commonMain/kotlin/com/infinityai/orchestration/` | Query planning and orchestration |
| `reasoning-core/src/commonMain/kotlin/com/infinityai/prompt/` | Prompt model, building, and rendering |
| `reasoning-core/src/commonMain/kotlin/com/infinityai/retrieval/` | Vector/keyword/symbol retrieval components |
| `reasoning-core/src/commonMain/kotlin/com/infinityai/observability/` | Security and metrics components (not currently wired into chat requests) |
| `gradle/libs.versions.toml` | Dependency and plugin versions |

`settings.gradle.kts` configures `:composeApp` and `:reasoning-core`, with desktop JVM targets.

## Main runtime flow

1. The desktop entry point renders the Compose app and `WizardViewModel` manages wizard/workspace state.
2. `IndexingService` walks source files, applies differential updates, embeds chunks locally using Ollama, removes deleted records, and saves the vector index.
3. The service also generates a project knowledge map and writes it under the workspace `.ai` directory.
4. `QueryOrchestrator` plans the query, obtains semantic vector results, assembles code/project/history context, and calls the active `ReasoningEngine` backend.
5. Workspace watcher events can trigger incremental file indexing or index removal.

## Current defaults and limitations

- Chat model: `qwen3.5:9b`; alternative: `qwen3:14b`.
- Embedding model: `qwen3-embedding:0.6b`.
- Ollama endpoint: `http://localhost:11434`.
- Workspace config path: `<project-root>/.ai/config.yaml`.
- Text chunking uses regex declaration heuristics and line-based fallback, not AST parsing.
- Hybrid retrieval classes exist, but keyword/BM25 and symbol graph indexes are not wired into the active app retrieval flow.
- GitHub Models backend selection exists, but cloud auth currently uses a placeholder header. Cloud prompts may send the query and retrieved source snippets to the provider.
- `SecurityGuard` and `MetricsCollector` are not currently integrated with chat requests.

For architecture and data-flow details, see [Architecture](../ARCHITECTURE.md). Read [AI agent instructions](../AGENTS.md) before making code changes.
