package com.infinityai.backend.llamacpp

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Manages llama.cpp binary extraction and platform detection.
 * 
 * Responsibilities:
 * - Detect OS and architecture
 * - Extract bundled binaries from resources
 * - Set executable permissions
 * - Return correct binary path for current platform
 */
class LlamaCppBinaryManager {
    
    private val platform: Platform = detectPlatform()
    private val binaryDir: File = File(System.getProperty("java.io.tmpdir"), "infinityai-llama-binaries")
    
    init {
        if (!binaryDir.exists()) {
            binaryDir.mkdirs()
        }
    }
    
    /**
     * Get the path to the llama.cpp binary for the current platform.
     * Extracts from resources if not already extracted.
     * 
     * @return Absolute path to llama-cli binary
     * @throws UnsupportedOperationException if platform not supported
     */
    fun getBinaryPath(): String {
        val binaryName = "llama-cli" + if (platform == Platform.WINDOWS) ".exe" else ""
        val targetFile = File(binaryDir, binaryName)
        
        // Extract if not already present
        if (!targetFile.exists()) {
            extractBinary(binaryName, targetFile)
            
            // Also extract DLL dependencies for Windows
            if (platform == Platform.WINDOWS) {
                extractWindowsDependencies()
            }
        }
        
        // Set executable permission on Unix-like systems
        if (platform != Platform.WINDOWS) {
            targetFile.setExecutable(true, false)
        }
        
        return targetFile.absolutePath
    }
    
    /**
     * Get the path to the llama-server binary for the current platform.
     * Extracts from resources if not already extracted.
     * 
     * @return Absolute path to llama-server binary
     */
    fun getServerBinaryPath(): String {
        val binaryName = "llama-server" + if (platform == Platform.WINDOWS) ".exe" else ""
        val targetFile = File(binaryDir, binaryName)
        
        // Extract if not already present
        if (!targetFile.exists()) {
            extractBinary(binaryName, targetFile)
        }
        
        // Set executable permission on Unix-like systems
        if (platform != Platform.WINDOWS) {
            targetFile.setExecutable(true, false)
        }
        
        return targetFile.absolutePath
    }
    
    /**
     * Detect the current platform and architecture.
     */
    private fun detectPlatform(): Platform {
        val osName = System.getProperty("os.name").lowercase()
        val osArch = System.getProperty("os.arch").lowercase()
        
        return when {
            osName.contains("win") -> Platform.WINDOWS
            osName.contains("mac") -> {
                when {
                    osArch.contains("aarch64") || osArch.contains("arm") -> Platform.MACOS_ARM
                    else -> Platform.MACOS_INTEL
                }
            }
            else -> throw UnsupportedOperationException("Unsupported OS: $osName")
        }
    }
    
    /**
     * Get the resource path for the binary.
     */
    private fun getResourcePath(binaryName: String): String {
        return when (platform) {
            Platform.WINDOWS -> "/binaries/windows/$binaryName"
            Platform.MACOS_ARM -> "/binaries/macos-arm/$binaryName"
            Platform.MACOS_INTEL -> "/binaries/macos-intel/$binaryName"
        }
    }
    
    /**
     * Extract binary from resources to target file.
     */
    private fun extractBinary(binaryName: String, targetFile: File) {
        val resourcePath = getResourcePath(binaryName)
        val resourceStream = this::class.java.getResourceAsStream(resourcePath)
            ?: throw IllegalStateException(
                "llama.cpp binary not found in resources: $resourcePath\n" +
                "Platform: $platform\n" +
                "Please ensure binaries are placed in:\n" +
                "  Windows: composeApp/src/desktopMain/resources/binaries/windows/\n" +
                "  macOS ARM: composeApp/src/desktopMain/resources/binaries/macos-arm/\n" +
                "  macOS Intel: composeApp/src/desktopMain/resources/binaries/macos-intel/"
            )
        
        resourceStream.use { input ->
            Files.copy(input, targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        
        println("LlamaCppBinaryManager: Extracted $binaryName to ${targetFile.absolutePath}")
    }
    
    /**
     * Extract all Windows DLL dependencies.
     */
    private fun extractWindowsDependencies() {
        val dllNames = listOf(
            "ggml.dll", "ggml-base.dll", "ggml-rpc.dll", "llama.dll", "mtmd.dll",
            "libomp140.x86_64.dll",
            "ggml-cpu-x64.dll", "ggml-cpu-sse42.dll", "ggml-cpu-haswell.dll",
            "ggml-cpu-alderlake.dll", "ggml-cpu-cannonlake.dll", "ggml-cpu-cascadelake.dll",
            "ggml-cpu-cooperlake.dll", "ggml-cpu-icelake.dll", "ggml-cpu-ivybridge.dll",
            "ggml-cpu-piledriver.dll", "ggml-cpu-sandybridge.dll", "ggml-cpu-sapphirerapids.dll",
            "ggml-cpu-skylakex.dll", "ggml-cpu-zen4.dll"
        )
        
        for (dllName in dllNames) {
            val targetFile = File(binaryDir, dllName)
            if (!targetFile.exists()) {
                try {
                    extractBinary(dllName, targetFile)
                    println("LlamaCppBinaryManager: Extracted $dllName")
                } catch (e: Exception) {
                    // Some DLLs might not exist, that's okay
                    println("LlamaCppBinaryManager: Skipping $dllName (not found)")
                }
            }
        }
    }
    
    /**
     * Validate binary checksum (optional, can be extended for security).
     */
    fun validateChecksum(file: File, expectedChecksum: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        val fileBytes = file.readBytes()
        val hash = digest.digest(fileBytes)
        val actualChecksum = hash.joinToString("") { "%02x".format(it) }
        return actualChecksum.equals(expectedChecksum, ignoreCase = true)
    }
    
    /**
     * Get platform information for debugging.
     */
    fun getPlatformInfo(): String {
        return "Platform: $platform, Binary: llama-cli${if (platform == Platform.WINDOWS) ".exe" else ""}, Server: llama-server${if (platform == Platform.WINDOWS) ".exe" else ""}"
    }
    
    enum class Platform {
        WINDOWS,
        MACOS_ARM,
        MACOS_INTEL
    }
}
