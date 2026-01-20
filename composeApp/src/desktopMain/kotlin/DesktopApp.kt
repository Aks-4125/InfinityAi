import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import infinityai.composeapp.generated.resources.Res
import infinityai.composeapp.generated.resources.app_icon
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalResourceApi::class)
fun main() =
    application {
        val toolkit = java.awt.Toolkit.getDefaultToolkit()
        val screenSize = toolkit.screenSize
        val width = (screenSize.width * 0.7).toInt().dp
        val height = (screenSize.height * 0.7).toInt().dp

        val state = rememberWindowState(
            width = width,
            height = height,
            position = androidx.compose.ui.window.WindowPosition.Aligned(androidx.compose.ui.Alignment.Center)
        )
        Window(
            onCloseRequest = ::exitApplication,
            title = "InfinityAi",
            state = state,
            icon = painterResource(Res.drawable.app_icon)
        ) {
            App()
        }
    }
