package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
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
import com.infinityai.ui.theme.GlassTypography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import infinityai.composeapp.generated.resources.Res
import io.github.alexzhirkevich.compottie.LottieAnimation
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.jetbrains.compose.resources.ExperimentalResourceApi

@OptIn(ExperimentalResourceApi::class)
@Composable
fun OllamaSetupScreen(viewModel: WizardViewModel) {
    val status by viewModel.ollamaStatus.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadMessage by viewModel.downloadMessage.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Ollama Setup", style = GlassTypography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(24.dp))

        when (status) {
            is OllamaStatus.Checking -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Checking Ollama status...", color = MaterialTheme.colorScheme.onSurface)
            }
            is OllamaStatus.Running -> {
                Text("✅ Ollama Service is running", color = com.infinityai.ui.theme.GlassSuccess)
                Spacer(Modifier.height(8.dp))
                Text("✅ Model 'deepseek-r1:14b' detected ready", color = com.infinityai.ui.theme.GlassSuccess)
                Spacer(Modifier.height(24.dp))
                GlassButton(onClick = { viewModel.nextStep() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Next: Select Project", style = GlassTypography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            is OllamaStatus.NotRunning -> {
                Text("Ollama is installed but not running.", color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(16.dp))
                GlassButton(onClick = { viewModel.startOllama() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(8.dp))
                        Text("Start Ollama", style = GlassTypography.labelLarge)
                    }
                }
            }
            is OllamaStatus.Installing -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Starting Ollama...", color = MaterialTheme.colorScheme.onSurface)
            }
            is OllamaStatus.NotInstalled -> {
                Text("Ollama was not found on your system.", color = Color.Red)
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
                        Text("Download Installer", style = GlassTypography.labelLarge)
                    }
                }
                Spacer(Modifier.height(16.dp))
                GlassButton(onClick = { viewModel.retryCheck() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(8.dp))
                        Text("Check Again", style = GlassTypography.labelLarge)
                    }
                }
            }
            is OllamaStatus.ModelMissing -> {
                Text("Ollama is running, but 'deepseek-r1:14b' is missing.", color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(16.dp))
                GlassButton(onClick = { viewModel.downloadModel() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(8.dp))
                        Text("Download Model (~9GB)", style = GlassTypography.labelLarge)
                    }
                }
            }
            is OllamaStatus.DownloadingModel -> {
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
                        progress = { downloadProgress.toFloat() },
                        modifier = Modifier.size(200.dp),
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(50.dp))
                }
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = downloadProgress.toFloat(),
                    modifier = Modifier.width(300.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("${(downloadProgress * 100).toInt()}%")
                Spacer(Modifier.height(4.dp))
                Text(downloadMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
