import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.infinityai.ui.theme.GlassTheme
import com.infinityai.ui.wizard.ChatScreen
import com.infinityai.ui.wizard.GitHubTokenSetupScreen
import com.infinityai.ui.wizard.IndexingScreen
import com.infinityai.ui.wizard.ModelSelectionScreen
import com.infinityai.ui.wizard.OllamaSetupScreen
import com.infinityai.ui.wizard.ProjectSelectionScreen
import com.infinityai.ui.wizard.ProviderSelectionScreen
import com.infinityai.ui.wizard.WelcomeScreen
import com.infinityai.ui.wizard.WizardStep
import com.infinityai.ui.wizard.WizardViewModel

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect

@Composable
fun App(
    viewModel: WizardViewModel = androidx.compose.runtime.remember { WizardViewModel() },
    enableTransparentWindow: Boolean = false
) {
    val currentStep by viewModel.currentStep.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentLanguage by viewModel.currentLanguage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.uiMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    androidx.compose.runtime.key(currentLanguage) {
        // Theme is now provided by the platform entry point (DesktopApp / MainActivity)

            // Glass applications typically use a dark, rich background
            // We use the LiquidBackground for the immersive effect
            com.infinityai.ui.component.LiquidBackground(enableTransparentBackground = enableTransparentWindow) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Main Content
                    when (currentStep) {
                        WizardStep.Welcome -> WelcomeScreen(viewModel)
                        WizardStep.ProviderSelection -> ProviderSelectionScreen(viewModel)
                        WizardStep.OllamaSetup -> OllamaSetupScreen(viewModel)
                        WizardStep.ModelSelection -> com.infinityai.ui.wizard.ModelSelectionScreen(viewModel)
                        WizardStep.GitHubTokenSetup -> GitHubTokenSetupScreen(viewModel)
                        WizardStep.ProjectSelection -> ProjectSelectionScreen(viewModel)
                        WizardStep.Indexing -> IndexingScreen(viewModel)
                        WizardStep.Chat -> ChatScreen(viewModel)
                    }

                    // Theme Toggle Overlay
                    IconButton(
                        onClick = { viewModel.toggleTheme() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .alpha(0.6f) // Translucent as requested
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, // Updated to use dynamic theme color
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    )
                }
            }

    }
}
