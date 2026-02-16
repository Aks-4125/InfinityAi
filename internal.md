# Internal Technical Documentation

This document provides a comprehensive overview of the InfinityAI project's architecture, technology stack, and internal workings. It is intended for developers and technical stakeholders.

## 1. Project Overview

InfinityAI is a local, privacy-focused AI coding assistant built with Kotlin Multiplatform (KMP). It leverages local LLMs (via Ollama) to answer questions about your codebase, indexed using RAG (Retrieval-Augmented Generation). It features a **Hive Mind** system that builds a Knowledge Graph of your project's architecture for smarter, context-aware responses.

**Key Capabilities:**
- **Local AI:** Runs entirely offline using Ollama.
- **RAG (Retrieval-Augmented Generation):** Indexes codebases for context-aware answers.
- **Hybrid Retrieval:** Combines embedding similarity, BM25 keyword search, and symbol-graph boosting.
- **Modular Reasoning Engine:** Pluggable backend architecture (Ollama local, GitHub Models).
- **Hive Mind (Knowledge Graph):** AI-generated architectural map of your project for intelligent context injection.
- **Smart/Differential Indexing:** Only re-indexes new or modified files, dramatically speeding up re-opens.
- **Incremental Indexing:** File watcher triggers real-time index updates on file create/modify/delete.
- **Reasoning Model Support:** Native `<think>` tag parsing and collapsible "Thinking" UI for DeepSeek-R1, Qwen3, and other reasoning models.
- **Streaming Responses:** Real-time token-by-token streaming with progressive UI updates.
- **Multi-line Text Selection:** Select and copy multi-line text from AI responses for easy code extraction.
- **Multi-Platform:** Targets Desktop (JVM) and Android.
- **Code Explorer:** File tree navigation with scored fuzzy search (exact, prefix, word-boundary, subsequence matching).
- **Single File Mode:** Lightweight mode for focusing on one file.
- **Chat Persistence:** Chats are saved per-workspace and restored on re-open.
- **Model Warm-Up:** Pre-loads the selected model into GPU/RAM memory for faster first response.
- **Stop Generation:** Users can cancel in-progress AI responses.

## 2. Technology Stack

- **Language:** Kotlin (1.9.+)
- **Framework:** Kotlin Multiplatform (KMP)
- **UI:** Compose Multiplatform (Desktop + Android)
  - Custom **Glassmorphism Design System** (`GlassCard`, `GlassButton`, `GlassTextField`, `GlassSurface`, `GlassDropdown`, `GlassChatBubble`, `GlassSidebar`)
  - **LiquidBackground** — Animated radial gradient blobs for a premium visual identity.
  - **Lottie Animations** via Compottie for loading states.
- **AI Engine:** Ollama (Local LLM server)
- **Models:**
    - **Chat (Selectable):**
        - `qwen3:8b` — Default. Reasoning + coding with thinking mode (~4.9GB). Apache 2.0.
        - `qwen3:14b` — Stronger reasoning and deeper analysis (~9.0GB). Apache 2.0.
        - `deepseek-r1:8b` — Fast reasoning, low resource usage (~4.7GB). MIT License.
        - `deepseek-r1:14b` — Stronger reasoning (~9GB). MIT License.
        - `qwen2.5-coder:7b` — General coding tasks (~4.7GB). Qwen License.
        - `qwen2.5-coder:14b` — Large codebase & refactoring (~9GB). Qwen License.
    - **Embeddings:** `qwen3-embedding:0.6b` (1024 dimensions)
- **Networking:** Ktor Client
- **Serialization:** Kotlinx Serialization
- **Indexing:** In-memory Vector Store (Custom `VectorDatabase`) backed by JSON, with differential indexing support.
- **Retrieval:** Hybrid retrieval fusing embedding, BM25 keyword (via `KeywordIndex`), and symbol-graph scores.
- **Strings:** Centralized in `AppStrings.kt` with structured categories (Title, Subtitle, Message, Action, Label, Log).
- **Constants:** Centralized in `AppConstants.kt` (timeouts, file extensions, disk space thresholds).
- **Model Defaults:** Centralized in `ModelDefaults.kt` (default chat/embedding models, thinking-capable model prefixes).
- **Module Layout:**
    - `:composeApp` — UI, platform-specific code, and adapter classes (`OllamaBackend`, `OllamaEmbeddingProvider`).
    - `:reasoning-core` — Platform-agnostic reasoning abstractions, retrieval, orchestration, and observability.

## 3. Architecture

The application follows a Unidirectional Data Flow (UDF) pattern, primarily driven by `WizardViewModel`.

### 3.1. Core Components

#### `WizardViewModel` (Shared)
The central nervous system of the application.
- **State Management:** Manages UI state (`currentStep`, `tabs`, `fileTree`, `isAnswerLoading`, `isDarkMode`, `contextWindowSize`) using `StateFlow`.
- **Navigation:** Implements a step-based wizard: `Welcome → OllamaSetup → ModelSelection → ProjectSelection → Indexing → Chat`. Backward navigation supported.
- **Orchestration:** Delegates query processing to `QueryOrchestrator` while managing UI state, chat persistence, and workspace lifecycle.
- **Reasoning Infrastructure:** Lazy-initialized `OllamaBackend`, `OllamaEmbeddingProvider`, `ReasoningEngine`, and `QueryOrchestrator`.
- **Workspace Management:** Handles project selection, single file mode, workspace history, and recent projects.
- **Chat Persistence:** `saveChats()` / `loadChats()` — Serializes/deserializes `ChatTab` lists to JSON files per workspace. Gated by `FeatureDriver.shouldEnableChatHistory`.
- **Model Warm-Up:** `preloadModelAndCheckHealth()` — Pre-loads the selected model into memory before first query.
- **Stop Generation:** `stopGeneration()` — Cancels the current coroutine `Job` for in-progress responses.
- **File Search:** Scored fuzzy search with exact/prefix/word-boundary/subsequence matching (`calculateMatchScore`, `subsequenceMatch`).
- **Dark Mode Toggle:** `toggleTheme()` switches between light and dark themes.
- **Language Support:** `setLanguage()` for i18n.

#### `OllamaClient` (Shared)
A Ktor-based client acting as the bridge to the local Ollama server.
- **Endpoints:** `/api/tags`, `/api/pull`, `/api/generate`, `/api/embeddings`, health check (`/`).
- **Functions:**
    - `checkHealth()`: Verifies Ollama server is responsive.
    - `getTags()`: Lists installed models.
    - `pullModel(model)` / `pullModelProgress(model)`: Downloads models with real-time progress streaming (bytes completed/total).
    - `warmupModel(model)`: Pre-loads model into GPU/RAM for faster inference.
    - `generateStream(model, prompt, think, context, options)`: Streams responses token-by-token with `thinking` support for reasoning models. Includes configurable `num_ctx` (context window) and `num_predict` options.
    - `generate(model, prompt, options)`: Non-streaming generation.
    - `generateEmbeddings(model, prompt, maxRetries)`: Generates vector embeddings with retry logic.
- **Error Handling:** `safeCall()` wrapper with configurable defaults, exponential backoff on retries for embeddings.
- **Timeout Configuration:** Centralized in `AppConstants` (30s connect, configurable generation retry).

#### `VectorDatabase` (Shared Expect / Platform Actual)
A custom, lightweight vector store implementation designed for local use without heavy dependencies.
- **Backing Store:** Persisted as a plain JSON file (`vectors.json` or project-specific `db_<hash>.json`) in the project's `.ai/` directory.
- **Structure:** Stores a list of `VectorDocument` objects. Each document contains:
    - `id`: Unique identifier (`<filePath>#<chunkIndex>`).
    - `filePath`: Absolute path to the source file.
    - `content`: The actual code chunk text.
    - `embedding`: A 1024-dimensional vector (Qwen) representing the semantic meaning.
    - `lastModified`: Timestamp for differential indexing support.
- **Search Mechanism (Cosine Similarity):**
    - `Similarity = (A . B) / (||A|| * ||B||)`
    - Results sorted by descending score.
- **Differential Indexing Support:**
    - `getLastModified(filePath)`: Returns stored modification timestamp for a file.
    - `getDimension()`: Returns embedding dimension (used for model-switch detection — e.g., 768 vs 1024).
    - `remove(filePath)`: Removes all entries for a given file path.
    - `listFiles()`: Returns all unique file paths in the database.
- **Operations:** `add(doc)`, `save()`, `load()`, `clear()`, `count()`, `search(queryEmbedding, limit)`.

#### `IndexingService` (Shared)
Orchestrates the codebase ingestion process with **differential (smart) indexing**.
- **Smart Indexing Flow:**
    1.  Walks the file system using `FileWalker`.
    2.  Compares file `lastModified` timestamps against stored DB metadata.
    3.  **Only re-indexes new or modified files.** Skips unchanged files entirely.
    4.  **Detects deleted files** and removes them from the index.
    5.  Chunks text using `TextChunker` (AST-aware, function/class boundary detection).
    6.  Generates embeddings via `EmbeddingProvider` (with `OllamaClient` fallback).
    7.  Optionally builds `KeywordIndex` for BM25 hybrid retrieval.
    8.  Stores in `VectorDatabase` with `Mutex` for thread-safe writes.
    9.  **Concurrent embedding** via `Semaphore(2)` — 2 files processed in parallel, balanced for CPU/GPU.
- **Incremental Indexing:** `indexFile(path)` and `removeFile(path)` for file watcher events (create/modify/delete).
- **Hive Mind Integration:** After indexing completes, triggers `KnowledgeGraphGenerator` to build/update the architectural Knowledge Graph.
- **Feedback:** Emits `IndexingStatus` (Progress/Completed/Error) via `channelFlow`.

#### `:reasoning-core` Module

A platform-agnostic Kotlin Multiplatform module containing the new reasoning architecture.

##### Reasoning Layer (`com.infinityai.reasoning`)
- **`ReasoningBackend`** — Interface for pluggable AI backends (`isAvailable()`, `generateResponse()`).
- **`EmbeddingProvider`** — Interface for pluggable embedding generation (`generateEmbedding()`, `isAvailable()`).
- **`ReasoningEngine`** — Strategy pattern dispatcher. Holds one active backend, supports runtime switching.
- **`GitHubModelsBackend`** — GitHub Models API integration (free-tier fallback, OpenAI-compatible endpoint).

##### Prompt System (`com.infinityai.prompt`)
- **`StructuredPrompt`** — Type-safe data class replacing inline prompt string construction. Contains `query`, `rankedFiles`, `codeSnippets`, `projectStructure`, `knowledgeGraph`, `conversationHistory`, and `metadata` (including `queryType` and `isFollowUp` from the Query Plan).
- **`PromptBuilder`** — Fluent builder for constructing `StructuredPrompt` instances. Supports `.queryPlan(plan)` to thread classification metadata.
- **`PromptRenderer`** — Deterministic XML-tag renderer with **query-type-aware system prompts** — tailors system instructions per query category (e.g., bug → root cause focus, docs → KDoc conventions, off-topic → general knowledge).

##### Retrieval Layer (`com.infinityai.retrieval`)
- **`KeywordIndex`** — BM25-based keyword search with code-aware tokenization (camelCase splitting).
- **`SymbolGraph`** — Tracks symbol definitions and references across files for symbol-based relevance boosting.
- **`HybridRetriever`** — Fuses three retrieval signals (embedding, keyword, symbol) using configurable linear weights. Accepts a dynamic `RetrievalConfig` per query (defaults to constructor-provided config). Short-circuits with empty results when `topK=0`.
- **`RetrievalConfig`** — Configurable weights (`embeddingWeight`, `keywordWeight`, `symbolWeight`). Validation: sum-to-1.0 check bypassed when `topK=0` (NONE strategy); all weights must be non-negative.

##### Orchestration Layer (`com.infinityai.orchestration`)
- **`QueryOrchestrator`** — Central pipeline: query planning → embedding → dynamic retrieval → prompt assembly → reasoning. Uses `QueryPlan` for strategy selection, supports NONE short-circuit (skip retrieval for off-topic queries), and implements cascading fallback (hybrid → keyword → embedding) for low-confidence queries.
- **`QueryPlanner`** — **Enhanced multi-signal query analyzer** with:
  - 12+ specialized query types (e.g., `SINGLE_SYMBOL_DEEP_DIVE`, `BUG_INVESTIGATION`, `DOCUMENTATION_GENERATION`, `OFF_TOPIC_GENERAL`)
  - Confidence scoring (0.0–1.0) with multi-label secondary type detection
  - Entity extraction (files, symbols, error patterns, keywords)
  - Conversation-aware follow-up detection via pronoun/reference patterns
  - Active file context boost for currently open files
  - Backward-compatible `classify()` and `suggestRetrievalLimit()` methods
- **`QueryPlan`** — Data class holding the full query analysis: `primaryType`, `secondaryTypes`, `confidence`, `extractedEntities`, `retrievalStrategy`, `contextBudgetProfile`, `isFollowUp`, `complexity`.
- **`RetrievalStrategySelector`** — Maps 8 `RetrievalStrategy` enums (`NONE`, `KEYWORD_ONLY`, `EMBEDDING_ONLY`, `HYBRID_BALANCED`, `HYBRID_SYMBOL_HEAVY`, `HYBRID_KEYWORD_HEAVY`, `HYBRID_SEMANTIC_HEAVY`, `CASCADING`) to concrete `RetrievalConfig` presets with tuned weights.
- **`ContextBudgetManager`** — Token budget allocation with **query-aware budget profiles** (`balanced`, `symbol_deep_dive`, `bug_investigation`, `documentation`) that allocate different proportions to context sections.

##### Observability Layer (`com.infinityai.observability`)
- **`QueryMetrics`** — Data class capturing latency, token usage, chunk counts, backend info, and **query plan metrics** (`queryType`, `queryConfidence`, `retrievalStrategy`, `fallbacksUsed`, `entitiesExtracted`).
- **`MetricsCollector`** — Aggregates metrics and logs performance data including query plan fields. Keeps a rolling window of recent queries.
- **`SecurityGuard`** — File exclusion (`.env`, credentials), PII scanning (emails, API keys), and secret pattern detection. Supports secure mode (enabled by default).

##### Configuration (`com.infinityai.config`)
- **`AppConfig`** — YAML-backed configuration for backend selection, model names, retrieval weights, and security settings.

#### Adapters (`:composeApp`)
- **`OllamaBackend`** — Adapts `OllamaClient.generateStream()` to the `ReasoningBackend` interface.
- **`OllamaEmbeddingProvider`** — Adapts `OllamaClient.generateEmbeddings()` to the `EmbeddingProvider` interface (default model: `qwen3-embedding:0.6b`, 1024 dims).

#### `KnowledgeGraphGenerator` (Shared) — *Hive Mind*
AI-powered architectural analysis that builds a structural Knowledge Graph of the project.
- **Input:** List of all file paths in the project (up to 2000 files).
- **Process:** Sends a structured prompt to the chat model asking it to identify features, modules, layers, components, and tests.
- **Output:** A JSON map of features → `FeatureComponent` (layer, components, technologies, tests). Saved to `<project_root>/.ai/knowledge_graph.json`.
- **Usage in RAG:** The Knowledge Graph is injected into prompts via two mechanisms:
    1. **Always:** Feature name summary (`<project_features>` tag).
    2. **Smart Injection:** If the user query mentions a specific feature, its full architectural detail is injected (`<hive_mind_architecture>` tag).

#### `FileWatcherService` (Shared Expect / Platform Actual)
Monitors the file system for changes.
- **Platform Implementations:** Uses native file watching capabilities (e.g., `java.nio` on Desktop).
- **Events:** Emits `FileEvent.Created`, `FileEvent.Modified`, `FileEvent.Deleted`.
- **Integration:** `WizardViewModel.handleFileEvent()` triggers `indexFile()` or `removeFile()` for real-time incremental updates.
- **Manual Refresh:** `manualScan()` for user-triggered re-scan.

#### `PlatformStorage` (Shared Expect / Platform Actual)
Abstractions for file system access.
- **Functions:** `readText`, `writeText`, `exists`, `isFile`, `getAppDataDir`, `getLastModified`, `getUsableSpace`, `getCurrentTimeMillis`.

### 3.2. Data Flow: RAG Query (via QueryOrchestrator)

The RAG process bridges the gap between the static codebase and the LLM's general knowledge. Since Phase 4, `WizardViewModel.internalSubmitQuery` delegates to `QueryOrchestrator`.

![RAG Diagram](files/rag.jpg)

1.  **User Input:** The user types a question in the `ChatScreen`.
2.  **ViewModel → Orchestrator:** `WizardViewModel` builds a `QueryContext` (query, active file, conversation history, model options) and passes it to `QueryOrchestrator.execute()`.
3.  **Query Planning:** `QueryPlanner.plan()` analyzes the query with multi-signal classification:
    - Classifies into one of 12+ query types with confidence scoring
    - Extracts entities (files, symbols, error patterns)
    - Detects conversation follow-ups via pronoun/reference patterns
    - Boosts confidence for the currently active file
    - Selects a `RetrievalStrategy` and `contextBudgetProfile`
4.  **Strategy Selection:** `RetrievalStrategySelector` maps the chosen strategy to a concrete `RetrievalConfig` with tuned weights. OFF_TOPIC queries short-circuit to skip retrieval entirely.
5.  **Embedding Generation:** `EmbeddingProvider` (via `OllamaEmbeddingProvider`) generates a query embedding vector.
6.  **Hybrid Retrieval:** `HybridRetriever` fuses three signals using the dynamic `RetrievalConfig`:
    - **Embedding search** — Cosine similarity via `VectorDatabase`.
    - **BM25 keyword search** — Lexical matching via `KeywordIndex` (exact identifiers, error messages).
    - **Symbol boosting** — `SymbolGraph` boosts files containing symbols mentioned in the query.
    - **Cascading fallback:** Low-confidence queries try hybrid → keyword-only → embedding-only.
7.  **Context Budget:** `ContextBudgetManager` applies a query-aware budget profile (e.g., `bug_investigation` allocates more tokens to stack traces and error locations).
8.  **Prompt Assembly:** `PromptBuilder` constructs a `StructuredPrompt` with query plan metadata, rendered by `PromptRenderer` with a query-type-aware system prompt.
9.  **Reasoning:** `ReasoningEngine` dispatches to the active `ReasoningBackend` (Ollama by default), returning a streaming `Flow<ReasoningChunk>`.
10. **Streaming UI:** Tokens stream back to the ViewModel for real-time rendering with markdown, code blocks, and thinking UI.

### 3.3. Data Flow: Single File Mode
- When a file (not directory) is selected, the system creates a dedicated workspace and vector DB (`vectors_<filename>.json`).
- In chat, the full file content is provided as primary context (`<context_file>`), with related chunks from the vector DB as supplementary context (`<related_file>`).
- The file tab auto-opens in the chat interface.

## 4. Feature Flags & Configuration

### `FeatureDriver` (Shared)
A singleton object controlling feature availability:
- `shouldEnableProjectSelection` — Enable full project directory selection.
- `shouldEnableSingleFileSelection` — Enable single file selection mode.
- `shouldEnableDebugUi` — Show debug logs in the sidebar.
- `shouldEnableRgbThinkingIndicator` — RGB loading animation (performance heavy, disabled by default).
- `shouldEnableThinkingUi` — Collapsible "Thinking" block for reasoning models.
- `shouldEnableChatHistory` — Chat persistence pane and management.

### `AppConstants` (Shared)
- `OLLAMA_PORT` / `OLLAMA_BASE_URL` — Ollama server endpoint.
- `MIN_DISK_SPACE_BYTES` — 10GB minimum disk space threshold for model downloads.
- `FileExtensions` — Categorized file extension sets (Kotlin, Java, Android, iOS, Python, Web, Flutter, Native, Config) with `ALL_INDEXABLE` combined set.
- `TIMEOUT_CONNECT` / `TIMEOUT_GENERATE_RETRY_BASE` — Network timeout values.

### Runtime Configuration
- **Chat Model:** Selectable from 6 options (Qwen3 8B/14B, DeepSeek-R1 8B/14B, Qwen2.5-Coder 7B/14B) with license info.
- **Context Window Size:** Configurable (`_contextWindowSize`, default 32768 tokens).
- **Backend Selection:** Configurable via `.ai/config.yaml`:
    - **Ollama (Default):** Local, offline processing. Zero configuration beyond Ollama installation.
    - **GitHub Models:** Cloud-based using GitHub's free-tier models (e.g., GPT-4o). Requires GitHub PAT.
- **Debug Logging:** Real-time in-memory log list (`_debugLogs`) exposed via `WizardViewModel`, useful for tracing RAG performance and request timing.

## 5. UI Structure

### Layout & Navigation
- **`App.kt`:** Root entry point.
- **`WizardScreen`:** Main container switching between steps.
- **`WizardStepLayout`:** Reusable wrapper for wizard screens with common layout and navigation buttons (Back/Next).
- **`WelcomeScreen`:** Landing page with app branding.
- **`OllamaSetupScreen`:** Ollama health check, install, and start controls.
- **`ModelSelectionScreen`:** Card-based model picker with `GlassRichDropdown`, license info, size, and recommendations. Includes download progress with byte-level stats.
- **`ProjectSelectionScreen`:** Vertical layout with manual path entry, Browse Dir / Select File buttons, and Recent Projects list.
- **`ProjectHistoryScreen`:** View and manage past workspace history.
- **`IndexingScreen`:** Progress bar with file count and current file status.
- **`ChatScreen`:** Complex UI with split pane:
    - **Sidebar (3 modes):** File Explorer | Search | Debug Logs. Includes indexed chunk count display.
    - **Main:** Tabbed interface for multiple chats or file viewers. Tab management (new, close, delete, switch).

### Design System
- **`GlassPrimitives`:** `GlassCard`, `GlassButton`, `GlassTextField`, `GlassSurface` — Core glassmorphism components.
- **`GlassDropdown` / `GlassRichDropdown`:** Dropdown selector with Glassmorphism styling, used for model selection and context size in chat settings.
- **`GlassChatBubble`:** Styled chat message bubbles.
- **`GlassSidebar`:** Sidebar container with glass effect.
- **`GlassInputs`:** Input field components.
- **`LiquidBackground`:** Animated radial gradient blobs (purple, cyan, red) providing the app's premium background aesthetic.
- **`GlassTypography` / Theme:** Custom typography and color system using Material Design 3 `colorScheme`.

### Markdown Rendering Pipeline
AI responses are rendered through a structured pipeline:
1. **`MarkdownParser`** (`MarkdownFormatter.kt`) — Parses raw markdown text into a list of `MdBlock` nodes: `Header`, `Paragraph`, `CodeBlock`, `Bullet`, `Divider`.
2. **`MarkdownDisplay`** (`MarkdownRenderer.kt`) — Renders `MdBlock` list as Compose UI:
    - **Collapsible Header Sections:** Headers become expandable/collapsible sections with animated chevron icons and context-aware icons (summary, risk, files, suggestions).
    - **Code Blocks:** Syntax-labeled code blocks with Copy-to-Clipboard button.
    - **Inline Formatting:** Bold (`**`), italic (`*`), and inline code (`` ` ``) via regex-based `parseInlineFormatting`.
    - **Bullet Points:** Styled bullet lists with inline formatting support.
    - **Text Selection:** `SelectionContainer` wrapping for copy-paste support.

### Thinking UI
- **`ThinkingBlock`:** Collapsible UI component for reasoning model output (e.g., DeepSeek-R1's `<think>` tags).
- **`parseThinking`:** Extracts `<think>...</think>` content from model output and separates it from the final response.
- Gate: Controlled by `FeatureDriver.shouldEnableThinkingUi`.

## 6. Key Workflows

### Project Selection vs. Single File
- **Project:** Creates a workspace ID based on path hash. Indexes recursively. Stores DB in `<project>/.ai/vectors.json`.
- **Single File:** `isFile` check. Creates a workspace ID based on file path. Indexes only that file. Stores DB in `<parent>/.ai/vectors_<filename>.json`. Auto-opens the file tab.

### Smart Index (Re-Open)
When reopening a previously indexed project:
1. Loads existing `VectorDatabase`.
2. **Dimension check** — If DB dimensions don't match expected (1024 for Qwen), clears DB (handles model migration, e.g., Nomic 768 → Qwen 1024).
3. Triggers **differential indexing** — only processes new/modified/deleted files.
4. Regenerates Knowledge Graph.
5. Loads saved chat history.
6. Pre-loads model and navigates directly to Chat.

### Model Download
1. **Pre-flight disk space check** — Requires 10GB minimum free space.
2. Downloads embedding model (`qwen3-embedding:0.6b`) with progress streaming.
3. Downloads selected chat model with progress streaming (byte-level stats: `current / total GB`).
4. Skips already-installed models.

### Clear History
- **Action:** `WizardViewModel.clearHistory(resetDb = true)`.
- **Effect:** Resets all chat tabs. Optionally deletes the underlying `VectorDatabase` JSON file and resets in-memory counters. Updates workspace metadata.

### Ollama Health Monitoring
- **Polling Loop:** Background coroutine checks Ollama status every 60s (when running) or 5s (when not running).
- **Model Preload:** On entering chat, health check → model warm-up → ready status indicator.
- **Pre-query checks:** Health check and model warm-up before every query for reliability.

## 7. Future Considerations
- ~~**Semantic Search:** Improving chunking strategies (AST-aware chunking).~~ ✅ Implemented via regex-based boundary detection in `TextChunker`.
- ~~**Query Intelligence:** Smarter query classification and dynamic retrieval.~~ ✅ Implemented via enhanced `QueryPlanner` with 12 types, confidence scoring, and dynamic strategies.
- **Cloud Backend Activation:** Connect `GitHubModelsBackend` with real API credentials and OAuth flow.
- **Multi-Tab Context:** Sharing context across multiple open chat tabs.
- **Project-Level Summaries:** LLM-generated architectural summaries for README auto-generation.
- **Plugin System:** Extensible architecture for custom tools and integrations.
- **Metrics Dashboard:** Expose `MetricsCollector` data (including query plan metrics) through a debug panel in the UI.
- **YAML-Configurable Strategies:** Allow query type → retrieval strategy mappings to be overridden via `.ai/config.yaml`.
