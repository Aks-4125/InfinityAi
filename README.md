# InfinityAi

**InfinityAi** is a privacy-first, offline AI Code Assistant built with Kotlin Multiplatform (KMP) and JetBrains Compose. Run a powerful AI assistant directly on your desktop (Windows/macOS) — no cloud, no data leaves your machine. Powered by **Qwen3**, **Qwen 2.5 Coder**, and **DeepSeek-R1** via Ollama.

## ✨ Key Features

- **100% Offline & Private** — All processing happens locally via Ollama. Your code never leaves your machine.
- **RAG-Powered Code Understanding** — Indexes your entire codebase into a vector database for context-aware AI answers.
- **Hybrid Retrieval** — Combines embedding similarity, BM25 keyword search, and symbol-graph boosting with dynamic per-query weight tuning.
- **Intelligent Query Planning** — 12-type query classifier with confidence scoring, entity extraction, conversation-aware follow-up detection, and dynamic retrieval strategy selection.
- **Modular Reasoning Engine** — Pluggable backend architecture supporting Ollama (local) and GitHub Models.
- **Hive Mind (Knowledge Graph)** — AI-generated architectural map of your project, injected into prompts for deeper understanding.
- **Smart/Differential Indexing** — Re-opening a project only re-indexes new or modified files. Deleted files are auto-cleaned.
- **AST-Aware Code Chunking** — Regex-based function/class boundary detection keeps logical code units together during indexing.
- **Incremental File Watching** — Real-time file system monitoring triggers instant re-indexing on file changes.
- **Reasoning Model Support** — Collapsible "Thinking" UI for DeepSeek-R1 and Qwen3 chain-of-thought reasoning with `<think>` tag parsing.
- **Streaming Responses** — Real-time token-by-token response streaming with live UI updates.
- **Rich Markdown Rendering** — Collapsible sections, syntax-labeled code blocks with copy-to-clipboard, inline formatting (bold, italic, code), and bullet points.
- **Multi-line Text Selection** — Select and copy multi-line text from AI responses for easy code extraction.
- **Multi-Model Selection** — Choose from Qwen3 (8B/14B), DeepSeek-R1 (8B/14B), or Qwen2.5-Coder (7B/14B) with license transparency.
- **Configurable Context Window** — Adjustable context size (default 32k tokens) for larger projects.
- **Chat Persistence** — Chats are saved per-project and restored on re-open.
- **Model Warm-Up** — Pre-loads the selected model into GPU/RAM for faster first response.
- **Observability & Security** — Query metrics, latency tracking, and PII/secret scanning for cloud-safe prompts.
- **Glassmorphism UI** — Premium design system with glass-effect cards, liquid animated backgrounds, and dark mode.
- **File Explorer** — Tree view with fuzzy search (exact, prefix, word-boundary, subsequence matching).
- **Single File Mode** — Focus on a single file for quick AI-assisted code review.
- **Multi-Tab Chat** — Open multiple chat sessions and file viewers in tabs.
- **Stop Generation** — Cancel in-progress AI responses at any time.
- **Cross-Platform** — Desktop (Windows, macOS).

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
    -   The app will guide you through:
        1.  ✅ **Ollama Check** — Verifies Ollama is running.
        2.  📦 **Model Selection** — Choose a chat model (default: Qwen3 8B). The app downloads it for you.
        3.  📂 **Project Selection** — Point to your codebase folder (or a single file).
        4.  🔍 **Indexing** — The app indexes your code into a local vector database.
        5.  💬 **Chat** — Start asking questions about your code!

### Configuring Backends

InfinityAi supports multiple AI backends. By default, it uses **Ollama** (local, offline). You can optionally configure cloud backends for additional flexibility.

#### **Ollama (Default)**
-   **Zero configuration** — Just install Ollama and you're ready.
-   **100% offline** — No API keys, no cloud dependencies.
-   **Recommended for privacy-sensitive projects.**

#### **GitHub Models**
-   Use GitHub's free-tier cloud models (e.g., GPT-4o, Llama 3.1).
-   **Requires a GitHub Personal Access Token (PAT)** with appropriate permissions.

**Setup:**
1.  Create a `.ai` folder in your project root (if it doesn't exist).
2.  Create a `config.yaml` file inside `.ai/` with the following content:

```yaml
# Active backend: "ollama" (default) or "github-models"
backend: github-models

# GitHub Personal Access Token (required for cloud backends)
github_token: github_pat_YOUR_TOKEN_HERE

# Cloud model name (for GitHub Models backend)
cloud_model: gpt-4o

# Security settings
secure_mode: true
```

3.  Restart InfinityAi. It will now use GitHub Models for chat while still using local embeddings.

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
| `qwen3:8b` (Default)         | ~4.9GB | General tasks with reasoning | Apache 2.0 |
| `qwen3:14b`                  | ~9.0GB | Complex reasoning & large codebases | Apache 2.0 |
| `deepseek-r1:8b`             | ~4.7GB | Fast reasoning, low resources | MIT License |
| `deepseek-r1:14b`            | ~9GB | Stronger reasoning & explanations | MIT License |
| `qwen2.5-coder:7b`           | ~4.7GB | General coding tasks | Qwen License |
| `qwen2.5-coder:14b`          | ~9GB | Large codebases & refactoring | Qwen License |

## Troubleshooting

-   **JAVA_HOME error**: Ensure you have JDK 17 installed and the environment variable `JAVA_HOME` points to it.
-   **Permission denied (macOS)**: Run `chmod +x gradlew` to make the wrapper executable.
-   **Ollama not found**: Install Ollama from [ollama.com](https://ollama.com) and ensure it's running (`ollama serve`).
-   **Slow first response**: The model needs to load into memory on first use. Subsequent responses are faster. You can also try a smaller model (7B vs 14B).
-   **Insufficient disk space**: Models require several GB. Ensure at least 10GB free disk space before downloading.
