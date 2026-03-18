package com.infinityai.ui.wizard

enum class WizardStep {
    Welcome,
    ProviderSelection,
    OllamaSetup,
    ModelSelection,
    GitHubTokenSetup,
    ProjectSelection,
    Indexing,
    Chat,
}

sealed class OllamaStatus {
    object Checking : OllamaStatus()

    object Running : OllamaStatus()

    object NotRunning : OllamaStatus() // Installed but stopped

    object NotInstalled : OllamaStatus()

    object Installing : OllamaStatus() // Or Starting

    object ModelMissing : OllamaStatus()

    object DownloadingModel : OllamaStatus()
}
