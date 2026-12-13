# Internal technical notes

> This file replaces older internal notes that mixed planned behavior with implemented features. Use [`ARCHITECTURE.md`](ARCHITECTURE.md) and [`docs/PROJECT_GUIDE.md`](docs/PROJECT_GUIDE.md) as the current technical references.

## Current implementation summary

- The Gradle build configures `:composeApp` and `:reasoning-core`, targeting desktop JVM.
- `WizardViewModel` coordinates provider selection, workspace state, tabs, indexing, watchers, and query orchestration.
- `IndexingService` performs differential vector indexing, stale-file cleanup, and local project knowledge-map generation.
- `TextChunker` uses regex declaration heuristics and line fallback; it does not parse language ASTs.
- `QueryOrchestrator` plans queries and assembles semantic vector results, file/project context, an optional knowledge graph, and conversation history.
- Local chat and embeddings use Ollama; defaults are `qwen3.5:9b` and `qwen3-embedding:0.6b`.

## Components that are not active integrations

- `HybridRetriever`, `KeywordIndex`, BM25 scoring, and `SymbolGraph` are present in `reasoning-core`, but are not populated/passed into the active app retrieval flow.
- `SecurityGuard` and `MetricsCollector` exist but are not wired into chat requests.
- The GitHub Models backend and provider selection exist, but its request sends a placeholder authorization header rather than the configured token. Cloud auth is not functional as checked in.
- If cloud requests are enabled after fixing auth, queries and retrieved source snippets included in prompts are sent to the cloud provider. Local embeddings/storage do not make those prompts private.

## Safe engineering rules

- Verify application call sites, not just class existence, before claiming a feature is usable.
- Keep secrets, private workspace data, generated indexes, and build outputs out of commits.
- Validate both modules for changes affecting shared core or app integration:

```powershell
.\gradlew.bat :composeApp:compileKotlinDesktop :reasoning-core:compileKotlinDesktop
```
