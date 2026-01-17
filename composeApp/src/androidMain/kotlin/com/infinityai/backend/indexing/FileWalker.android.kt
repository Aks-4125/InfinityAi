package com.infinityai.backend.indexing

actual class FileWalker {
    actual suspend fun walk(rootPath: String): List<CodeFile> {
        return emptyList()
    }
}
