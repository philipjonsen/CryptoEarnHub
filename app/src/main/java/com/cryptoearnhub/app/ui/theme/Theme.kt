package com.cryptoearnhub.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF0A0E17)
val CardSurface = Color(0xFF131B2E)
val CardBorder = Color(0xFF22304D)
val ElectricCyan = Color(0xFF00E5FF)
val EmeraldYield = Color(0xFF10B981)
val AmberAlert = Color(0xFFF59E0B)
val CrimsonLoss = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF8FAFC)
val TextMuted = Color(0xFF94A3B8)

private val AppDarkColors = darkColorScheme(
    primary = ElectricCyan,
    secondary = EmeraldYield,
    tertiary = AmberAlert,
    background = ObsidianBg,
    surface = CardSurface,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = CrimsonLoss
)

@Composable
fun CryptoEarnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppDarkColors,
        content = content
    )
}
