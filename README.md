# InfinityAi

**InfinityAi** is a desktop AI code assistant built with Kotlin Multiplatform and Compose. It indexes project files locally, retrieves code context, and can use Ollama for local chat. An experimental GitHub Models backend is also present, but its authorization wiring is not currently functional; see [Privacy and backend status](#privacy-and-backend-status).

Watch the [offline workflow](https://www.youtube.com/watch?v=Pq24uvldOTU) or the [GitHub Models workflow](https://www.youtube.com/watch?v=zsin9JOMpq4). The cloud demo represents an intended workflow; cloud authentication is currently incomplete in this checkout.

## ✨ Key Features

- **Local code indexing** — Embeddings and the vector index are stored locally; Ollama is used for embeddings.
- **Context-aware Q&A** — Retrieves semantically similar code chunks, adds project structure, optional knowledge-graph context, conversation history, and explicit file references.
- **Query planning** — 12-type query classifier with confidence scoring, entity extraction, follow-up detection, and retrieval strategy selection. BM25 and symbol graph components exist, but are not wired into the app's active retrieval path.
- **Modular Reasoning Engine** — Pluggable backend architecture supporting Ollama (local) and GitHub Models.
- **Hive Mind (Knowledge Graph)** — AI-generated architectural map of your project, injected into prompts for deeper understanding.
- **Heuristic code chunking** — Regex-based declaration boundary detection with line-based fallback; this is not AST parsing.
- **Differential indexing** — Re-indexes changed/new files and removes deleted files when indexing a workspace.
- **File watching** — Workspace file changes can trigger incremental re-indexing or removal.
- **Reasoning Model Support** — Collapsible "Thinking" UI for Qwen3.5 and Qwen3 chain-of-thought reasoning with `<think>` tag parsing.
- **Streaming Responses** — Real-time token-by-token response streaming with live UI updates.
- **Rich Markdown Rendering** — Collapsible sections, syntax-labeled code blocks with copy-to-clipboard, inline formatting (bold, italic, code), and bullet points.
- **Multi-line Text Selection** — Select and copy multi-line text from AI responses for easy code extraction.
- **Multi-Model Selection** — Choose from Qwen3.5 (9B) or Qwen3 (14B).
- **Configurable Context Window** — Adjustable context size (default 32k tokens) for larger projects.
- **Chat Persistence** — Workspace chat tabs are saved and restored.
- **Model Warm-Up** — Pre-loads the selected model into GPU/RAM for faster first response.
- **Security/metrics components** — Security scanning and metrics classes exist in `reasoning-core`, but are not connected to the active chat flow.
- **Glassmorphism UI** — Premium design system with glass-effect cards, liquid animated backgrounds, and dark mode.
- **File Explorer** — Tree view with fuzzy search (exact, prefix, word-boundary, subsequence matching).
- **Single File Mode** — Focus on a single file for quick AI-assisted code review.
- **Multi-Tab Chat** — Open multiple chat sessions and file viewers in tabs.
- **Stop Generation** — Cancel in-progress AI responses at any time.
- **Desktop** — Compose Desktop JVM target; packaging tasks are provided for Windows and macOS.

## Privacy and backend status

With the **Ollama** backend, chat generation and embeddings use the local Ollama service. When using a cloud model, the user query and any retrieved source snippets included in the prompt are sent to the provider; embeddings and the local index remain on the device. Do not treat cloud mode as private/offline.

The GitHub Models UI and backend classes are present, but `GitHubModelsBackend` currently sends a placeholder `Authorization` header instead of the configured token. Cloud authentication is therefore not functional as checked in. `secure_mode` is not a guarantee of prompt redaction: `SecurityGuard` is not wired into requests. Do not put a real token in tracked config files.

Retrieval caveat: semantic vector search is active. `KeywordIndex`, BM25 scoring, and `SymbolGraph` are implemented as core components but are not populated/passed through the app's active retrieval wiring, so hybrid retrieval should not be advertised as an active feature.

## Screenshots

| Provider selection (dark theme) | Provider selection (light theme) |
|---|---|
| ![Provider selection screen in dark theme](screenshots/1.jpg) | ![Provider selection screen in light theme](screenshots/2.jpg) |

| Ollama setup | Model selection |
|---|---|
| ![Ollama setup screen](screenshots/3.jpg) | ![Model selection screen](screenshots/4.jpg) |

| Project selection | Indexing |
|---|---|
| ![Project selection screen](screenshots/5.jpg) | ![Indexing screen](screenshots/6.jpg) |

## 🚀 End User — Requirements & Setup

### Requirements
-   **OS:** Windows 10+ or macOS 12+.
-   **RAM:** Minimum 8 GB (16 GB recommended for 14B models).
-   **Disk Space:** Minimum 10 GB free (for AI model downloads).
-   **Ollama:** Installed and running locally — [Download Ollama](https://ollama.com).

### Setup Steps

1.  **Install Ollama**
    -   Download and install from [ollama.com](https://ollama.com).
    -   Verify installation: open a terminal and run `ollama --version`.

2.  **Start Ollama**
    -   Ollama runs as a background service. On most systems it starts automatically after install.
    -   If not, run `ollama serve` in a terminal.

3.  **Download & Run InfinityAi**
    -   Download the latest release from the [Releases](https://github.com/Aks-4125/InfinityAi/releases) page:
        -   **Windows:** `.msi` installer or Portable `.zip`.
        -   **macOS:** `.dmg` installer or Portable `.zip`.
    -   Install or extract, then launch **InfinityAi**.

4.  **First Launch Wizard**
    -   The app guides you through:
        1.  🤖 **Provider Selection** — Select local Ollama for the supported offline workflow. GitHub Models is shown in the UI, but its authentication is currently incomplete.
        2.  ✅ **Ollama Setup** — The local service is required for chat and embeddings.
        3.  📦 **Model Selection** — Choose a chat model (default: Qwen3.5 9B); Ollama downloads it if needed.
        4.  📂 **Project Selection** — Point to your codebase folder (or a single file).
        5.  🔍 **Indexing** — The app indexes your code into a local vector database.
        6.  💬 **Chat** — Ask questions about your code.

### Configuring Backends

Ollama is the usable local backend and requires no API token. Workspace configuration is loaded from `<project-root>/.ai/config.yaml`; see [`config.sample.yaml`](config.sample.yaml) for supported keys and defaults. GitHub Models configuration is present, but cloud authentication is incomplete in the current source, so do not rely on cloud mode or store a real token in tracked files.

---

## 🛠️ Developer — Requirements & Setup

### Requirements
-   **JDK**: Version 17 or higher (Eclipse Temurin recommended).
    -   Ensure `JAVA_HOME` is set correctly.
-   **Ollama**: Installed and running locally ([ollama.com](https://ollama.com)).
-   **IntelliJ IDEA** (recommended for Desktop development).

### Getting Started

#### 1. Clone the Repository
```bash
git clone https://github.com/Aks-4125/InfinityAi.git
cd InfinityAi
```

#### 2. Run the Application

**Windows (PowerShell / CMD)**
```powershell
# Desktop
./gradlew.bat :composeApp:run
```

**macOS (Terminal)**
```bash
# Desktop
./gradlew :composeApp:run
```

---

## Building Installers

This project includes custom Gradle tasks to generate native installers and portable builds.

### Windows
**Note:** These commands must be run on a Windows machine.

-   **MSI Installer**:
    ```powershell
    ./gradlew.bat buildWindowsInstaller
    ```
    Output location: `composeApp/build/distributions/` or `composeApp/build/compose/binaries/main-release/msi/`

-   **Portable Zip**:
    ```powershell
    ./gradlew.bat buildWindowsPortable
    ```
    Output location: `composeApp/build/distributions/InfinityAi-Windows-Portable.zip`

### macOS
**Note:** These commands must be run on a macOS machine.

-   **DMG Installer**:
    ```bash
    ./gradlew buildMacInstaller
    ```
    Output location: `composeApp/build/distributions/` or `composeApp/build/compose/binaries/main-release/dmg/`

-   **Portable App (Zip)**:
    ```bash
    ./gradlew buildMacPortable
    ```
    Output location: `composeApp/build/distributions/InfinityAi-Mac-Portable.zip`

## Supported Models

| Model                        | Size | Best For | License |
|------------------------------|---|---|---|
| `qwen3.5:9b` (Default)       | ~5.5GB | General tasks with reasoning | Apache 2.0 |
| `qwen3:14b`                  | ~9.0GB | Complex reasoning & large codebases | Apache 2.0 |

Embeddings use `qwen3-embedding:0.6b` by default.

## Troubleshooting

-   **JAVA_HOME error**: Ensure you have JDK 17 installed and the environment variable `JAVA_HOME` points to it.
-   **Permission denied (macOS)**: Run `chmod +x gradlew` to make the wrapper executable.
-   **Ollama not found**: Install Ollama from [ollama.com](https://ollama.com) and ensure it's running (`ollama serve`).
-   **Slow first response**: The model needs to load into memory on first use. Subsequent responses are faster. You can also try a smaller model (7B vs 14B).
-   **Insufficient disk space**: Models require several GB. Ensure at least 10GB free disk space before downloading.
