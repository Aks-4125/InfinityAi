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

@OptIn(ExperimentalResourceApi::class)

fun main() {
    val isMac = System.getProperty("os.name").lowercase().contains("mac")
    // Windows/Linux: Transparent + Undecorated (Custom Window)
    // macOS: Native Window (Standard Decorations) to avoid transparency crashes/flickering
    val isCustomWindow = !isMac

    // Default rendering (Metal on macOS, DirectX/OpenGL on Windows) works with Compose 1.7.0+
    // No manual skiko.renderApi flags needed anymore.
    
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

        Window(
            onCloseRequest = ::exitApplication,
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
                    onCloseRequest = ::exitApplication,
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
