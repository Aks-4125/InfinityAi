package com.infinityai.ui.theme

import androidx.compose.material.MaterialTheme
import androidx.compose.material.Typography
import androidx.compose.material.darkColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// --- Colors ---

val GlassBackground = Color(0xFF0F111A) // Deep charcoal/blue
val GlassSurface = Color(0xFF1E212B) // Slightly lighter
val GlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.15f) // Subtle white border
val GlassAccent = Color(0xFFFF5252) // Soft Red (was Cyan 0xFF00E5FF)
val GlassTextPrimary = Color(0xFFEEEEEE)
val GlassTextSecondary = Color(0xFFAAAAAA)
val GlassStateError = Color(0xFFCF6679)

private val DarkColorPalette =
    darkColors(
        primary = GlassAccent,
        background = GlassBackground,
        surface = GlassSurface,
        onPrimary = Color.Black,
        onBackground = GlassTextPrimary,
        onSurface = GlassTextPrimary,
    )

// --- Typography ---
// Using System fonts as stand-ins for now
val GlassTypography =
    Typography(
        h1 =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                color = GlassTextPrimary,
            ),
        h2 =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = GlassTextPrimary,
            ),
        h3 =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 20.sp,
                color = GlassTextPrimary,
            ),
        body1 =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                color = GlassTextPrimary,
            ),
        body2 =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = GlassTextSecondary,
            ),
        button =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                // color = GlassTextPrimary -> REMOVED to allow LocalContentColor (e.g. Black on Primary)
            ),
        // Code text style will be handled separately in primitives or markdown renderer
    )

@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = DarkColorPalette,
        typography = GlassTypography,
        shapes = MaterialTheme.shapes, // We will define custom shapes in primitives mainly
        content = content,
    )
}
