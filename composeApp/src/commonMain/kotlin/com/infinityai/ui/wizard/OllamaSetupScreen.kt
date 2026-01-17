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
import androidx.compose.ui.unit.dp

@Composable
fun OllamaSetupScreen(viewModel: WizardViewModel) {
    val status by viewModel.ollamaStatus.collectAsState()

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
                CircularProgressIndicator()
                Text("Downloading deepseek-r1:14b... This may take a while.")
            }
        }
    }
}
