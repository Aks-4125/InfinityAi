package com.infinityai.ui.wizard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.infinityai.backend.llamacpp.DownloadProgress
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.theme.GlassTypography
import io.github.alexzhirkevich.compottie.LottieAnimation
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import org.jetbrains.compose.resources.ExperimentalResourceApi
import infinityai.composeapp.generated.resources.Res

/**
 * Screen for downloading GGUF models.
 * Shows progress bar, speed, ETA, and checksum validation.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun ModelDownloadScreen(viewModel: WizardViewModel) {
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val selectedModelId by viewModel.selectedChatModel.collectAsState()
    val selectedModelName = viewModel.availableModels
        .find { it.id == selectedModelId }?.name ?: "Unknown Model"

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Downloading Model",
            style = GlassTypography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            selectedModelName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(48.dp))

        when (val progress = downloadProgress) {
            is DownloadProgress.Idle -> {
                // Should not happen in this screen
                Text("Initializing download...")
            }

            is DownloadProgress.Downloading -> {
                Column(
                    modifier = Modifier.width(500.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Lottie animation for download progress
                    var animationBytes by remember { mutableStateOf<ByteArray?>(null) }
                    
                    LaunchedEffect(Unit) {
                        try {
                            animationBytes = Res.readBytes("files/progress.json")
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    
                    if (animationBytes != null) {
                        val composition by rememberLottieComposition(
                            LottieCompositionSpec.JsonString(animationBytes!!.decodeToString()),
                        )
                        
                        LottieAnimation(
                            composition = composition,
                            progress = { progress.progressPercent / 100f },
                            modifier = Modifier.size(200.dp)
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${String.format("%.1f", progress.progressPercent)}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            formatBytes(progress.speedBytesPerSec) + "/s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "${formatBytes(progress.bytesDownloaded)} / ${formatBytes(progress.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )

                    // ETA calculation
                    if (progress.speedBytesPerSec > 0) {
                        val remainingBytes = progress.totalBytes - progress.bytesDownloaded
                        val etaSeconds = remainingBytes / progress.speedBytesPerSec
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "ETA: ${formatDuration(etaSeconds)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            is DownloadProgress.ValidatingChecksum -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Validating file integrity...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "This ensures the downloaded file is correct and uncorrupted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            is DownloadProgress.Completed -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = com.infinityai.ui.theme.GlassSuccess
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Download Complete!",
                        style = MaterialTheme.typography.titleLarge,
                        color = com.infinityai.ui.theme.GlassSuccess,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Model is ready to use",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(32.dp))
                    GlassButton(onClick = { viewModel.nextStep() }) {
                        Text("Continue")
                    }
                }
            }

            is DownloadProgress.Error -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Error,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Download Failed",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        progress.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )

                    AnimatedVisibility(progress.canRetry) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(32.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                GlassButton(onClick = { viewModel.retryModelDownload() }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Download, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Retry Download")
                                    }
                                }
                                OutlinedButton(onClick = { viewModel.cancelModelDownload() }) {
                                    Text("Go Back")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Helper functions
private fun formatBytes(bytes: Long): String {
    val kb = 1024L
    val mb = kb * 1024
    val gb = mb * 1024

    return when {
        bytes >= gb -> "%.2f GB".format(bytes.toDouble() / gb)
        bytes >= mb -> "%.2f MB".format(bytes.toDouble() / mb)
        bytes >= kb -> "%.2f KB".format(bytes.toDouble() / kb)
        else -> "$bytes B"
    }
}

private fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${secs}s"
        else -> "${secs}s"
    }
}
//deep dive into code, help me write new screen with sign in feature, use mvvm approach like used in code using uicreator compose VM and usecase, ui creator uses own ui library components and should use same
