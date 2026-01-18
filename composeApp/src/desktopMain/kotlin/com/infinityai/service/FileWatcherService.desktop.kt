package com.infinityai.service

import com.infinityai.domain.FileEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.File
import java.nio.file.ClosedWatchServiceException
import java.nio.file.FileSystems
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.nio.file.StandardWatchEventKinds.ENTRY_DELETE
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY
import java.nio.file.StandardWatchEventKinds.OVERFLOW
import java.nio.file.WatchEvent
import java.nio.file.WatchKey
import java.nio.file.WatchService
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.name

actual class FileWatcherService actual constructor() {
    private val _events = MutableSharedFlow<FileEvent>(replay = 0)
    actual val events: SharedFlow<FileEvent> = _events.asSharedFlow()

    private var watcher: WatchService? = null
    private var watchJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private val keys = mutableMapOf<WatchKey, Path>()

    actual fun startWatching(path: String) {
        stopWatching() // Ensure clean start

        val root = Paths.get(path)
        if (!Files.exists(root)) return

        try {
            watcher = FileSystems.getDefault().newWatchService()
            registerRecursive(root, emitEvents = false)

            watchJob =
                scope.launch {
                    while (true) {
                        val key =
                            try {
                                watcher?.take() // Blocking wait
                            } catch (e: InterruptedException) {
                                null
                            } catch (e: ClosedWatchServiceException) {
                                null
                            } ?: break

                        val dir = keys[key]
                        if (dir != null) {
                            for (event in key.pollEvents()) {
                                val kind = event.kind()
                                if (kind == OVERFLOW) continue

                                val ev = event as WatchEvent<Path>
                                val filename = ev.context()
                                val child = dir.resolve(filename)
                                val absPath = child.toAbsolutePath().toString()

                                if (kind == ENTRY_CREATE) {
                                    if (Files.isDirectory(child)) {
                                        // If a directory is created/moved in, we must register it AND its children
                                        registerRecursive(child, emitEvents = true)
                                    } else {
                                        _events.emit(FileEvent.Created(absPath))
                                    }
                                } else if (kind == ENTRY_MODIFY) {
                                    if (!Files.isDirectory(child)) {
                                        _events.emit(FileEvent.Modified(absPath))
                                    }
                                } else if (kind == ENTRY_DELETE) {
                                    _events.emit(FileEvent.Deleted(absPath))
                                }
                            }
                        }

                        if (!key.reset()) {
                            keys.remove(key)
                            if (keys.isEmpty()) break
                        }
                    }
                }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun registerRecursive(
        root: Path,
        emitEvents: Boolean = false,
    ) {
        try {
            Files.walkFileTree(
                root,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(
                        dir: Path,
                        attrs: BasicFileAttributes,
                    ): FileVisitResult {
                        // Skip hidden directories like .git, .idea, .gradle, build, .infinityai
                        if (dir.name.startsWith(".") || dir.name == "build" || dir.name == "target" || dir.name == "node_modules") {
                            return FileVisitResult.SKIP_SUBTREE
                        }
                        val key = dir.register(watcher, ENTRY_CREATE, ENTRY_DELETE, ENTRY_MODIFY)
                        keys[key] = dir
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(
                        file: Path,
                        attrs: BasicFileAttributes,
                    ): FileVisitResult {
                        if (emitEvents) {
                            val isHidden = file.name.startsWith(".")
                            if (!isHidden) {
                                scope.launch { _events.emit(FileEvent.Created(file.toAbsolutePath().toString())) }
                            }
                        }
                        return FileVisitResult.CONTINUE
                    }
                },
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    actual fun stopWatching() {
        watchJob?.cancel()
        watchJob = null
        try {
            watcher?.close()
        } catch (e: Exception) {
            // Ignore
        }
        keys.clear()
        watcher = null
    }

    actual fun manualScan(path: String) {
        scope.launch {
            val root = File(path)
            if (root.exists()) {
                root.walkTopDown().forEach { file ->
                    // Correctly handle ignored directories
                    val isHidden = file.isHidden || file.name.startsWith(".")
                    val isBuild = file.absolutePath.contains("build") || file.absolutePath.contains("node_modules")

                    if (file.isFile && !isHidden && !isBuild) {
                        // println("Manual Scan found: ${file.absolutePath}") // verify finding
                        _events.emit(FileEvent.Created(file.absolutePath))
                    }
                }
            }
        }
    }
}
