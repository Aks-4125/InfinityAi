# Instructions for AI coding agents

Read this file and the relevant sections of `ARCHITECTURE.md` before changing application behavior. Treat checked-in source and Gradle configuration as authoritative; screenshots, videos, snapshots, and older internal notes can describe planned or historical behavior.

## Project layout

- `:composeApp` — Compose Desktop UI, workspace/indexing integration, and platform-specific implementations.
- `:reasoning-core` — shared reasoning backends, prompt construction, query orchestration, retrieval components, and config.
- Shared Kotlin sources are under each module's `src/commonMain`; desktop implementations are under `src/desktopMain`.
- `settings.gradle.kts` is the authoritative list of configured modules and targets.

## Verified behavior and limitations

- The desktop app defaults to Ollama chat model `qwen3.5:9b` and embedding model `qwen3-embedding:0.6b`; `qwen3:14b` is an available chat alternative.
- Indexing uses local embeddings, a JSON-backed vector database, differential updates, deleted-file cleanup, and a generated project knowledge map. File watcher events can trigger incremental updates.
- `TextChunker` uses regex declaration heuristics and line-based fallback; it is not AST parsing.
- The app has a query planner and vector retrieval. `KeywordIndex`, BM25 scoring, and `SymbolGraph` exist in `reasoning-core`, but are not wired into the active app retrieval flow.
- GitHub Models backend selection exists, but its request currently uses a placeholder Authorization header instead of the configured token. Do not describe cloud mode as working until this is fixed and verified.
- Cloud prompts can contain the user's query and retrieved source snippets. Local embeddings/index do not make cloud chat private. `SecurityGuard` and `MetricsCollector` are not currently wired into the active request path.
- The checked-in Gradle targets are desktop JVM; do not claim Android support without adding and validating that target.

## Change guidelines

- Follow existing Kotlin and Compose patterns and preserve the common/desktop source-set split.
- When changing an `expect` declaration, update and validate every corresponding `actual`.
- Do not log or commit access tokens, private source, local workspace data, generated indexes, build output, or machine-specific paths.
- Do not claim a component is active merely because a class exists; verify the application wiring and call sites.
- Update canonical docs (`README.md`, `ARCHITECTURE.md`, `docs/PROJECT_GUIDE.md`, `llms.txt`) when behavior or configuration changes.

## Validation

Run the smallest relevant Gradle task. On Windows, compile both modules with:

```powershell
.\gradlew.bat :composeApp:compileKotlinDesktop :reasoning-core:compileKotlinDesktop
```

For patch hygiene:

```shell
git diff --check
```
