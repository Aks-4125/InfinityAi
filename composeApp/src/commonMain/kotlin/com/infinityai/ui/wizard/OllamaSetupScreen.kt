package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.WizardStepLayout
import com.infinityai.ui.theme.GlassTypography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.ExperimentalResourceApi
import com.infinityai.common.AppStrings

@OptIn(ExperimentalResourceApi::class)
@Composable
fun OllamaSetupScreen(viewModel: WizardViewModel) {
    val status by viewModel.ollamaStatus.collectAsState()
    val isCloudBackend = viewModel.appConfig.activeBackend == com.infinityai.config.BackendType.GITHUB_MODELS

    WizardStepLayout(
        title = if (isCloudBackend) "Local Embeddings Setup" else AppStrings.Title.SETUP_OLLAMA,
        subtitle = if (isCloudBackend) 
            "GitHub Models require a local embedding engine for private codebase indexing." 
        else "Ensure the Ollama service is running.",
        onBack = { viewModel.previousStep() },
        onNext = { viewModel.nextStep() },
        nextEnabled = status is OllamaStatus.Running || (!isCloudBackend && status is OllamaStatus.ModelMissing),
        nextLabel = if (isCloudBackend) "Next: Select Project" else AppStrings.Action.NEXT_SELECT_MODEL
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (status) {
                is OllamaStatus.Checking -> {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(AppStrings.Message.OLLAMA_CHECKING, color = MaterialTheme.colorScheme.onSurface)
                }
                is OllamaStatus.Running -> {
                    Text(AppStrings.Message.OLLAMA_IS_RUNNING, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text("Service is ready. Click Next to proceed.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                is OllamaStatus.NotRunning -> {
                    Text(AppStrings.Message.OLLAMA_INSTALLED_NOT_RUNNING, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(16.dp))
                    GlassButton(onClick = { viewModel.startOllama() }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text(AppStrings.Action.START_OLLAMA, style = GlassTypography.labelLarge)
                        }
                    }
                }
                is OllamaStatus.Installing, is OllamaStatus.DownloadingModel -> {
                    // Show download/launch progress (works for both Ollama install and model download)
                    val downloadProgress by viewModel.downloadProgress.collectAsState()
                    val downloadMessage by viewModel.downloadMessage.collectAsState()
                    val downloadFilename by viewModel.downloadFilename.collectAsState()
                    val downloadLocation by viewModel.downloadLocation.collectAsState()

                    com.infinityai.ui.component.DownloadProgressCard(
                        progress = downloadProgress.toFloat(),
                        message = downloadMessage.ifBlank { AppStrings.Message.OLLAMA_STARTING },
                        filename = downloadFilename,
                        downloadPath = downloadLocation,
                        cancelButton = if (downloadProgress > 0.0 && downloadProgress < 1.0) {
                            {
                                GlassButton(onClick = { 
                                    if (status is OllamaStatus.DownloadingModel) viewModel.cancelModelDownload()
                                    else viewModel.cancelOllamaDownload() 
                                }) {
                                    Text("Cancel Download", style = GlassTypography.labelLarge, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        } else null
                    )
                }
                is OllamaStatus.ModelMissing -> {
                    if (isCloudBackend) {
                        // Cloud AI: Ollama is running but embedding model is missing
                        Text(
                            "Embedding Model Required",
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Ollama is running. A small local embedding model is needed to privately index your codebase. " +
                            "Only retrieved context snippets are sent to GitHub Models during conversations.",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassButton(onClick = { viewModel.downloadModel() }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                Text("Download Embeddings Engine", style = GlassTypography.labelLarge)
                            }
                        }
                    } else {
                        // Local AI: models missing, user proceeds to ModelSelection screen
                        Text("Ollama is running.", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text("Click Next to select and download models.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    }
                }
                is OllamaStatus.NotInstalled -> {
                    val lastError by viewModel.lastSetupError.collectAsState()

                    if (com.infinityai.platform.FeatureDriver.shouldUseBundledOllama) {
                        // Bundled mode: auto-download
                        Text(
                            "Ollama engine not found. Click below to auto-download and set up.",
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassButton(onClick = { viewModel.startOllama() }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                Text("Auto-Setup Ollama", style = GlassTypography.labelLarge)
                            }
                        }
                    } else {
                        // Legacy: open browser to download
                        Text(AppStrings.Message.OLLAMA_NOT_FOUND_SYSTEM, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        GlassButton(onClick = {
                            try {
                                java.awt.Desktop.getDesktop().browse(java.net.URI("https://ollama.com/download"))
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                Text(AppStrings.Action.DOWNLOAD_INSTALLER, style = GlassTypography.labelLarge)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    GlassButton(onClick = { viewModel.retryCheck() }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text(AppStrings.Action.CHECK_AGAIN, style = GlassTypography.labelLarge)
                        }
                    }

                    // Show last setup error if available
                    if (lastError.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            lastError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                else -> {
                    Text("Status: $status", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            }
        }
    }
}
