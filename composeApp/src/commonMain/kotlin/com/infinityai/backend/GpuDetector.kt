package com.infinityai.backend

/**
 * GPU type detected on the current platform.
 */
enum class GpuType {
    NVIDIA,
    AMD,
    APPLE_SILICON,
    CPU_ONLY
}

/**
 * Detects the GPU type available on the current platform.
 * Implemented per-platform (desktop uses JVM process calls).
 */
expect object GpuDetector {
    fun detect(): GpuType
}
