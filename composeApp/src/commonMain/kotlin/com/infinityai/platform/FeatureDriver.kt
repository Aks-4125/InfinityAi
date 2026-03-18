package com.infinityai.platform

object FeatureDriver {
    // Feature: Enable Ollama (local AI) provider option
    // When false, the Ollama card on Provider Selection is visible but disabled
    const val shouldEnableOllama: Boolean = false

    // Feature: Auto-download and launch Ollama (skip manual install/setup)
    const val shouldUseBundledOllama: Boolean = true

    // Feature: Select and Open a whole project directory
    const val shouldEnableProjectSelection: Boolean = true

    // Feature: Select and Open a single file for focused chat
    const val shouldEnableSingleFileSelection: Boolean = true

    // Feature: Show Debug UI logs in the sidebar
    const val shouldEnableDebugUi: Boolean = true

    // Feature: Show RGB Thinking Indicator (Performance heavy)
    const val shouldEnableRgbThinkingIndicator: Boolean = false

    // Feature: Show "Thinking" state with collapsible UI (e.g. for DeepSeek-R1)
    const val shouldEnableThinkingUi: Boolean = true

    // Feature: Show Chat History pane and management
    const val shouldEnableChatHistory: Boolean = true
}
