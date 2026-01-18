package com.infinityai.backend.indexing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual class FileWalker {
    actual suspend fun walk(rootPath: String): List<CodeFile> =
        withContext(Dispatchers.IO) {
            val root = File(rootPath)
            if (!root.exists() || !root.isDirectory) return@withContext emptyList()

            val allowedExtensions = setOf("kt", "java", "swift", "m", "h", "xml", "kts", "gradle", "storyboard")
            val ignoredDirs = setOf("build", ".gradle", "Pods", "DerivedData", "node_modules", ".git", ".idea")

            val result = mutableListOf<CodeFile>()

            // Simple recursive walk or Files.walk
            // Using File.walkTopDown for simplicity interacting with ignoredDirs checks
            root.walkTopDown()
                .onEnter { file ->
                    val name = file.name
                    val isHidden = name.startsWith(".")
                    val isBuild = name == "build" || name == "derivedData" || name == "node_modules"
                    !isHidden && !isBuild
                }
                .filter { file ->
                    file.isFile && allowedExtensions.contains(file.extension)
                }
                .forEach { file ->
                    try {
                        val content = file.readText()
                        result.add(
                            CodeFile(
                                path = file.absolutePath,
                                content = content,
                                language = file.extension,
                            ),
                        )
                    } catch (e: Exception) {
                        // Ignore read errors
                    }
                }

            result
        }
}
