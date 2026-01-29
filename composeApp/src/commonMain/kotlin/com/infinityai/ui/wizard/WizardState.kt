package com.infinityai.ui.wizard

enum class WizardStep {
    Welcome,
    ModelSelection,
    ModelDownload, // New step for GGUF download
    ProjectSelection,
    Indexing,
    Chat,
}

