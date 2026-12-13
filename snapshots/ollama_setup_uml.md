# OllamaSetupScreen — UML Component Diagram

> **Historical design snapshot.** Verify component names and behavior against the checked-in source before relying on this diagram.

```mermaid
classDiagram
    class OllamaSetupScreen {
        <<Composable>>
        +status: State~OllamaStatus~
    }

    class WizardStepLayout {
        <<Composable Wrapper>>
        +title: "Setup Ollama"
        +onBack: previousStep()
        +onNext: nextStep()
        +nextEnabled: status == Running
    }

    class OllamaStatus {
        <<Sealed Class>>
    }
    class Checking {
        <<Object>>
        CircularProgressIndicator
        "Checking..."
    }
    class Running {
        <<Object>>
        "✓ Ollama is Running"
        "Service is ready"
    }
    class NotRunning {
        <<Object>>
        Warning Text
        GlassButton: "Start Ollama"
    }
    class Installing {
        <<Object>>
        CircularProgressIndicator
        "Starting..."
    }
    class NotInstalled {
        <<Object>>
        Error Text
        GlassButton: "Download Installer"
        GlassButton: "Check Again"
    }

    class WizardViewModel {
        <<ViewModel>>
        +ollamaStatus: StateFlow~OllamaStatus~
        +startOllama()
        +retryCheck()
        +previousStep()
        +nextStep()
    }

    OllamaSetupScreen --> WizardStepLayout : wraps
    OllamaSetupScreen --> WizardViewModel : collectAsState
    OllamaStatus <|-- Checking
    OllamaStatus <|-- Running
    OllamaStatus <|-- NotRunning
    OllamaStatus <|-- Installing
    OllamaStatus <|-- NotInstalled
    NotRunning --> WizardViewModel : startOllama()
    NotInstalled --> WizardViewModel : retryCheck()
```

## Layout

```
┌──────────────────────────────────────────┐
│  WizardStepLayout                        │
│  Title: "Setup Ollama"                   │
│  Subtitle: "Ensure Ollama is running"    │
│  ┌────────────────────────────────────┐   │
│  │  Column (centered)                │   │
│  │                                   │   │
│  │  [State: Checking]                │   │
│  │    ○ Spinner + "Checking..."      │   │
│  │                                   │   │
│  │  [State: Running]                 │   │
│  │    ✓ "Ollama is Running" (green)  │   │
│  │                                   │   │
│  │  [State: NotRunning]              │   │
│  │    ⚠ Warning + [▶ Start Ollama]   │   │
│  │                                   │   │
│  │  [State: NotInstalled]            │   │
│  │    ✗ Error (red)                  │   │
│  │    [⬇ Download] [🔄 Check Again]  │   │
│  └────────────────────────────────────┘   │
│  [← Back]              [Next →]          │
└──────────────────────────────────────────┘
```
