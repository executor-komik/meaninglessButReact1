package com.example.alarmapp

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val GenzInk = Color(0xFF2B2240)
internal val GenzLavender = Color(0xFFF2ECFF)
internal val GenzCream = Color(0xFFFFF9EF)
internal val GenzCoral = Color(0xFFFF7186)
internal val GenzMint = Color(0xFF64D8C6)
internal val GenzViolet = Color(0xFF8963D9)

private val AlarmColorScheme = lightColorScheme(
    primary = GenzViolet,
    onPrimary = GenzCream,
    secondary = GenzCoral,
    onSecondary = GenzInk,
    tertiary = GenzMint,
    background = GenzLavender,
    onBackground = GenzInk,
    surface = GenzCream,
    onSurface = GenzInk,
    surfaceVariant = GenzLavender,
    onSurfaceVariant = GenzInk,
    error = GenzCoral,
    onError = GenzInk,
    outline = GenzViolet,
    outlineVariant = GenzLavender,
)

@Composable
fun AlarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AlarmColorScheme,
        content = content,
    )
}
