import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.Button
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.infinityai.ui.theme.DarkColors
import com.infinityai.ui.theme.LightColors
import com.infinityai.ui.theme.GlassTheme
import com.infinityai.ui.wizard.ChatScreen
import com.infinityai.ui.wizard.IndexingScreen
import com.infinityai.ui.wizard.OllamaSetupScreen
import com.infinityai.ui.wizard.ProjectSelectionScreen
import com.infinityai.ui.wizard.WelcomeScreen
import com.infinityai.ui.wizard.WizardStep
import com.infinityai.ui.wizard.WizardViewModel

@Composable
fun App(viewModel: WizardViewModel = androidx.compose.runtime.remember { WizardViewModel() }) {
    val currentStep by viewModel.currentStep.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentLanguage by viewModel.currentLanguage.collectAsState()

    androidx.compose.runtime.key(currentLanguage) {
        GlassTheme {
            // Glass applications typically use a dark, rich background
            // We use the theme's background color for the main surface
            Surface(color = MaterialTheme.colors.background) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Main Content
                    when (currentStep) {
                        WizardStep.Welcome -> WelcomeScreen(viewModel)
                        WizardStep.OllamaSetup -> OllamaSetupScreen(viewModel)
                        WizardStep.ProjectSelection -> ProjectSelectionScreen(viewModel)
                        WizardStep.Indexing -> IndexingScreen(viewModel)
                        WizardStep.Chat -> ChatScreen(viewModel)
                    }

                    // Theme Toggle Overlay (hidden for now as Glass is Dark-only)
                    /*
                    IconButton(
                        onClick = { viewModel.toggleTheme() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .alpha(0.3f)
                    ) { ... } 
                    */
                }
            }
        }
    }
}
