package com.infinityai.ui.wizard

data class ModelOption(
    val id: String,
    val name: String,
    val description: String,
    val size: String,
    val recommendedFor: String,
    val licenseName: String,
    val licenseDescription: String,
    val requiredRamGb: Int,
    val contextSize: Int,
    val isDownloaded: Boolean
)

