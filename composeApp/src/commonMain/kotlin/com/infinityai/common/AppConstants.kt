package com.infinityai.common

object AppConstants {
    const val OLLAMA_PORT = 11434
    const val OLLAMA_BASE_URL = "http://localhost:$OLLAMA_PORT"
    
    const val MIN_DISK_SPACE_BYTES = 10L * 1024 * 1024 * 1024 // 10 GB
    
    // File Extensions & Categories
    object FileExtensions {
        val KOTLIN = setOf("kt", "kts")
        val JAVA = setOf("java")
        val ANDROID = setOf("xml", "gradle")
        val IOS = setOf("swift", "m", "h", "plist")
        val PYTHON = setOf("py", "ipynb")
        val WEB = setOf("js", "ts", "html", "css", "jsx", "tsx")
        val CROSS_PLATFORM = setOf("dart", "yaml") // Flutter
        val NATIVE = setOf("c", "cpp", "h")
        val CONFIG = setOf("json", "toml", "properties", "conf", "yaml", "yml")
        
        // Combined set for indexing and hive mind
        val ALL_INDEXABLE = KOTLIN + JAVA /*+ ANDROID*/ + IOS + PYTHON /*+ WEB*/ + CROSS_PLATFORM /*+ NATIVE*/ /*+ CONFIG*/
    }

    // Timeouts
    const val TIMEOUT_CONNECT = 30000L // 30s
    const val TIMEOUT_GENERATE_RETRY_BASE = 30000L
}
