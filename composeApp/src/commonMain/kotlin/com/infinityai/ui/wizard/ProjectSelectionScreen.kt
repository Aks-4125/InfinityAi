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
import com.infinityai.ui.component.GlassCard
import com.infinityai.ui.component.GlassTextField
import androidx.compose.material3.MaterialTheme
import com.infinityai.ui.theme.GlassTypography

@Composable
fun ProjectSelectionScreen(viewModel: WizardViewModel)  {
    var selectedPath by remember { mutableStateOf("") }
    val filePicker = rememberFilePicker()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Select Project", style = GlassTypography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(24.dp))

        Text("Choose the root folder of your codebase.", style = GlassTypography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(16.dp))

        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassTextField(
                    value = selectedPath,
                    onValueChange = { selectedPath = it },
                    placeholder = "Project Path",
                    modifier = Modifier.width(400.dp),
                )
                Spacer(Modifier.width(16.dp))
                if (FeatureDriver.shouldEnableProjectSelection) {
                    GlassButton(
                        onClick = {
                            val path = filePicker.pickDirectory()
                            if (path != null) {
                                selectedPath = path
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text("Browse Dir", style = GlassTypography.labelLarge)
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
                            if (path != null) {
                                selectedPath = path
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text("Select File", style = GlassTypography.labelLarge)
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            GlassButton(
                onClick = {
                    viewModel.openPath(selectedPath)
                },
                enabled = selectedPath.isNotEmpty(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(8.dp))
                    Text("Open", style = GlassTypography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
