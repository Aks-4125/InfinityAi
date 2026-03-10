package com.infinityai.backend

/**
 * Desktop (JVM) implementation of GPU detection.
 *
 * - Windows NVIDIA: checks for nvidia-smi.exe
 * - Windows AMD: checks for ROCm (rocminfo.exe or HIP runtime)
 * - macOS: always reports APPLE_SILICON (Metal) for modern Macs
 * - Fallback: CPU_ONLY
 */
actual object GpuDetector {

    actual fun detect(): GpuType {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("mac") -> GpuType.APPLE_SILICON
            os.contains("win") -> detectWindows()
            os.contains("nux") || os.contains("nix") -> detectLinux()
            else -> GpuType.CPU_ONLY
        }
    }

    private fun detectWindows(): GpuType {
        // Check NVIDIA first (most common discrete GPU)
        if (isCommandAvailable("nvidia-smi")) {
            return GpuType.NVIDIA
        }

        // Check known nvidia-smi paths
        val nvidiaPaths = listOf(
            "C:\\Windows\\System32\\nvidia-smi.exe",
            "C:\\Program Files\\NVIDIA Corporation\\NVSMI\\nvidia-smi.exe"
        )
        if (nvidiaPaths.any { java.io.File(it).exists() }) {
            return GpuType.NVIDIA
        }

        // Check AMD ROCm
        if (isCommandAvailable("rocminfo") || isCommandAvailable("hipinfo")) {
            return GpuType.AMD
        }

        return GpuType.CPU_ONLY
    }

    private fun detectLinux(): GpuType {
        if (isCommandAvailable("nvidia-smi")) return GpuType.NVIDIA
        if (isCommandAvailable("rocminfo")) return GpuType.AMD
        return GpuType.CPU_ONLY
    }

    private fun isCommandAvailable(command: String): Boolean {
        return try {
            val checkCmd = if (System.getProperty("os.name").lowercase().contains("win")) {
                listOf("where", command)
            } else {
                listOf("which", command)
            }
            val pb = ProcessBuilder(checkCmd)
            pb.redirectErrorStream(true)
            val process = pb.start()
            process.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }
}
