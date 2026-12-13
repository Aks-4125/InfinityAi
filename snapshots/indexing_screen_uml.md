# IndexingScreen — UML Component Diagram

> **Historical design snapshot.** Verify indexing behavior against the checked-in source before relying on this diagram.

```mermaid
classDiagram
    class IndexingScreen {
        <<Composable>>
        +state: State~IndexingUiState~
    }

    class IndexingUiState {
        <<Sealed Class>>
    }
    class Idle {
        <<Object>>
        "Preparing..."
        LinearProgressIndicator [indeterminate]
    }
    class Progress {
        <<Data Class>>
        +indexed: Int
        +total: Int
        +currentFile: String
        LinearProgressIndicator [determinate]
    }
    class Completed {
        <<Object>>
        "Indexing Complete" [green]
        Button: "Start Querying"
    }
    class Error {
        <<Data Class>>
        +message: String
        Text [red]
        Button: "Retry"
    }

    class WizardViewModel {
        <<ViewModel>>
        +indexingState: StateFlow~IndexingUiState~
        +navigateToChat()
    }

    IndexingScreen --> WizardViewModel : collectAsState
    IndexingUiState <|-- Idle
    IndexingUiState <|-- Progress
    IndexingUiState <|-- Completed
    IndexingUiState <|-- Error
    Completed --> WizardViewModel : navigateToChat()
```

## Layout

```
┌──────────────────────────────────────────┐
│  Column (centered, padding 32dp)         │
│                                          │
│       "Indexing Your Project"            │
│                                          │
│  [State: Idle]                           │
│    "Preparing..."                        │
│    ████████░░░░░░░░░  (indeterminate)    │
│                                          │
│  [State: Progress]                       │
│    "Processing: AppConstants.kt"         │
│    ████████████░░░░░  45 / 120 files     │
│                                          │
│  [State: Completed]                      │
│    ✓ "Indexing Complete!" (green)         │
│    [🔍 Start Querying]                   │
│                                          │
│  [State: Error]                          │
│    ✗ "Error: Connection failed" (red)    │
│    [🔄 Retry]                            │
│                                          │
└──────────────────────────────────────────┘
```
