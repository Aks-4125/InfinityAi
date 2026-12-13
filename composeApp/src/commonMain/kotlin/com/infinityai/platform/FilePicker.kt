package com.infinityai.platform

import androidx.compose.runtime.Composable

expect class FilePicker {
    // Shows a directory picker and returns the absolute path, or null if cancelled.
    // Making it suspend to avoid blocking UI thread, though Swing dialogs block.
    // For Desktop, we often invoke this from a callback.
    fun pickDirectory(): String?

    // Shows a file picker and returns the absolute path, or null if cancelled.
    fun pickFile(): String?
}

@Composable
expect fun rememberFilePicker(): FilePicker
