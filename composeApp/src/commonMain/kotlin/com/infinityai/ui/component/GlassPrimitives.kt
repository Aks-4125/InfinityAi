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
import com.infinityai.ui.theme.GlassBorder
import com.infinityai.ui.theme.GlassSurface

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(
                    brush =
                        Brush.linearGradient(
                            colors =
                                listOf(
                                    GlassSurface.copy(alpha = 0.7f),
                                    GlassSurface.copy(alpha = 0.3f),
                                ),
                        ),
                )
                .border(
                    BorderStroke(
                        width = 1.dp,
                        brush =
                            Brush.linearGradient(
                                colors =
                                    listOf(
                                        GlassBorder.copy(alpha = 0.4f),
                                        GlassBorder.copy(alpha = 0.1f),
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
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    // Slightly more opaque for cards
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(
                    brush =
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.White.copy(alpha = 0.08f),
                                    Color.White.copy(alpha = 0.02f),
                                ),
                        ),
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.1f),
                    shape = shape,
                ),
        content = content,
    )
}
