package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import com.infinityai.common.AppStrings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.infinityai.ui.component.GlassButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun IndexingScreen(viewModel: WizardViewModel) {
    val state by viewModel.indexingState.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(AppStrings.Title.INDEXING_PROJECT, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(32.dp))

        when (val s = state) {
            is WizardViewModel.IndexingUiState.Idle -> {
                Text(AppStrings.Message.INDEXING_PREPARING, color = MaterialTheme.colorScheme.onBackground)
                LinearProgressIndicator()
            }
            is WizardViewModel.IndexingUiState.Progress -> {
                if (s.total > 0 && s.indexed >= s.total) {
                    // Post-embedding phase (keyword index, knowledge graph, etc.)
                    Text(s.currentFile, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "All ${s.total} files embedded. Finalizing…",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (s.total > 0) {
                    val filename = s.currentFile.replace("\\", "/").split("/").last()
                    Text(AppStrings.Label.processingFile(filename), color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(8.dp))
                    val progress = s.indexed.toFloat() / s.total.toFloat()
                    LinearProgressIndicator(progress = progress)
                    Spacer(Modifier.height(8.dp))
                    Text(AppStrings.Label.indexedFiles(s.indexed, s.total), color = MaterialTheme.colorScheme.onBackground)
                } else {
                    Text(s.currentFile.ifBlank { AppStrings.Message.INDEXING_PREPARING }, color = MaterialTheme.colorScheme.onBackground)
                    LinearProgressIndicator()
                }
            }
            is WizardViewModel.IndexingUiState.Finalizing -> {
                Text(s.message, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text("Almost there…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
            }
            is WizardViewModel.IndexingUiState.Completed -> {
                Text(AppStrings.Message.INDEXING_COMPLETE, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                GlassButton(onClick = {
                    viewModel.navigateToChat()
                }) {
                    Text(AppStrings.Action.START_QUERYING)
                }
            }
            is WizardViewModel.IndexingUiState.Error -> {
                Text("Error: ${s.message}", color = MaterialTheme.colorScheme.error)
                GlassButton(onClick = { /* Retry? */ }) {
                    Text(AppStrings.Action.RETRY)
                }
            }
        }
    }
}
