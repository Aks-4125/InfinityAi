package com.infinityai.backend.indexing

actual class VectorDatabase actual constructor(storagePath: String) {
    actual fun add(doc: VectorDocument) {}

    actual fun search(
        queryEmbedding: List<Double>,
        limit: Int,
    ): List<VectorDocument> = emptyList()

    actual fun save() {}

    actual fun load() {}

    actual fun count(): Int = 0

    actual fun listFiles(): List<String> = emptyList()
}
