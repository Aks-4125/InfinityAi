# InfinityAi — Application Flowchart

> **Historical architecture snapshot.** The current runtime flow is documented in `../ARCHITECTURE.md`; verify this diagram against source before relying on it.

## Wizard Navigation Flow

```mermaid
flowchart TD
    START([App Launch]) --> WELCOME[Welcome Screen]

    WELCOME -->|"New Project"| OLLAMA[Ollama Setup Screen]
    WELCOME -->|"Recent Project click"| REOPEN{Existing Workspace?}

    REOPEN -->|Yes| LOAD_DB[Load VectorDatabase]
    LOAD_DB --> DIM_CHECK{Embedding Dimension Match?}
    DIM_CHECK -->|"Mismatch (e.g. 768≠1024)"| CLEAR_DB[Clear DB] --> DIFF_INDEX
    DIM_CHECK -->|Match| DIFF_INDEX[Smart Differential Indexing]
    DIFF_INDEX --> LOAD_CHATS[Load Saved Chats]
    LOAD_CHATS --> CHAT

    OLLAMA --> STATUS{Ollama Status?}
    STATUS -->|Checking| SPINNER[Show Spinner]
    STATUS -->|Running| MODEL[Model Selection Screen]
    STATUS -->|Not Running| START_BTN["Show 'Start Ollama' Button"]
    STATUS -->|Not Installed| DL_BTN["Show 'Download' + 'Check Again'"]
    START_BTN -->|"User clicks Start"| STATUS
    DL_BTN -->|"User clicks Check Again"| STATUS
    SPINNER --> STATUS

    MODEL --> DISK_CHECK{Disk Space ≥ 10GB?}
    DISK_CHECK -->|No| DISK_ERR[Show Disk Space Warning]
    DISK_CHECK -->|Yes| DOWNLOAD_EMB[Download Embedding Model]
    DOWNLOAD_EMB --> DOWNLOAD_CHAT[Download Chat Model]
    DOWNLOAD_CHAT --> PROJECT[Project Selection Screen]

    PROJECT --> PATH_INPUT{User Input}
    PATH_INPUT -->|"Browse Directory"| IS_DIR[Select Directory]
    PATH_INPUT -->|"Select File"| IS_FILE[Select Single File]
    PATH_INPUT -->|"Type path manually"| MANUAL[Manual Path Entry]
    PATH_INPUT -->|"Click Recent Project"| RECENT[Select from History]

    IS_DIR --> INDEXING
    IS_FILE --> INDEXING_SINGLE[Index Single File]
    MANUAL --> INDEXING
    RECENT --> INDEXING

    INDEXING[Indexing Screen] --> WALK[Walk File System]
    INDEXING_SINGLE --> WALK_SINGLE[Read Single File]

    WALK --> SMART{Smart Index}
    SMART -->|"Compare lastModified"| NEW_MOD[New / Modified Files]
    SMART -->|"Detect removed"| DEL[Remove Deleted from DB]
    NEW_MOD --> CHUNK[Text Chunker]
    CHUNK --> EMBED["Generate Embeddings (Semaphore=2)"]
    EMBED --> STORE[Store in VectorDatabase]
    DEL --> STORE
    STORE --> KG["Generate Knowledge Graph (Hive Mind)"]
    KG --> SAVE_KG["Save .ai/knowledge_graph.json"]
    SAVE_KG --> CHAT

    WALK_SINGLE --> CHUNK
    
    CHAT[Chat Screen]

    style START fill:#6c3082,stroke:#fff,color:#fff
    style CHAT fill:#0d7377,stroke:#fff,color:#fff
    style WELCOME fill:#1a1a2e,stroke:#8a2be2,color:#fff
    style OLLAMA fill:#1a1a2e,stroke:#8a2be2,color:#fff
    style MODEL fill:#1a1a2e,stroke:#8a2be2,color:#fff
    style PROJECT fill:#1a1a2e,stroke:#8a2be2,color:#fff
    style INDEXING fill:#1a1a2e,stroke:#8a2be2,color:#fff
```

---

## Chat Query Flow (RAG Pipeline)

```mermaid
flowchart TD
    USER_Q[User Types Question] --> SUBMIT[submitQuery]
    SUBMIT --> ADD_MSG[Add User Message to Active Tab]
    ADD_MSG --> LOADING[Set isAnswerLoading = true]
    LOADING --> INTERNAL[internalSubmitQuery]

    INTERNAL --> STEP1["STEP 1: Generate Query Embedding\n(qwen3-embedding:0.6b → 1024d vector)"]
    STEP1 --> MODE{Active Tab Type?}

    MODE -->|"File Tab (filePath ≠ null)"| FILE_MODE["Single File Mode\nPrimary: Full file content\nSecondary: 5 related chunks"]
    MODE -->|"Chat Tab"| PROJECT_MODE["Project Mode\nRetrieve top 20 chunks\nvia Cosine Similarity"]

    FILE_MODE --> CONTEXT
    PROJECT_MODE --> CONTEXT

    CONTEXT[Context Assembly] --> STRUCT["Inject Project Structure\n(up to 800 file paths)"]
    STRUCT --> HIVE{"Hive Mind:\nKnowledge Graph exists?"}
    HIVE -->|Yes| FEATURES["Inject Feature Names\n+ Smart Detail Injection\n(if query mentions a feature)"]
    HIVE -->|No| EXPLICIT
    FEATURES --> EXPLICIT

    EXPLICIT{"Query mentions\na file by name?"}
    EXPLICIT -->|Yes| READ_FILE["Read full file from disk\n(up to 3 files, 20k chars each)"]
    EXPLICIT -->|No| HISTORY
    READ_FILE --> HISTORY

    HISTORY["Inject Chat History\n(last 10 messages)"]
    HISTORY --> PROMPT["Build Final Prompt\n(System + Structure + KG + Context + History + Query)"]

    PROMPT --> HEALTH["Health Check\n+ Model Warm-Up"]
    HEALTH --> STREAM["generateStream()\nwith num_ctx, think flag"]

    STREAM --> THINKING{Reasoning Model?}
    THINKING -->|"Yes (contains 'r1')"| THINK_ACC["Accumulate thinking tokens\nDisplay in ThinkingBlock"]
    THINKING -->|No| RESP_ACC[Accumulate response tokens]
    THINK_ACC --> RESP_ACC

    RESP_ACC --> UPDATE["Update Tab Messages\n(live streaming UI update)"]
    UPDATE -->|"More tokens"| STREAM
    UPDATE -->|"Stream done"| SAVE["saveChats()\nPersist to disk"]
    SAVE --> DONE[Set isAnswerLoading = false]

    style USER_Q fill:#6c3082,stroke:#fff,color:#fff
    style DONE fill:#0d7377,stroke:#fff,color:#fff
    style STREAM fill:#c56200,stroke:#fff,color:#fff
```

---

## Indexing Service — Smart Differential Flow

```mermaid
flowchart LR
    A[Start Indexing] --> B[Walk File System]
    B --> C[List All Current Files]
    C --> D[Load Existing DB Files]

    D --> E{For Each File}
    E -->|"lastModified > dbTime"| F[Mark as Changed]
    E -->|"Not in DB"| G[Mark as New]
    E -->|"Unchanged"| H[Skip]

    D --> I{Files in DB but not on disk?}
    I -->|Yes| J[Remove from DB]

    F --> K["Chunk + Embed\n(Semaphore permits=2)"]
    G --> K
    K --> L[Store in VectorDatabase]
    J --> L
    L --> M[Save DB to JSON]
    M --> N["Generate Knowledge Graph\n(Hive Mind)"]
    N --> O["Save .ai/knowledge_graph.json"]
    O --> P[Emit Completed Status]

    style A fill:#6c3082,stroke:#fff,color:#fff
    style P fill:#0d7377,stroke:#fff,color:#fff
    style H fill:#333,stroke:#666,color:#999
```
