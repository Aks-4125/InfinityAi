package com.infinityai.observability

/**
 * Security guardrails for context injection.
 * Prevents sensitive files from being included in prompts sent to cloud backends.
 */
class SecurityGuard(
    /** Whether secure mode is enabled (filters sensitive content). */
    var secureMode: Boolean = true
) {
    /** File patterns to always exclude from context. */
    private val excludedPatterns = mutableListOf(
        ".env",
        ".env.local",
        ".env.production",
        "credentials",
        "secrets",
        "private_key",
        "id_rsa",
        ".pem",
        ".key",
        ".p12",
        ".keystore",
        "service_account",
        "google-services.json",
        "local.properties"
    )

    /** Regex patterns for PII detection. */
    private val piiPatterns = listOf(
        Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"),         // Email
        Regex("\\b\\d{3}[-.]?\\d{3}[-.]?\\d{4}\\b"),                        // Phone (US)
        Regex("\\b\\d{3}[-]?\\d{2}[-]?\\d{4}\\b"),                           // SSN-like
        Regex("(ghp_|github_pat_|gho_|ghs_|ghr_)[a-zA-Z0-9_]{30,}"),         // GitHub tokens
        Regex("(sk-|pk-)[a-zA-Z0-9]{20,}"),                                   // API keys
        Regex("(AKIA|AGPA|AIDA|AROA|AIPA|ANPA|ANVA|ASIA)[A-Z0-9]{16}")       // AWS keys
    )

    /**
     * Check if a file should be excluded from context injection.
     */
    fun shouldExclude(filePath: String): Boolean {
        if (!secureMode) return false
        val normalized = filePath.replace("\\", "/").lowercase()
        return excludedPatterns.any { pattern ->
            normalized.contains(pattern.lowercase())
        }
    }

    /**
     * Scan text for potential PII/secrets and return redacted version.
     * Only active in secure mode.
     */
    fun sanitize(text: String): String {
        if (!secureMode) return text
        var result = text
        for (pattern in piiPatterns) {
            result = pattern.replace(result, "[REDACTED]")
        }
        return result
    }

    /**
     * Add custom file exclusion patterns.
     */
    fun addExclusionPatterns(patterns: List<String>) {
        excludedPatterns.addAll(patterns)
    }

    /**
     * Check if text contains potential secrets.
     */
    fun containsSensitiveContent(text: String): Boolean {
        return piiPatterns.any { it.containsMatchIn(text) }
    }
}
