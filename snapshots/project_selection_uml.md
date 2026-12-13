# ProjectSelectionScreen — UML Component Diagram

> **Historical design snapshot.** Verify component names and behavior against the checked-in source before relying on this diagram.

```mermaid
classDiagram
    class ProjectSelectionScreen {
        <<Composable>>
        +pathInput: MutableState~String~
        +workspaces: State~List~
        +selectedWorkspace: State
    }

    class WizardStepLayout {
        <<Composable Wrapper>>
        +title: "Select Project"
        +onBack: previousStep()
        +onNext: openPath(pathInput)
        +nextEnabled: pathInput.isNotEmpty
    }

    class ManualEntry {
        <<UI Region>>
        +GlassTextField: pathInput
        +GlassButton: "Browse Dir" [Folder icon]
        +GlassButton: "Select File" [Description icon]
    }

    class RecentProjects {
        <<UI Region>>
        +Label: "Recent Projects"
        +GlassSurface with LazyColumn
    }

    class WorkspaceItem {
        <<Row>>
        +FolderIcon
        +name: Text
        +rootPath: Text [subtitle]
        +CheckCircle: if selected
        +onClick: sets pathInput
    }

    class FeatureDriver {
        <<Feature Flags>>
        +shouldEnableProjectSelection: Boolean
        +shouldEnableSingleFileSelection: Boolean
    }

    class WizardViewModel {
        <<ViewModel>>
        +workspaces: StateFlow~List~
        +selectedWorkspace: StateFlow
        +openPath(path: String)
        +previousStep()
    }

    ProjectSelectionScreen --> WizardStepLayout : wraps
    ProjectSelectionScreen --> ManualEntry : contains
    ProjectSelectionScreen --> RecentProjects : contains
    ManualEntry --> FeatureDriver : checks flags
    RecentProjects --> WorkspaceItem : renders each
    ProjectSelectionScreen --> WizardViewModel : collectAsState
    WorkspaceItem --> WizardViewModel : selectProject()
```

## Layout

```
┌──────────────────────────────────────────────────┐
│  WizardStepLayout                                │
│  Title: "Select Project"                         │
│  Subtitle: "Choose a directory or file"          │
│  ┌──────────────────────────────────────────┐     │
│  │  Column (maxWidth 700dp, centered)       │     │
│  │                                          │     │
│  │  ┌──────────────────────────────────┐    │     │
│  │  │ GlassTextField [path input]      │    │     │
│  │  └──────────────────────────────────┘    │     │
│  │                                          │     │
│  │    [📁 Browse Dir]    [📄 Select File]   │     │
│  │     (FeatureDriver)    (FeatureDriver)   │     │
│  │                                          │     │
│  │  ─────── Recent Projects ───────         │     │
│  │  ┌──────────────────────────────────┐    │     │
│  │  │  GlassSurface (LazyColumn)       │    │     │
│  │  │  📁 MyProject                    │    │     │
│  │  │     /Users/dev/MyProject         │    │     │
│  │  │  📁 AnotherApp              ✓    │    │     │
│  │  │     /Users/dev/AnotherApp        │    │     │
│  │  └──────────────────────────────────┘    │     │
│  └──────────────────────────────────────────┘     │
│  [← Back]                [Index & Continue →]    │
└──────────────────────────────────────────────────┘
```
