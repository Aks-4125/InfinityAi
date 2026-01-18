package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.Button
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import io.github.alexzhirkevich.compottie.LottieAnimation
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.jetbrains.compose.resources.ExperimentalResourceApi
import infinityai.composeapp.generated.resources.Res


@OptIn(ExperimentalResourceApi::class)
@Composable
fun OllamaSetupScreen(viewModel: WizardViewModel) {
    val status by viewModel.ollamaStatus.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadMessage by viewModel.downloadMessage.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Ollama Setup", style = MaterialTheme.typography.h4)
        Spacer(Modifier.height(24.dp))

        when (status) {
            is OllamaStatus.Checking -> {
                CircularProgressIndicator()
                Text("Checking Ollama status...")
            }
            is OllamaStatus.Running -> {
                Text("✅ Ollama Service is running", color = Color.Green)
                Spacer(Modifier.height(8.dp))
                Text("✅ Model 'deepseek-r1:14b' detected ready", color = Color.Green)
                Spacer(Modifier.height(24.dp))
                Button(onClick = { viewModel.nextStep() }) {
                    Text("Next: Select Project")
                }
            }
            is OllamaStatus.NotRunning -> {
                Text("Ollama is installed but not running.")
                Spacer(Modifier.height(16.dp))
                Button(onClick = { viewModel.startOllama() }) {
                    Text("Start Ollama")
                }
            }
            is OllamaStatus.Installing -> {
                CircularProgressIndicator()
                Text("Starting Ollama...")
            }
            is OllamaStatus.NotInstalled -> {
                Text("Ollama was not found on your system.", color = Color.Red)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { 
                    try {
                        java.awt.Desktop.getDesktop().browse(java.net.URI("https://ollama.com/download"))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }) {
                    Text("Download Installer from Website")
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = { viewModel.retryCheck() }) {
                    Text("I have installed it, check again")
                }
            }
            is OllamaStatus.ModelMissing -> {
                Text("Ollama is running, but 'deepseek-r1:14b' is missing.")
                Spacer(Modifier.height(16.dp))
                Button(onClick = { viewModel.downloadModel() }) {
                    Text("Download Model (~9GB)")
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
                        LottieCompositionSpec.JsonString(animationBytes!!.decodeToString())
                    )
                    LottieAnimation(
                        composition = composition,
                        progress = { downloadProgress.toFloat() },
                        modifier = Modifier.size(200.dp)
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(50.dp))
                }
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = downloadProgress.toFloat(),
                    modifier = Modifier.width(300.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text("${(downloadProgress * 100).toInt()}%")
                Spacer(Modifier.height(4.dp))
                Text(downloadMessage, style = MaterialTheme.typography.caption)
            }
        }
    }
}
