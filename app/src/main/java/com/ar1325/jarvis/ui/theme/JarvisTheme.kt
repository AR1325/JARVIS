package com.ar1325.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisColors = darkColorScheme(
    primary = Color(0xFF63E6A5),
    onPrimary = Color(0xFF06120B),
    secondary = Color(0xFF9CCDB3),
    background = Color(0xFF070B09),
    surface = Color(0xFF101713),
    onSurface = Color(0xFFF2F7F3),
    onBackground = Color(0xFFF2F7F3)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = JarvisColors, content = content)
}
