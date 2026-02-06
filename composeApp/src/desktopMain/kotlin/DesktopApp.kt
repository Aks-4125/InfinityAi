import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.infinityai.ui.theme.GlassTheme
import com.infinityai.ui.window.WindowFrame
import com.infinityai.ui.wizard.WizardViewModel
import infinityai.composeapp.generated.resources.Res
import infinityai.composeapp.generated.resources.app_icon
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.painterResource

import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalResourceApi::class)

fun main() {
    val isMac = System.getProperty("os.name").lowercase().contains("mac")
    val isCustomWindow = !isMac

    // todo later ----> manual skiko.renderApi
    
    application {
        val toolkit = java.awt.Toolkit.getDefaultToolkit()
        val screenSize = toolkit.screenSize
        val width = (screenSize.width * 0.7).toInt().dp
        val height = (screenSize.height * 0.7).toInt().dp

        // Hoisted State
        val viewModel = remember { WizardViewModel() }
        val isDarkMode by viewModel.isDarkMode.collectAsState()
        val isAnswerLoading by viewModel.isAnswerLoading.collectAsState()

        val state = rememberWindowState(
            width = width,
            height = height,
            position = WindowPosition.Aligned(Alignment.Center)
        )

        val onExit = {
            runBlocking {
                viewModel.cleanup()
            }
            exitApplication()
        }

        Window(
            onCloseRequest = onExit,
            title = "InfinityAi",
            state = state,
            icon = painterResource(Res.drawable.app_icon),
            undecorated = isCustomWindow,
            transparent = isCustomWindow
        ) {
            // Theme Provider: Wraps the entire window frame content
            GlassTheme(darkTheme = isDarkMode) {
                WindowFrame(
                    state = state,
                    title = "InfinityAi",
                    onCloseRequest = onExit,
                    isThinking = isAnswerLoading,
                    isCustomWindow = isCustomWindow
                ) {
                    App(
                        viewModel = viewModel,
                        enableTransparentWindow = isCustomWindow
                    )
                }
            }
        }
    }
}
