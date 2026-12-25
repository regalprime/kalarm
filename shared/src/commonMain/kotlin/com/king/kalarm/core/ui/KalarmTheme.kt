package com.king.kalarm.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(primary = Color(0xFFB3362B), secondary = Color(0xFF2E6B5E))
private val DarkColors = darkColorScheme(primary = Color(0xFFFFB4A9), secondary = Color(0xFF96D3C2))

@Composable
fun KalarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
