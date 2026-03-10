package com.infinityai.ui.window

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import com.infinityai.platform.FeatureDriver
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.IntOffset
import com.infinityai.ui.wizard.OllamaStatus

@Composable
fun WindowScope.WindowFrame(
    state: WindowState,
    title: String,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit
) = WindowFrame(state, title, onCloseRequest, isThinking = false, isCustomWindow = true, content = content)

@Composable
fun WindowScope.WindowFrame(
    state: WindowState,
    title: String,
    onCloseRequest: () -> Unit,
    isThinking: Boolean,
    ollamaStatus: OllamaStatus = OllamaStatus.Checking,
    isCustomWindow: Boolean = true,
    content: @Composable () -> Unit
) {
    // Surface with 95% opacity and rounded corners
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
        shape = if (isCustomWindow) RoundedCornerShape(16.dp) else androidx.compose.ui.graphics.RectangleShape, // No corners for native window
        border = if (isCustomWindow) androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
        ) else null
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Title Bar - Only visible for Custom Windows (Windows/Linux)
                // macOS Native window handles its own decorations
                if (isCustomWindow) {
                    WindowDraggableArea {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp) // Standard title bar height
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Title & Status
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                )
                                
                                // Status Indicator
                                StatusIndicator(status = ollamaStatus)
                            }

                            // Window Controls
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WindowControlButton(
                                    icon = Icons.Default.Minimize,
                                    description = "Minimize",
                                    onClick = { state.isMinimized = true }
                                )

                                WindowControlButton(
                                    icon = Icons.Default.CropSquare,
                                    description = "Maximize",
                                    onClick = {
                                        state.placement = if (state.placement == WindowPlacement.Maximized) {
                                            WindowPlacement.Floating
                                        } else {
                                            WindowPlacement.Maximized
                                        }
                                    }
                                )

                                WindowControlButton(
                                    icon = Icons.Default.Close,
                                    description = "Close",
                                    onClick = onCloseRequest,
                                    isCloseButton = true
                                )
                            }
                        }
                    }
                }

                // Main Content
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
            
            // macOS: Status indicator in top-right (native title bar doesn't include our custom controls)
            if (!isCustomWindow) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 16.dp)
                ) {
                    StatusIndicator(status = ollamaStatus)
                }
            }
            
            // Thinking Glow Indicator (Bottom Overlay)
            if (isThinking && FeatureDriver.shouldEnableRgbThinkingIndicator) {
                ThinkingIndicator(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun StatusIndicator(status: OllamaStatus) {
    val color = when (status) {
        is OllamaStatus.Running -> Color(0xFF00C853) // Green
        is OllamaStatus.NotRunning,
        is OllamaStatus.NotInstalled,
        is OllamaStatus.ModelMissing -> Color(0xFFFF1744) // Red
        else -> Color(0xFFFFD600) // Yellow
    }

    val tooltipText = when (status) {
        is OllamaStatus.Running -> "Ollama Service: Running"
        is OllamaStatus.NotRunning -> "Ollama Service: Not Running"
        is OllamaStatus.Checking -> "Checking Service..."
        is OllamaStatus.Installing -> "Starting Service..."
        is OllamaStatus.DownloadingModel -> "Downloading Model..."
        else -> "Ollama Status: Unknown"
    }

    var showTooltip by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Box(
        modifier = Modifier
            .onPointerEvent(PointerEventType.Enter) { showTooltip = true }
            .onPointerEvent(PointerEventType.Exit) { showTooltip = false }
    ) {
         Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )

        if (showTooltip) {
             androidx.compose.ui.window.Popup(
                 alignment = Alignment.BottomCenter,
                 offset = IntOffset(0, 20)
             ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = tooltipText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
             }
        }
    }
}

@Composable
private fun ThinkingIndicator(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition()
    val offsetAnimation = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2000f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val rainbowColors = listOf(
        Color(0xFFFF0000), // Red
        Color(0xFFFF7F00), // Orange
        Color(0xFFFFFF00), // Yellow
        Color(0xFF00FF00), // Green
        Color(0xFF0000FF), // Blue
        Color(0xFF4B0082), // Indigo
        Color(0xFF9400D3), // Violet
        Color(0xFFFF0000)  // Red (loop)
    )

    // Glow Layer
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(
                brush = Brush.linearGradient(
                    colors = rainbowColors,
                    start = androidx.compose.ui.geometry.Offset(offsetAnimation.value - 1000f, 0f),
                    end = androidx.compose.ui.geometry.Offset(offsetAnimation.value, 0f),
                    tileMode = TileMode.Mirror
                )
            )
            .blur(8.dp) // Spread the glow upwards
    )
}

@Composable
private fun WindowControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    isCloseButton: Boolean = false
) {
    val contentColor = MaterialTheme.colorScheme.onSurface
    
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .background(Color.Transparent), // Standard background
        contentAlignment = Alignment.Center
    ) {
        // We could add hover effect handled by internal state if needed, 
        // but for now simple clickable is fine.
        // Ideally we'd use a custom button component that handles hover states properly for desktop.
        
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = contentColor.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp)
        )
    }
}
