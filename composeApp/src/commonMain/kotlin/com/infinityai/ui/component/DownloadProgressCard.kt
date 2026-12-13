package com.infinityai.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import infinityai.composeapp.generated.resources.Res
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * Centralized download progress card used across:
 * - Ollama binary download (OllamaSetupScreen)
 * - Model download (ModelSelectionScreen)
 * - Embedding model download (ModelSelectionScreen)
 *
 * Shows:
 *   1. Lottie animation (progress.json) synced to download progress
 *   2. Status message (e.g. "Downloading Ollama v0.17.7…")
 *   3. Filename: percentage / total size
 *   4. Download path
 *   5. Optional cancel button slot
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun DownloadProgressCard(
    progress: Float,
    message: String,
    filename: String = "",
    downloadPath: String = "",
    lottieSize: Dp = 160.dp,
    modifier: Modifier = Modifier,
    cancelButton: @Composable (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // ── Lottie Animation ────────────────────────────────────────
        var jsonString by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            try {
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
                    progress = progress.coerceIn(0f, 1f),
                ),
                contentDescription = "Download Progress",
                modifier = Modifier.size(lottieSize)
            )
        } else {
            CircularProgressIndicator()
        }

        Spacer(Modifier.height(12.dp))

        // ── Status Message ──────────────────────────────────────────
        if (message.isNotBlank()) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }

        // ── Filename + Percentage ───────────────────────────────────
        if (filename.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            val percent = (progress * 100).toInt().coerceIn(0, 100)
            Text(
                "$filename  ·  $percent%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
        }

        // ── Download Path ───────────────────────────────────────────
        if (downloadPath.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "To: $downloadPath",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                textAlign = TextAlign.Center
            )
        }

        // ── Cancel Button Slot ──────────────────────────────────────
        if (cancelButton != null) {
            Spacer(Modifier.height(16.dp))
            cancelButton()
        }
    }
}
