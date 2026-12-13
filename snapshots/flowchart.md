# InfinityAI Technical Flowcharts

> **Historical architecture snapshot.** The current runtime flow is documented in `../ARCHITECTURE.md`; verify this diagram against source before relying on it.

This document outlines the core data and control flows within the application.

## 1. High-Level System Architecture

```mermaid
graph TD
    User([User]) <--> UI[Compose UI]
    UI <--> VM[WizardViewModel]
    
    subgraph Data Layer
        VM --> Repo[WorkspaceRepository]
        VM --> FS[FileWatcherService]
        VM <--> VDB[VectorDatabase]
    end
    
    subgraph AI Backend
        VM --> Indexing[IndexingService]
        Indexing --> Ollama[OllamaClient]
        VM --> Ollama
        Ollama --> LocalLLM[Local Ollama Server]
        
        VDB <--> Storage[(JSON Storage)]
    end
```

## 2. Initialization & Setup Flow

This flow describes the startup sequence and Ollama dependency check.

```mermaid
sequenceDiagram
    participant User
    participant App
    participant VM as WizardViewModel
    participant OM as OllamaManager
    participant OC as OllamaClient

    User->>App: Launch App
    App->>VM: Initialize
    VM->>VM: currentStep = Welcome
    User->>VM: Next Step
    VM->>VM: currentStep = OllamaSetup
    VM->>VM: checkOllama()
    
    rect rgb(240, 248, 255)
        Note right of VM: Status Check Loop
        VM->>OM: isOllamaRunning()?
        alt Running
            VM->>OC: getTags()
            OC-->>VM: [deepseek-r1:14b, nomic-embed-text]
            alt Models Present
                VM->>VM: Status = Running
            else Missing Models
                VM->>VM: Status = ModelMissing
            end
        else Installed but Stopped
            VM->>VM: Status = NotRunning
        else Not Installed
            VM->>VM: Status = NotInstalled
        end
    end
    
    alt Missing Models
        User->>VM: downloadModel()
        VM->>OC: pullModelProgress()
        OC-->>VM: Stream Progress
        VM-->>UI: Update Progress UI
    end
```

## 3. Indexing Pipeline

How code is ingested into the Vector Database.

```mermaid
flowchart LR
    Start([Select Project]) --> Walker[FileWalker]
    Walker -->|List Files| Filter{Filter logic}
    
    Filter -->|Valid Source| Chunker[TextChunker]
    Filter -->|Binary/Ignored| Skip([Skip])
    
    Chunker -->|Chunks of Code| Embed[OllamaClient]
    
    subgraph Embedding Process
        Embed -->|Request| Model[nomic-embed-text]
        Model -->|Vector<768>| Embed
    end
    
    Embed -->|VectorDocument| VDB[VectorDatabase]
    VDB -->|Persist| JSON[(vectors.json)]
    
    VDB -->|Update| UI[Usage Stats]
```

## 4. RAG & Chat Loop

The "Ask about your code" flow.

```mermaid
sequenceDiagram
    participant U as User
    participant VM as WizardViewModel
    participant OC as OllamaClient
    participant VDB as VectorDatabase
    participant LLM as Ollama Server

    U->>VM: Submit Query ("How does X work?")
    VM->>VM: Add User Message to History
    
    %% Step 1: Embedding
    VM->>OC: generateEmbeddings(query)
    OC-->>VM: Query Vector
    
    %% Step 2: Retrieval
    VM->>VDB: search(vector, limit=20)
    Note right of VDB: Cosine Similarity Search
    VDB-->>VM: List<VectorDocument> (Context)
    
    %% Step 3: Prompt Construction
    VM->>VM: Build Prompt
    Note right of VM: Combine System Prompt +<br/>Context XML + History
    
    %% Step 4: Generation
    VM->>OC: generate(prompt)
    OC->>LLM: Stream Request
    LLM-->>OC: Stream Tokens
    OC-->>VM: Update UI Stream
    VM-->>U: Display AI Response
```

## 5. Technical Details

### Components
- **`WizardViewModel`**: Central state holder. Uses `StateFlow` for UI reactivity. Manages the wizard steps (`Welcome` -> `Setup` -> `Project` -> `Indexing` -> `Chat`).
- **`VectorDatabase`**: A custom Kotlin implementation of a vector store.
  - **Storage**: Plain JSON serialization using `kotlinx.serialization`.
  - **Search**: Brute-force Cosine Similarity (O(N)). Efficient enough for <10k chunks.
  - **Schema**: `id`, `filePath`, `content`, `embedding` (List<Double>).
- **`OllamaClient`**: Ktor-based HTTP client interacting with `localhost:11434`.

### Key Data Structures
- **`VectorDocument`**: The unit of storage. Represents a file or a chunk of a file.
- **`ChatMessage`**: Simple data class (`content`, `isUser`).
- **`ProjectWorkspace`**: Metadata about known projects (`rootPath`, `dbPath`, `timestamps`).
