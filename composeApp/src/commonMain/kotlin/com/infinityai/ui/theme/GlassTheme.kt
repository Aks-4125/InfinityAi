package com.infinityai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// --- Colors ---

// --- Colors ---

val GlassBackgroundDark = Color(0xFF0A0C14)
val GlassSurfaceDark = Color(0xFF161922)
val GlassBorderDark = Color(0xFFFFFFFF).copy(alpha = 0.25f)
val GlassTextPrimaryDark = Color(0xFFF2F2F2)
val GlassTextSecondaryDark = Color(0xFFB0B3BE)

val GlassBackgroundLight = Color(0xFFF0F2F5) // Soft gray-blueish white
val GlassSurfaceLight = Color(0xFFFFFFFF)
val GlassBorderLight = Color(0xFF000000).copy(alpha = 0.1f)
val GlassTextPrimaryLight = Color(0xFF1C1B1F) // Almost black
val GlassTextSecondaryLight = Color(0xFF5E5E62)

val GlassAccent = Color(0xFF6C63FF)
val GlassAccentSecondary = Color(0xFF00E5FF)
val GlassStateError = Color(0xFFFF5252)
val GlassSuccess = Color(0xFF507652) // Camo Green

private val DarkColorScheme =
    darkColorScheme(
        primary = GlassAccent,
        background = GlassBackgroundDark,
        surface = GlassSurfaceDark,
        onPrimary = Color.White,
        onBackground = GlassTextPrimaryDark,
        onSurface = GlassTextPrimaryDark,
        secondary = GlassAccentSecondary,
        onSurfaceVariant = GlassTextSecondaryDark, // Mapped for secondary text
        tertiary = GlassSuccess,
        onTertiary = Color.White,
        error = GlassStateError,
        onError = Color.White,
    )

private val LightColorScheme =
    darkColorScheme( // Using darkColorScheme factory to force specific colors, or standard lightColorScheme
        primary = GlassAccent,
        background = GlassBackgroundLight,
        surface = GlassSurfaceLight,
        onPrimary = Color.White,
        onBackground = GlassTextPrimaryLight,
        onSurface = GlassTextPrimaryLight,
        secondary = GlassAccentSecondary,
        onSurfaceVariant = GlassTextSecondaryLight, // Mapped for secondary text
        tertiary = GlassSuccess,
        onTertiary = Color.White,
        error = GlassStateError,
        onError = Color.White,
    )

// --- Typography ---
// Removed hardcoded colors to allow MaterialTheme to control them via LocalContentColor or the ColorScheme
val GlassTypography =
    Typography(
        headlineLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 20.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            ),
    )

@Composable
fun GlassTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GlassTypography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
