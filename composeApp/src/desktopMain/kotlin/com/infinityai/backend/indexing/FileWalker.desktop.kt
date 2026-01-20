package com.infinityai.backend.indexing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual class FileWalker {
    actual suspend fun walk(rootPath: String): List<CodeFile> =
        withContext(Dispatchers.IO) {
            println("FileWalker: Starting walk for: $rootPath")
            val root = File(rootPath)
            if (!root.exists()) {
                println("FileWalker: Root does not exist")
                return@withContext emptyList()
            }
            // Handle single file selection
            if (root.isFile) {
                return@withContext listOf(
                    CodeFile(
                        path = root.absolutePath,
                        content = root.readText(),
                        language = root.extension
                    )
                )
            }
            if (!root.isDirectory) {
                 // Should not be reached given isFile check above, but for safety
                println("FileWalker: Root is not a directory")
                return@withContext emptyList()
            }

            val allowedExtensions = setOf(
                "kt", "java", "swift", "m", "h", "kts", "gradle", "storyboard",
                "yaml", "yml", "md", "txt", "properties", "toml", "bat", "sh"
            )
            //"xml", "json", "yml", "yaml", "properties", "toml", "bat", "sh"
            val ignoredDirs = setOf("build", ".gradle", "Pods", "DerivedData", "node_modules", ".git", ".idea")

            val result = mutableListOf<CodeFile>()

            // Simple recursive walk or Files.walk
            // Using File.walkTopDown for simplicity interacting with ignoredDirs checks
            root.walkTopDown()
                .onEnter { file ->
                    // Always enter the root directory
                    if (file.absolutePath == root.absolutePath) return@onEnter true

                    val name = file.name
                    val isHidden = name.startsWith(".")
                    val isBuild = ignoredDirs.contains(name) || name == "derivedData"
                    !isHidden && !isBuild
                }
                .filter { file ->
                    file.isFile && allowedExtensions.contains(file.extension.lowercase())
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
