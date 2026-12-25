package com.ultron.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object UltronColors {
    val VoidBlack = Color(0xFF050507)
    val PanelDark = Color(0xCC0D0E12)
    val Gunmetal = Color(0xFF1A1C22)
    val CrimsonPrimary = Color(0xFFFF1E2D)
    val CrimsonGlow = Color(0xFFFF4655)
    val CrimsonDim = Color(0xFF5C1119)
    val CrimsonBorder = Color(0x88FF1E2D)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextRed = Color(0xFFFF6B78)
    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
}

private val UltronColorScheme = darkColorScheme(
    primary = UltronColors.CrimsonPrimary,
    secondary = UltronColors.CrimsonGlow,
    background = UltronColors.VoidBlack,
    surface = UltronColors.PanelDark,
    onPrimary = Color.White,
    onBackground = UltronColors.TextPrimary,
    onSurface = UltronColors.TextPrimary
)

@Composable
fun UltronTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UltronColorScheme,
        content = content
    )
}
