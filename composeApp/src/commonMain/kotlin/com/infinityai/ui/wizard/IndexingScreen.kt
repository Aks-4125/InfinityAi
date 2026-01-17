package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Button
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun IndexingScreen(viewModel: WizardViewModel) {
    val state by viewModel.indexingState.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Indexing Project", style = MaterialTheme.typography.h4)
        Spacer(Modifier.height(32.dp))

        when (val s = state) {
            is WizardViewModel.IndexingUiState.Idle -> {
                Text("Preparing to index...")
                LinearProgressIndicator()
            }
            is WizardViewModel.IndexingUiState.Progress -> {
                val filename = s.currentFile.replace("\\", "/").split("/").last()
                Text("Processing: $filename")
                Spacer(Modifier.height(8.dp))
                if (s.total > 0) {
                    val progress = s.indexed.toFloat() / s.total.toFloat()
                    LinearProgressIndicator(progress = progress)
                    Spacer(Modifier.height(8.dp))
                    Text("${s.indexed} / ${s.total} files")
                } else {
                    LinearProgressIndicator()
                }
            }
            is WizardViewModel.IndexingUiState.Completed -> {
                Text("Indexing Complete!", color = Color.Green, style = MaterialTheme.typography.h5)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { 
                    viewModel.navigateToChat()
                }) {
                    Text("Start Querying")
                }
            }
            is WizardViewModel.IndexingUiState.Error -> {
                Text("Error: ${s.message}", color = Color.Red)
                Button(onClick = { /* Retry? */ }) {
                    Text("Retry")
                }
            }
        }
    }
}
