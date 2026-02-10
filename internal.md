# Internal Technical Documentation

This document provides a comprehensive overview of the InfinityAI project's architecture, technology stack, and internal workings. It is intended for developers and technical stakeholders.

## 1. Project Overview

InfinityAI is a local, privacy-focused AI coding assistant built with Kotlin Multiplatform (KMP). It leverages local LLMs (via Ollama) to answer questions about your codebase, indexed using RAG (Retrieval-Augmented Generation).

**Key Capabilities:**
- **Local AI:** Runs entirely offline using Ollama.
- **RAG (Retrieval-Augmented Generation):** Indexes codebases for context-aware answers.
- **Multi-Platform:** Targets Desktop (JVM) and Android.
- **Code Explorer:** File tree navigation and search.
- **Single File Mode:** Lightweight mode for focusing on one file.

## 2. Technology Stack

- **Language:** Kotlin (1.9.+)
- **Framework:** Kotlin Multiplatform (KMP)
- **UI:** Compose Multiplatform (Desktop + Android) - *Now featuring a custom Glassmorphism Design System.*
- **AI Engine:** Ollama (Local LLM server)
- **Models:**
    - **Default Chat:** `qwen2.5-coder:7b` (High performance, low latency).
    - **Optional Chat:** `deepseek-r1`, `qwen2.5-coder:14b`.
    - **Embeddings:** `qwen3-embedding:0.6b`
- **Networking:** Ktor Client
  - **Serialization:** Kotlinx Serialization
- **Indexing:** In-memory Vector Store (Custom `VectorDatabase`) backed by JSON.

## 3. Architecture

The application follows a Unidirectional Data Flow (UDF) pattern, primarily driven by `WizardViewModel`.

### 3.1. Core Components

#### `WizardViewModel` (Shared)
The central nervous system of the application.
- **State Management:** Manages UI state (`currentStep`, `tabs`, `fileTree`, `isAnswerLoading`) using `StateFlow`.
- **Navigation:** Implements a step-based navigation stack (`nextStep`, `previousStep`) allowing backward navigation through the wizard.
- **Orchestration:** Coordinates indexing, searching, and AI generation.
- **LLM Interaction:** Constructs prompts and calls `OllamaClient`.
- **Workspace Management:** Handles project selection, single file mode, and history clearing.

#### `OllamaClient` (Shared)
A Ktor-based client acting as the bridge to the local Ollama server.
- **Endpoints:** `/api/tags`, `/api/pull`, `/api/generate`, `/api/embeddings`.
- **Functions:**
    - `generateEmbeddings(model, prompt)`: Generates vector embeddings for RAG.
    - `generate(model, prompt)`: Sends the full prompt to the LLM.
    - `pullModelProgress(model)`: Streams download progress.

#### `VectorDatabase` (Shared Expect / Platform Actual)
A custom, lightweight vector store implementation designed for local use without heavy dependencies.
- **Backing Store:** The database is persisted as a plain JSON file (`vectors.json` or `db_<project_hash>.json`) in the user's application data directory.
- **Structure:** Stores a list of `VectorDocument` objects. Each document contains:
    - `id`: Unique identifier.
    - `filePath`: Absolute path to the source file.
    - `content`: The actual code chunk text.
    - `embedding`: A high-dimensional vector (1024 dimensions for Qwen) representing the semantic meaning of the content.
- **Search Mechanism (Cosine Similarity):**
    - When a query is made, its embedding is calculated.
    - The database iterates through all stored documents.
    - It calculates the **Cosine Similarity** between the query vector and each document vector.
    - `Similarity = (A . B) / (||A|| * ||B||)`
    - Results are sorted by score (descending) to find the most relevant code chunks.
- **Operations:**
    - `add(doc)`: Inserts a new document.
    - `save()`: Serializes the in-memory list to the JSON file.
    - `load()`: Deserializes the JSON file into memory.
    - `clear()`: Wipes in-memory data and deletes the physical file (used for "Reset Project").

#### `IndexingService` (Shared)
Orchestrates the codebase ingestion process.
- **Flow:**
    1.  Walks the file system using `FileWalker`.
    2.  Reads file content.
    3.  Chunks text using `TextChunker`.
    4.  Generates embeddings via `OllamaClient` (`qwen3-embedding`).
    5.  Stores in `VectorDatabase`.
- **Feedback:** Emits `IndexingStatus` (Progress/Completed/Error).

#### `FileWatcherService` (Shared Expect / Platform Actual)
Monitors the file system for changes.
- **Platform Implementations:** Uses native file watching capabilities (e.g., `java.nio` on Desktop) to trigger re-indexing or updates (currently partial implementation).

#### `PlatformStorage` (Shared Expect / Platform Actual)
Abstractions for file system access.
- **Functions:** `readText`, `writeText`, `exists`, `isFile`, `getAppDataDir`.

### 3.2. Data Flow: RAG Query

The RAG process bridges the gap between the static codebase and the LLM's general knowledge.

![RAG Diagram](files/rag.jpg)

1.  **User Input:** The user types a question (e.g., "How does the file watcher work?") in the `ChatScreen`.
2.  **Query Embedding:** `WizardViewModel` sends this text to `OllamaClient`, which uses the `qwen3-embedding:0.6b` model to convert the question into a 1024-dimensional vector.
3.  **Vector Search:**
    - This vector is passed to the `VectorDatabase`.
    - The database compares this vector against all stored code chunk vectors using **Cosine Similarity**.
    - The top `K` (e.g., 20) most similar chunks are retrieved. These represent the specific code parts most relevant to the question.
4.  **Context Construction:**
    - The system builds a prompt that includes:
        - **System Instructions:** "You are an expert engineer..."
        - **Retrieved Context:** The code content from the search results, wrapped in XML-like tags (`<context_file path="...">...`).
        - **Chat History:** Previous interaction for continuity.
        - **User Query:** The actual question.
5.  **LLM Inference:** This massive, context-enriched prompt is sent to the Chat Model (`qwen2.5-coder`) via `OllamaClient.generate()`.
6.  **Response:** The LLM uses the provided context to answer accurate and specific questions about the code, minimizing hallucinations.
7.  **Display:** The streamed or final response is shown to the user.

## 4. Feature Flags & Configuration

- **`FeatureDriver`:** A singleton object controlling feature availability (e.g., `shouldEnableProjectSelection`).
- **Debug Logging:** A real-time in-memory log list (`_debugLogs`) exposed via `WizardViewModel`, useful for tracing RAG performance and request timing.

## 5. UI Structure

- **`App.kt`:** Root entry point.
- **`WizardScreen`:** Main container switching between steps.
- **`WizardStepLayout`:** A reusable, modular wrapper component for all wizard screens, handling common layout and navigation buttons (Back/Next).
- **`ProjectSelectionScreen`:** Uses a vertical layout with inputs at the top and a "Glass" styled Recent Projects list below.
- **`GlassPrimitives`:** A set of custom UI components (`GlassCard`, `GlassButton`, `GlassTextField`, `GlassSurface`) providing the application's distinct visual identity.
- **`ChatScreen`:** Complex UI with split logic:
    - **Sidebar:** File Explorer, Search, Debug Logs.
    - **Main:** Tabbed interface for multiple chats or file viewers.

## 6. Key Workflows

### Project Selection vs. Single File
- **Project:** Creates a workspace ID based on path hash. Indexes recursively.
- **Single File:** specific `isFile` check. Creates a workspace ID based on file path. Indexes only that file. Auto-opens the file tab.

### Clear History
- **Action:** `WizardViewModel.clearHistory(resetDb = true)`.
- **Effect:** Clears all chat tabs. Deletes the underlying `VectorDatabase` JSON file. Resets in-memory counters.

## 7. Future Considerations
- **Incremental Indexing:** `FileWatcherService` usage needs to be fully hooked up to `VectorDatabase` updates.
- **Semantic Search:** Improving chunking and retrieval strategies.
- **Model Switching:** UI for selecting different Ollama models.
