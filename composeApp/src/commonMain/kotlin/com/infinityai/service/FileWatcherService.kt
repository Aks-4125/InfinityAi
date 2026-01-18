package com.infinityai.service

import com.infinityai.domain.FileEvent
import kotlinx.coroutines.flow.SharedFlow

expect class FileWatcherService() {
    val events: SharedFlow<FileEvent>

    fun startWatching(path: String)

    fun stopWatching()

    fun manualScan(path: String) // For manual sync
}
