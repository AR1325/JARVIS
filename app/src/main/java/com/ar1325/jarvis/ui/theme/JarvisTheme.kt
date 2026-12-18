package com.ar1325.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisColors = darkColorScheme(
    primary = Color(0xFF66D9FF),
    onPrimary = Color(0xFF03131D),
    secondary = Color(0xFF9BCDE0),
    tertiary = Color(0xFF4BA9D2),
    background = Color(0xFF070D14),
    surface = Color(0xFF101A25),
    surfaceVariant = Color(0xFF172635),
    onSurface = Color(0xFFEAF4FA),
    onBackground = Color(0xFFEAF4FA)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = JarvisColors, content = content)
}
