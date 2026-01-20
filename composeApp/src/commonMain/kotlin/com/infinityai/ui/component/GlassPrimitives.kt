 package com.infinityai.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    alpha: Float = 0.5f,
    content: @Composable BoxScope.() -> Unit,
) {
    val surfaceColor = androidx.compose.material3.MaterialTheme.colorScheme.surface
    val borderColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)

    Box(
        modifier =
            modifier
                .clip(shape)
                .background(
                    brush =
                        Brush.linearGradient(
                            colors =
                                listOf(
                                    surfaceColor.copy(alpha = alpha),
                                    surfaceColor.copy(alpha = alpha * 0.4f),
                                ),
                            start = androidx.compose.ui.geometry.Offset.Zero,
                            end = androidx.compose.ui.geometry.Offset.Infinite,
                        ),
                )
                .border(
                    BorderStroke(
                        width = 1.dp,
                        brush =
                            Brush.linearGradient(
                                colors =
                                    listOf(
                                        borderColor,
                                        borderColor.copy(alpha = 0.05f),
                                    ),
                            ),
                    ),
                    shape = shape,
                ),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        // Background blur simulation (fills size of content)
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.15f),
                            Color.White.copy(alpha = 0.05f),
                            Color.White.copy(alpha = 0.02f)
                        )
                    )
                )
        )

        // Glass surface with Elevation and Border
        androidx.compose.material3.Card(
            modifier = Modifier
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.4f),
                            Color.White.copy(alpha = 0.1f),
                            Color.White.copy(alpha = 0.6f)
                        )
                    ),
                    shape = shape
                ),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 12.dp),
            shape = shape
        ) {
            Box(content = content)
        }
    }
}
