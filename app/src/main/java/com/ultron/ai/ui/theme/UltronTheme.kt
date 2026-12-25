package com.ultron.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object UltronColors {
    val VoidBlack = Color(0xFF050507)
    val RadialCrimsonGlow = Color(0xFF2A0508)
    val GlassCard = Color(0xD90E0F14) // #0E0F14 at 85% opacity
    val Gunmetal = Color(0xFF181A22)
    val CrimsonPrimary = Color(0xFFFF1E2D)
    val CrimsonGlow = Color(0xFFFF4655)
    val CrimsonDim = Color(0xFF5C1119)
    val CrimsonBorder = Color(0xCCFF1E2D)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextRed = Color(0xFFFF6B78)
    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val CyanTelemetry = Color(0xFF38BDF8)
}

/**
 * Chamfered sci-fi HUD card shape with cut tech corners (no plain rounded rectangles).
 */
class ChamferedHudShape(private val cutSize: Dp = 10.dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cut = with(density) { cutSize.toPx() }.coerceAtMost(size.minDimension / 3f)
        val path = Path().apply {
            moveTo(cut, 0f)
            lineTo(size.width - cut, 0f)
            lineTo(size.width, cut)
            lineTo(size.width, size.height - cut)
            lineTo(size.width - cut, size.height)
            lineTo(cut, size.height)
            lineTo(0f, size.height - cut)
            lineTo(0f, cut)
            close()
        }
        return Outline.Generic(path)
    }
}

private val UltronColorScheme = darkColorScheme(
    primary = UltronColors.CrimsonPrimary,
    secondary = UltronColors.CrimsonGlow,
    background = UltronColors.VoidBlack,
    surface = UltronColors.GlassCard,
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
