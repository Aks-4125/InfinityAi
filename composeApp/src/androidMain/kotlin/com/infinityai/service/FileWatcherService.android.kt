package com.infinityai.service

import com.infinityai.domain.FileEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

actual class FileWatcherService actual constructor() {
    actual val events: SharedFlow<FileEvent> = MutableSharedFlow()

    actual fun startWatching(path: String) {
        // No-op for Android
    }

    actual fun stopWatching() {
        // No-op for Android
    }

    actual fun manualScan(path: String) {
        // No-op for Android
    }
}
