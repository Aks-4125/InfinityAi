package com.infinityai.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

actual class FilePicker {
    actual fun pickDirectory(): String? {
        // Android requires Activity result launcher, complicated to do synchronously in a simple class.
        // For this MVP we focus on Desktop.
        return null
    }
}

@Composable
actual fun rememberFilePicker(): FilePicker {
    return remember { FilePicker() }
}
