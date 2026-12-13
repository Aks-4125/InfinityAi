package com.infinityai.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.infinityai.ui.theme.GlassTypography

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    readOnly: Boolean = false,
) {
    val scrollState = androidx.compose.foundation.rememberScrollState()

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(end = 12.dp),
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = GlassTypography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)),
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = GlassTypography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = singleLine,
                    maxLines = maxLines,
                    readOnly = readOnly,
                    modifier = Modifier.fillMaxWidth().let {
                        if (!singleLine) it.verticalScroll(scrollState) else it
                    }
                )
            }

            if (trailingIcon != null) {
                trailingIcon()
            }
        }
    }
}
fun fullJustify(words: List<String>, maxWidth: Int): List<String> {
    val result = mutableListOf<String>()
    var currentLine = mutableListOf<String>()
    var sumWordLengths = 0

    for (i in words.indices) {
        val word = words[i]
        if (currentLine.isEmpty()) {
            currentLine.add(word)
            sumWordLengths += word.length
        } else {
            val tentativeSum = sumWordLengths + word.length
            val tentativeGaps = currentLine.size
            val tentativeTotal = tentativeSum + tentativeGaps

            if (tentativeTotal <= maxWidth) {
                currentLine.add(word)
                sumWordLengths += word.length
            } else {
                // Process the current line as non-last
                result.add(formatNonLast(currentLine, maxWidth))
                currentLine.clear()
                currentLine.add(word)
                sumWordLengths = word.length
            }
        }
    }

    // Handle the last line
    if (currentLine.isNotEmpty()) {
        result.add(formatLast(currentLine, maxWidth))
    }

    return result
}

private fun formatNonLast(line: List<String>, maxWidth: Int): String {
    val totalSpaces = maxWidth - line.sumBy { it.length }
    val numGaps = line.size - 1

    if (numGaps == 0) {
        return line[0] + " ".repeat(totalSpaces)
    }

    val baseSpaces = totalSpaces / numGaps
    val remainder = totalSpaces % numGaps

    var result = ""
    for (i in 0 until numGaps) {
        result += line[i]
        if (i < remainder) {
            result += " ".repeat(baseSpaces + 1)
        } else {
            result += " ".repeat(baseSpaces)
        }
    }
    result += line.last()

    return result
}

private fun formatLast(line: List<String>, maxWidth: Int): String {
    val joined = line.joinToString(" ")
    val remainingSpace = maxWidth - joined.length
    return joined + " ".repeat(remainingSpace)
}
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    // Hover effect: brighter background or gradient
    val backgroundBrush =
        if (enabled) {
            if (isHovered) {
                Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        com.infinityai.ui.theme.GlassAccentSecondary.copy(alpha = 0.8f)
                    )
                )
            } else {
                 Brush.horizontalGradient(
                    colors = listOf(
                         MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                         com.infinityai.ui.theme.GlassAccentSecondary.copy(alpha = 0.3f)
                    )
                )
            }
        } else {
            SolidColor(Color.Transparent)
        }

    GlassCard(
        modifier =
            modifier
                .clip(RoundedCornerShape(50)) // Pill shape
                .background(backgroundBrush)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
        shape = RoundedCornerShape(50),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground
            ) {
                content()
            }
        }
    }
}
