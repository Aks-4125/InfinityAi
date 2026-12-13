# WelcomeScreen — UML Component Diagram

> **Historical design snapshot.** Verify component names and behavior against the checked-in source before relying on this diagram.

```mermaid
classDiagram
    class WelcomeScreen {
        <<Composable>>
        +currentLanguage: State~String~
        +workspaces: State~List~
    }

    class LeftPanel {
        <<GlassSurface>>
        +Title: Text ["InfinityAi"]
        +Subtitle: Text
        +NewProjectButton: GlassButton
        +LanguageSwitcher: Row [EN | FR]
    }

    class RightPanel {
        <<GlassSurface>>
        +Header: Text ["Recent Projects"]
        +ProjectHistoryList
    }

    class WizardViewModel {
        <<ViewModel>>
        +currentLanguage: StateFlow~String~
        +workspaces: StateFlow~List~
        +nextStep()
        +setLanguage(lang: String)
        +selectProject(path: String)
    }

    WelcomeScreen --> LeftPanel : contains
    WelcomeScreen --> RightPanel : conditional [workspaces.isNotEmpty]
    WelcomeScreen --> WizardViewModel : collectAsState
    LeftPanel --> WizardViewModel : nextStep()
    LeftPanel --> WizardViewModel : setLanguage()
    RightPanel --> WizardViewModel : selectProject()
```

## Layout

```
┌─────────────────────────────────────────────────────────────┐
│  Row (fillMaxSize, padding 24dp)                            │
│  ┌─────────────────────────┐   ┌──────────────────────────┐ │
│  │  GlassSurface (weight 1)│   │ GlassSurface (350dp)     │ │
│  │                         │   │ [Only if workspaces ≠ ∅]  │ │
│  │  ┌───────────────────┐  │   │                          │ │
│  │  │ Title: "InfinityAi"│  │   │  "Recent Projects"       │ │
│  │  │ Subtitle           │  │   │  ┌────────────────────┐  │ │
│  │  │                    │  │   │  │ ProjectHistoryList │  │ │
│  │  │ [🆕 New Project]   │  │   │  │  • Workspace 1     │  │ │
│  │  │                    │  │   │  │  • Workspace 2     │  │ │
│  │  │ [EN] [FR]          │  │   │  │  • ...             │  │ │
│  │  └───────────────────┘  │   │  └────────────────────┘  │ │
│  └─────────────────────────┘   └──────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```
