package com.infinityai.backend.indexing

data class CodeFile(
    val path: String,
    val content: String,
    val language: String,
)

expect class FileWalker() {
    suspend fun walk(rootPath: String): List<CodeFile>
}
