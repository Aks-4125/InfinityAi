package com.infinityai.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme

@Composable
fun LiquidBackground(
    modifier: Modifier = Modifier,
    enableTransparentBackground: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (enableTransparentBackground) Color.Transparent else MaterialTheme.colorScheme.background
            ) // Dynamic background
    ) {
        // Blobs
        LiquidBlob(
            color = Color(0xFF6C63FF).copy(alpha = 0.15f),
            size = 400.dp,
            offsetX = (-100).dp,
            offsetY = (-100).dp
        )

        LiquidBlob(
            color = Color(0xFF00E5FF).copy(alpha = 0.12f),
            size = 350.dp,
            offsetX = 200.dp,
            offsetY = 100.dp
        )
        
        LiquidBlob(
            color = Color(0xFFFF5252).copy(alpha = 0.1f),
            size = 300.dp,
            offsetX = 50.dp,
            offsetY = 400.dp
        )
        
        LiquidBlob(
            color = Color(0xFF6C63FF).copy(alpha = 0.12f),
            size = 500.dp,
            offsetX = 300.dp,
            offsetY = (-50).dp,
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd)
        )

        content()
    }
}

@Composable
fun LiquidBlob(
    color: Color,
    size: Dp,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    // Note: Blur might be expensive or not fully supported on all desktop targets in the same way,
    // but works generally well on Skia-based Compose Desktop.
    // If blur is too heavy, we can use a radial gradient brush instead.
    
    Box(
        modifier = modifier
            .offset(x = offsetX, y = offsetY)
            .size(size)
            // Fallback for blur: use a radial gradient that fades out
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(color, Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset.Unspecified,
                    radius = with(LocalDensity.current) { size.toPx() / 2 }
                )
            )
            // Optional: Add blur for smoother mix if supported
            // .blur(50.dp)
            .clip(CircleShape)
    )
}
