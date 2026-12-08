package com.oro.ai

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFFFC857)
val Cyan = Color(0xFF4DD0E1)

private val Scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF1A1300),
    secondary = Cyan,
    onSecondary = Color(0xFF00252A),
    background = Color(0xFF0B0B10),
    onBackground = Color(0xFFEDEDF2),
    surface = Color(0xFF15151D),
    onSurface = Color(0xFFEDEDF2),
    surfaceVariant = Color(0xFF1F1F2A),
    onSurfaceVariant = Color(0xFFB5B5C3),
    primaryContainer = Color(0xFF3A2E0A),
    onPrimaryContainer = Gold,
    secondaryContainer = Color(0xFF14363B),
    onSecondaryContainer = Cyan,
    error = Color(0xFFFF6B6B)
)

@Composable
fun OroTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
