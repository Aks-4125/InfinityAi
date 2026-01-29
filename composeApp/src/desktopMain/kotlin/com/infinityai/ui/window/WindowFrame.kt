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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import com.infinityai.platform.FeatureDriver

@Composable
fun WindowScope.WindowFrame(
    state: WindowState,
    title: String,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit
) = WindowFrame(state, title, onCloseRequest, false, true, content)

@Composable
fun WindowScope.WindowFrame(
    state: WindowState,
    title: String,
    onCloseRequest: () -> Unit,
    isThinking: Boolean,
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
                            // Title
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                            )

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
            
            // Thinking Glow Indicator (Bottom Overlay)
            if (isThinking && FeatureDriver.shouldEnableRgbThinkingIndicator) {
                ThinkingIndicator(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun ThinkingIndicator(modifier: Modifier = Modifier) {
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition()
    val offsetAnimation = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2000f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(2000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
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
                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = rainbowColors,
                    start = androidx.compose.ui.geometry.Offset(offsetAnimation.value - 1000f, 0f),
                    end = androidx.compose.ui.geometry.Offset(offsetAnimation.value, 0f),
                    tileMode = androidx.compose.ui.graphics.TileMode.Mirror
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
