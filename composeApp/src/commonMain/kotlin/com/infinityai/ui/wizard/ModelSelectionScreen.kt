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
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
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
import com.infinityai.ui.component.GlassSurface
import com.infinityai.ui.theme.GlassTypography
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import org.jetbrains.compose.resources.*
import infinityai.composeapp.generated.resources.Res
import com.infinityai.common.AppStrings
import com.infinityai.ui.component.GlassRichDropdown
import com.infinityai.ui.component.GlassTextField
import com.infinityai.ui.component.WizardStepLayout

                                                                                                                                                    @OptIn(ExperimentalResourceApi::class)

@Composable
fun ModelSelectionScreen(viewModel: WizardViewModel) {
    val availableModels = viewModel.availableModels
    val selectedModelId by viewModel.selectedChatModel.collectAsState()
    val ollamaStatus by viewModel.ollamaStatus.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadMessage by viewModel.downloadMessage.collectAsState()
    val isCloudBackend = viewModel.appConfig.activeBackend == com.infinityai.config.BackendType.GITHUB_MODELS

    WizardStepLayout(
        title = if (isCloudBackend) "Local Embeddings Setup" else AppStrings.Title.MODEL_SELECTION,
        subtitle = if (isCloudBackend) 
            "GitHub Models require a small local embedding engine (qwen3-embedding) for private local context indexing." 
        else AppStrings.Subtitle.MODEL_SELECTION_DESC,
        onBack = { viewModel.previousStep() },
        onNext = { viewModel.nextStep() },
        nextEnabled = ollamaStatus is OllamaStatus.Running,
        nextLabel = AppStrings.Action.PROCEED_PROJECT_SELECTION
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Model Selection Dropdown (Only show for Local AI)
            if (!isCloudBackend) {
                val selectedModel = availableModels.find { it.id == selectedModelId } ?: availableModels.firstOption()

                GlassRichDropdown(
                    items = availableModels,
                    selectedItem = selectedModel,
                    onItemSelected = { viewModel.setChatModel(it.id) },
                    trigger = { selected, isExpanded ->
                         Box {
                             ModelOptionCard(
                                model = selected,
                                isSelected = false, 
                                onSelect = {}, 
                                enabled = true,
                                interactive = false
                            )
                            
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 16.dp, end = 16.dp) 
                            )
                         }
                     },
                    itemContent = { item, isSelected ->
                         ModelOptionCard(
                            model = item,
                            isSelected = isSelected,
                            onSelect = {}, // Click handled by DropdownMenuItem
                            enabled = ollamaStatus !is OllamaStatus.DownloadingModel && ollamaStatus !is OllamaStatus.Installing,
                            interactive = false // Disable internal click to let DropdownMenuItem handle it
                        )
                    },
                    modifier = Modifier.width(600.dp),
                    menuWidth = 600.dp
                )

                Spacer(Modifier.height(32.dp))
            } else {
                // Cloud Provider Info UI
                GlassSurface(
                    modifier = Modifier.width(600.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info, 
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                "Local Privacy Guaranteed", 
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Your local file context remains fully private during semantic search. Only the specific snippets retrieved for context will ever be sent to GitHub Models during conversations.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }

            // Action Area
            when (ollamaStatus) {
                is OllamaStatus.DownloadingModel -> {
                    val downloadFilename by viewModel.downloadFilename.collectAsState()
                    val downloadLocation by viewModel.downloadLocation.collectAsState()

                    com.infinityai.ui.component.DownloadProgressCard(
                        progress = downloadProgress.toFloat(),
                        message = downloadMessage.ifBlank { AppStrings.Label.DOWNLOADING_MODELS },
                        filename = downloadFilename,
                        downloadPath = downloadLocation,
                        cancelButton = if (downloadProgress > 0.0 && downloadProgress < 1.0) {
                            {
                                GlassButton(onClick = { viewModel.cancelModelDownload() }) {
                                    Text("Cancel Download", style = com.infinityai.ui.theme.GlassTypography.labelLarge, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        } else null
                    )
                }
                is OllamaStatus.Running -> {
                    // Download Complete / Ready
                    // Content is cleaner now, Button is handled by WizardStepLayout
                    Text(
                        AppStrings.Label.MODEL_READY,
                        color = com.infinityai.ui.theme.GlassSuccess,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                is OllamaStatus.ModelMissing, OllamaStatus.Checking, OllamaStatus.NotRunning, OllamaStatus.NotInstalled -> {
                    // Ready to Download
                    // We need a specific action button here for "Download" which is distinct from "Next"
                    // Or we can override the "Next" behavior? 
                    // Better to keep "Download" as a content action, and "Next" disabled until ready.
                    GlassButton(
                        onClick = { viewModel.downloadModel() },
                        modifier = Modifier.width(250.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(AppStrings.Action.DOWNLOAD_AND_CONTINUE)
                        }
                    }
                }
                else -> {}
            }
        }
    }
}

private fun <E> List<E>.firstOption(): E = this.first()

@Composable
fun ModelOptionCard(
    model: ModelOption,
    isSelected: Boolean,
    onSelect: () -> Unit,
    enabled: Boolean,
    interactive: Boolean = true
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
            .let {
                if (interactive) {
                    it.clickable(enabled = enabled, onClick = onSelect)
                } else {
                    it
                }
            }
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
                    AppStrings.Label.license(model.licenseName),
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
