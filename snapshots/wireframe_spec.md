# InfinityAI Wireframe Specification

> **Historical design snapshot.** This is illustrative UI documentation, not a guarantee of current behavior. Use `README.md` and `ARCHITECTURE.md` for current features and implementation status.

This document details the UI structure and user flow for the InfinityAI application.

## 1. Application Frame (`App.kt`)
- **Background**: `LiquidBackground` (Dark, moving gradients, glassmorphism).
- **Theme Toggle**: Floating top-right Icon Button (Sun/Moon).
- **Container**: `Box` filling the screen.

## 2. Onboarding Flow

### 2.1. Welcome Screen (`WelcomeScreen.kt`)
**Layout**: Two-column layout (Left: Main Actions, Right: History).
- **Left Column**:
  - **Title**: "Welcome to InfinityAI" (HeadlineLarge).
  - **Subtitle**: "Your Local, Privacy-Focused AI Coding Assistant".
  - **Primary Action**: "New Project" Button (GlassButton, Icon: Add).
  - **Language**: Text text links ("English", "Français") at the bottom.
- **Right Column** (Visible if history exists):
  - **Header**: "Recent Projects" (HeadlineSmall).
  - **List**: Scrollable list of `GlassCard` items showing project paths and last accessed times.

### 2.2. Ollama Setup (`OllamaSetupScreen.kt`)
**Layout**: Centered Column.
- **Title**: "Ollama Setup" (HeadlineMedium).
- **State-Dependent Content**:
  - **Checking**: Spinner + "Checking statuses...".
  - **Not Installed**: Warning Text + "Download Installer" Button (Opens Browser).
  - **Not Running**: Info Text + "Start Ollama" Button.
  - **Model Missing**: Info Text + "Download Model (~9GB)" Button.
  - **Downloading**: Lottie Animation (Files/arrows) + Progress Bar + "%" Text.
  - **Ready**: "✅ Service Running" + "✅ Model Ready" + "Next" Button.

### 2.3. Project Selection (`ProjectSelectionScreen.kt`)
**Layout**: Centered Column within a Box.
- **Header**: "Select Project" (HeadlineMedium).
- **Instruction**: "Choose the root folder of your codebase."
- **Form Area**:
  - **Row 1**:
    - `GlassTextField` (Placeholder: "Project Path", Width: 400dp).
    - `GlassButton` "Browse Dir" (Icon: Folder).
    - `GlassButton` "Select File" (Icon: Description) [If enabled].
  - **Row 2** (Spacer after):
    - `GlassButton` "Open" (Icon: Login, Enabled only if path is valid).

### 2.4. Indexing (`IndexingScreen.kt`)
**Layout**: Centered Column.
- **Title**: "Indexing Project".
- **Status**:
  - **Progress**: "Processing: [Filename]" + LinearProgressIndicator.
  - **Count**: "[Indexed] / [Total] files".
- **Completion**:
  - "Indexing Complete!" (Green Text).
  - "Start Querying" Button.

## 3. Main Workspace (`ChatScreen.kt`)
**Layout**: Split View (Sidebar + Main Content).

### 3.1. Sidebar (Left Pane, Fixed Width ~260dp)
**Container**: `GlassSurface` (Rounded corners).
- **Header Row**:
  - Title: "Project Explorer".
  - Actions: Refresh Icon, Delete/Reset Icon.
- **Stats**: "Indexed Chunks: [N]" (Small Label).
- **Divider**.
- **Search**: `GlassTextField` ("Search files...").
- **Content Area** (Weight 1f):
  - **Default**: `FileTree` (Recursive list of folders/files, expandable).
  - **Searching**: Flat List of `FileNode` results with icons.
- **Footer**:
  - **Debug Logs**: List of recent system events (if enabled).

### 3.2. Main Content (Right Pane)
**Layout**: Column.

#### A. Tab Bar (Top)
- `ScrollableTabRow` (Transparent).
- **Tabs**: Project Title / File Names.
- **Actions**: Close "X" on tabs, "+" Button to open new Chat Tab.
- **Indicator**: Bottom accent line.

#### B. Workspace Area (Row, Weight 1f)
**Split**: Optional Code Viewer (Left) + Chat Interface (Right).

**1. Code Viewer Panel** (Visible when a file is open)
- **Container**: `GlassSurface`.
- **Header**: File Name.
- **Content**: `LazyColumn` showing file content.
- **Style**: Monospace font, syntax highlighting (basic).

**2. Chat Interface Panel**
- **Container**: Column.
- **Messages Area** (Weight 1f):
  - `LazyColumn` with `GlassChatBubble` items.
  - **User**: Right aligned, Accent Color background.
  - **AI**: Left aligned, Surface Color background, Markdown rendered.
  - **Loading**: Lottie Animation used when generating.
- **Input Area** (Bottom):
  - **Row**:
    - `GlassTextField` ("Ask about your code...", Weight 1f, Enter to send).
    - `GlassButton` (Icon: Send).

## 4. Visual Style & Theme
- **Glassmorphism**: High usage of `GlassSurface` (translucent backgrounds with blur/noise).
- **Typography**: Inter/Roboto (Clean, modern).
- **Colors**:
  - Primary/Accent: Cyan/Blue gradients.
  - Background: Deep Dark Blue/Black ("Liquid" shader effect).
  - Text: High contrast white/grey.
