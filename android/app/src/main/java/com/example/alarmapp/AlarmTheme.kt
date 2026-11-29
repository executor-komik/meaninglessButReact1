package com.example.alarmapp

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val ZalarmInk = Color(0xFF171717)
internal val ZalarmPaper = Color(0xFFF5F0E6)
internal val ZalarmYellow = Color(0xFFFFD83D)
internal val ZalarmBlue = Color(0xFFBDE7FF)

private val AlarmColorScheme = lightColorScheme(
    primary = ZalarmInk,
    onPrimary = ZalarmPaper,
    secondary = ZalarmYellow,
    onSecondary = ZalarmInk,
    tertiary = ZalarmInk,
    background = ZalarmPaper,
    onBackground = ZalarmInk,
    surface = ZalarmPaper,
    onSurface = ZalarmInk,
    surfaceVariant = ZalarmYellow,
    onSurfaceVariant = ZalarmInk,
    error = ZalarmInk,
    onError = ZalarmPaper,
    outline = ZalarmInk,
    outlineVariant = ZalarmInk,
)

@Composable
fun AlarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AlarmColorScheme,
        content = content,
    )
}