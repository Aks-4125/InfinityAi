package com.infinityai.ui.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassSurface
import com.infinityai.ui.component.WizardStepLayout
import com.infinityai.ui.theme.GlassTypography

private val SAMPLE_CONFIG = """
# InfinityAI Configuration
# Place this file at: <your-project>/.ai/config.yaml

# Backend options: github-models | ollama
backend: github-models

github_token: ghp_YOUR_GITHUB_PAT_TOKEN_HERE

# Model options: gpt-4.1 | gpt-4o | gpt-4o-mini
cloud_model: gpt-4.1

# Optional settings
context_window: 32768
secure_mode: true
""".trimIndent()

@Composable
fun GitHubTokenSetupScreen(viewModel: WizardViewModel) {
    val clipboardManager = LocalClipboardManager.current

    WizardStepLayout(
        title = "GitHub Models Setup",
        subtitle = "Create a config file in your project to use cloud AI models.",
        onBack = { viewModel.previousStep() },
        onNext = { viewModel.nextStep() },
        nextEnabled = true,
        nextLabel = "Continue to Project Selection"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Step 1 — Instructions
            Text(
                "How to set up",
                style = GlassTypography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))

            InstructionStep(
                number = "1",
                text = "Generate a GitHub Personal Access Token (PAT) from"
            )
            Text(
                "github.com → Settings → Developer settings → Personal access tokens",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 36.dp)
            )
            Spacer(Modifier.height(8.dp))

            InstructionStep(
                number = "2",
                text = "Create a folder named .ai in your project root."
            )
            Spacer(Modifier.height(8.dp))

            InstructionStep(
                number = "3",
                text = "Create a file named config.yaml inside the .ai folder with the content below."
            )

            Spacer(Modifier.height(24.dp))

            // Sample config.yaml
            Text(
                "Sample config.yaml",
                style = GlassTypography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            GlassSurface(
                modifier = Modifier.fillMaxWidth(0.75f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header bar with copy button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.3f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "config.yaml",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        GlassButton(onClick = {
                            clipboardManager.setText(AnnotatedString(SAMPLE_CONFIG))
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Copy",
                                    modifier = Modifier.height(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // Code block
                    SelectionContainer {
                        Text(
                            text = SAMPLE_CONFIG,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // File path hint
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(0.75f)
            ) {
                Icon(
                    Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.height(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Place at:  your-project/.ai/config.yaml",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "Available models: gpt-4.1, gpt-4o, gpt-4o-mini",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun InstructionStep(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(0.75f),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        )
    }
}

/** Token validation states for UI display (kept for ViewModel compatibility). */
enum class TokenValidationState {
    Empty,
    Invalid,
    Valid
}
