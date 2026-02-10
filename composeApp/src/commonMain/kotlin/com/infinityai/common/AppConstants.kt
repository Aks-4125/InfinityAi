package com.infinityai.common

object AppConstants {
    const val OLLAMA_PORT = 11434
    const val OLLAMA_BASE_URL = "http://localhost:$OLLAMA_PORT"
    
    const val MIN_DISK_SPACE_BYTES = 10L * 1024 * 1024 * 1024 // 10 GB
    
    // Extensions
    val INDEXABLE_EXTENSIONS = setOf(
        "kt", "java", "swift", "m", "h", "c", "cpp", "py", "js", "ts", "go", "rs", "rb", "php", "cs", "scala", "clj", "ex", "exs"
    )
    
    // Timeouts
    const val TIMEOUT_CONNECT = 30000L // 30s
    const val TIMEOUT_SOCKET_WARMUP = 240000L // 4 mins
    const val TIMEOUT_GENERATE_RETRY_BASE = 30000L
}
