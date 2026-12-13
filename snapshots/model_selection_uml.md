# ModelSelectionScreen — UML Component Diagram

> **Historical design snapshot.** Verify available model names against the checked-in source before relying on this diagram.

```mermaid
classDiagram
    class ModelSelectionScreen {
        <<Composable>>
        +selectedModel: State~String~
        +downloadProgress: State
        +diskSpaceOk: State~Boolean~
    }

    class WizardStepLayout {
        <<Composable Wrapper>>
        +title: "Select AI Model"
        +onBack: previousStep()
        +onNext: nextStep()
    }

    class GlassRichDropdown {
        <<Composable>>
        +options: List~ModelOption~
        +selected: ModelOption
        +onSelect: (ModelOption) → Unit
    }

    class ModelOptionCard {
        <<Composable>>
        +model: ModelOption
        +isSelected: Boolean
        +onSelect: () → Unit
        +enabled: Boolean
    }

    class ModelOption {
        <<Data Class>>
        +name: String
        +size: String
        +description: String
        +license: String
        +isDefault: Boolean
    }

    class DownloadSection {
        <<UI Region>>
        +LinearProgressIndicator
        +statusText: "2.1 / 4.7 GB"
        +GlassButton: "Download Model"
    }

    class WizardViewModel {
        <<ViewModel>>
        +selectedChatModel: StateFlow~String~
        +downloadProgress: StateFlow
        +setSelectedModel(model: String)
        +downloadModel()
        +previousStep()
        +nextStep()
    }

    ModelSelectionScreen --> WizardStepLayout : wraps
    ModelSelectionScreen --> GlassRichDropdown : contains
    ModelSelectionScreen --> DownloadSection : contains
    ModelSelectionScreen --> WizardViewModel : collectAsState
    GlassRichDropdown --> ModelOptionCard : renders each
    ModelOptionCard --> ModelOption : displays
    DownloadSection --> WizardViewModel : downloadModel()
```

## Models Available

| Model               | Size | License | Notes |
|---------------------|------|---------|-------|
| `deepseek-r1:8b`    | ~4.7 GB | MIT | Fast reasoning |
| `deepseek-r1:14b`   | ~9 GB | MIT | Stronger reasoning |
| `qwen2.5-coder:7b`  | ~4.7 GB | Qwen | **Default** — General coding |
| `qwen2.5-coder:14b` | ~9 GB | Qwen | Large codebases |

## Layout

```
┌──────────────────────────────────────────────┐
│  WizardStepLayout (Scrollable)               │
│  Title: "Select AI Model"                    │
│  ┌────────────────────────────────────────┐   │
│  │  GlassRichDropdown                    │   │
│  │  ┌──────────────────────────────────┐  │   │
│  │  │ ◉ qwen2.5-coder:7b  [DEFAULT]   │  │   │
│  │  │   4.7GB · Qwen License           │  │   │
│  │  │   "General coding tasks"         │  │   │
│  │  ├──────────────────────────────────┤  │   │
│  │  │ ○ qwen2.5-coder:14b             │  │   │
│  │  │   9GB · Qwen License             │  │   │
│  │  ├──────────────────────────────────┤  │   │
│  │  │ ○ deepseek-r1:8b                │  │   │
│  │  │   4.7GB · MIT License            │  │   │
│  │  ├──────────────────────────────────┤  │   │
│  │  │ ○ deepseek-r1:14b               │  │   │
│  │  │   9GB · MIT License              │  │   │
│  │  └──────────────────────────────────┘  │   │
│  │                                        │   │
│  │  Download Progress:                    │   │
│  │  ████████████░░░░░░░  2.1 / 4.7 GB    │   │
│  │  [⬇ Download Model]                   │   │
│  └────────────────────────────────────────┘   │
│  [← Back]                    [Next →]        │
└──────────────────────────────────────────────┘
```
