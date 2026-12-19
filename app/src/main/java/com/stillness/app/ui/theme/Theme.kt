package com.stillness.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6F7A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBEF),
    onPrimaryContainer = Color(0xFF002024),
    secondary = Color(0xFF4A6367),
    secondaryContainer = Color(0xFFCCE8EC),
    background = Color(0xFFF7FAF9),
    surface = Color(0xFFF7FAF9),
    surfaceVariant = Color(0xFFDAE4E5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD3C4),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF1F4E5A),
    onPrimaryContainer = Color(0xFFCDEBEF),
    secondary = Color(0xFFB1CBCF),
    secondaryContainer = Color(0xFF334B4F),
    background = Color(0xFF0F1A1D),
    surface = Color(0xFF0F1A1D),
    surfaceVariant = Color(0xFF3F4849),
)

@Composable
fun StillnessTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
