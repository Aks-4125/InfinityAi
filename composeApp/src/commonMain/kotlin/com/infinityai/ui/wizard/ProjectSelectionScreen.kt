package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinityai.platform.FeatureDriver
import com.infinityai.platform.rememberFilePicker
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassCard
import com.infinityai.ui.component.GlassSurface
import com.infinityai.ui.component.WizardStepLayout
import com.infinityai.ui.component.GlassTextField
import androidx.compose.material3.MaterialTheme
import com.infinityai.ui.theme.GlassTypography
import com.infinityai.common.AppStrings
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.widthIn

@Composable
fun ProjectSelectionScreen(viewModel: WizardViewModel) {
    val workspaces by viewModel.workspaces.collectAsState()
    val selectedWorkspace by viewModel.selectedWorkspace.collectAsState()

    var pathInput by remember { mutableStateOf("") }
    val filePicker = rememberFilePicker()

    WizardStepLayout(
        title = AppStrings.Title.PROJECT_SELECTION,
        subtitle = AppStrings.Subtitle.PROJECT_SELECTION_DESC,
        onBack = { viewModel.previousStep() },
        onNext = { 
            if (pathInput.isNotEmpty()) {
                viewModel.openPath(pathInput)
            }
        },
        nextEnabled = pathInput.isNotEmpty(),
        nextLabel = AppStrings.Action.INDEX_AND_CONTINUE
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- Manual Entry ---
            Row(
                verticalAlignment = Alignment.CenterVertically, 
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    placeholder = AppStrings.Label.PROJECT_PATH_PLACEHOLDER,
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(Modifier.height(16.dp))
            
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (FeatureDriver.shouldEnableProjectSelection) {
                    GlassButton(
                        onClick = {
                            val path = filePicker.pickDirectory()
                            if (path != null) pathInput = path
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text(AppStrings.Action.BROWSE_DIR, style = GlassTypography.labelLarge)
                        }
                    }
                }
                
                if (FeatureDriver.shouldEnableProjectSelection && FeatureDriver.shouldEnableSingleFileSelection) {
                    Spacer(Modifier.width(16.dp))
                }

                if (FeatureDriver.shouldEnableSingleFileSelection) {
                    GlassButton(
                        onClick = {
                            val path = filePicker.pickFile()
                            if (path != null) pathInput = path
                        }
                    ) {
                       Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text(AppStrings.Action.SELECT_FILE, style = GlassTypography.labelLarge)
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            // --- Recent Projects ---
            Text(AppStrings.Message.RECENT_PROJECTS, style = GlassTypography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))

            GlassSurface(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                ) {
                    items(workspaces) { workspace ->
                         val isSelected = workspace.rootPath == pathInput
                         val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent
                         
                         Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(backgroundColor)
                                .clickable { pathInput = workspace.rootPath }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                         ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(workspace.name, style = GlassTypography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text(workspace.rootPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            }
                            if (isSelected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                         }
                    }
                }
            }
        }
    }
}
