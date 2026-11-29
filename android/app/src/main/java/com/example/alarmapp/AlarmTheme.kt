package com.example.alarmapp

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Midnight = Color(0xFF11101B)
private val Surface = Color(0xFF211F30)
private val SurfaceVariant = Color(0xFF302D42)
private val NeonLime = Color(0xFFD8FF63)
private val ElectricPink = Color(0xFFFF78B7)
private val SoftLilac = Color(0xFFC9AEFF)
private val CloudWhite = Color(0xFFF7F3FF)
private val MutedLilac = Color(0xFFB7AFC8)

private val AlarmColorScheme = darkColorScheme(
    primary = NeonLime,
    onPrimary = Midnight,
    secondary = ElectricPink,
    onSecondary = Midnight,
    tertiary = SoftLilac,
    background = Midnight,
    onBackground = CloudWhite,
    surface = Surface,
    onSurface = CloudWhite,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = MutedLilac,
    error = ElectricPink,
)

@Composable
fun AlarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AlarmColorScheme,
        content = content,
    )
}