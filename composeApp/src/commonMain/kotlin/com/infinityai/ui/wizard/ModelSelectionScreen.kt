                                                                                                                                                    package com.infinityai.ui.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.theme.GlassTypography
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import org.jetbrains.compose.resources.*
import infinityai.composeapp.generated.resources.Res

@OptIn(ExperimentalResourceApi::class)
@Composable
fun ModelSelectionScreen(viewModel: WizardViewModel) {
    val availableModels = viewModel.availableModels
    val selectedModelId by viewModel.selectedChatModel.collectAsState()
    val ollamaStatus by viewModel.ollamaStatus.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadMessage by viewModel.downloadMessage.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Select Local AI Model",
            style = GlassTypography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Choose a model to run fully offline on your machine.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )

        Spacer(Modifier.height(32.dp))

        // Model List
        Column(
            modifier = Modifier.width(600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            availableModels.forEach { model ->
                ModelOptionCard(
                    model = model,
                    isSelected = model.id == selectedModelId,
                    onSelect = { viewModel.setChatModel(model.id) },
                    enabled = ollamaStatus !is OllamaStatus.DownloadingModel && ollamaStatus !is OllamaStatus.Installing
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        // Action Area
        when (ollamaStatus) {
            is OllamaStatus.DownloadingModel -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Downloading models... Please wait.", color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(16.dp))
                    
                    var jsonString by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
                    
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        try {
                            // Using string path API
                            val bytes = Res.readBytes("files/progress.json")
                            jsonString = bytes.decodeToString()
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    if (jsonString != null) {
                        val composition by rememberLottieComposition(
                            LottieCompositionSpec.JsonString(jsonString!!)
                        )

                        Image(
                            painter = rememberLottiePainter(
                                composition = composition,
                                progress = downloadProgress.toFloat(), 
                            ),
                            contentDescription = "Download Progress",
                            modifier = Modifier.size(200.dp)
                        )
                    } else {
                         CircularProgressIndicator()
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        downloadMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface 
                    )
                }
            }
            is OllamaStatus.Running -> {
                // Download Complete / Ready
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "✅ Model Ready!",
                        color = com.infinityai.ui.theme.GlassSuccess,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    GlassButton(onClick = { viewModel.nextStep() }) {
                        Text("Proceed to Project Selection")
                    }
                }
            }
            is OllamaStatus.ModelMissing, OllamaStatus.Checking, OllamaStatus.NotRunning, OllamaStatus.NotInstalled -> {
                // Ready to Download
                GlassButton(
                    onClick = { viewModel.downloadModel() },
                    modifier = Modifier.width(250.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Download & Continue")
                    }
                }
            }
            else -> {}
        }
    }
}

@Composable
fun ModelOptionCard(
    model: ModelOption,
    isSelected: Boolean,
    onSelect: () -> Unit,
    enabled: Boolean
) {
    val backgroundColor = if (isSelected) 
        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) 
    else 
        MaterialTheme.colorScheme.surface.copy(alpha = 0.1f)
    
    val borderColor = if (isSelected) 
        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    else 
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .clickable(enabled = enabled, onClick = onSelect)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Radio Button
        Icon(
            imageVector = if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.size(24.dp)
        )
        
        Spacer(Modifier.width(16.dp))
        
        // Content
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    model.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    model.size,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                model.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Info, 
                    contentDescription = null, 
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    model.recommendedFor,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "License: ${model.licenseName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}
