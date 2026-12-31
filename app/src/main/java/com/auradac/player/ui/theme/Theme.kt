package com.auradac.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AuraColors {
    val Obsidian = Color(0xFF04060D)
    val Surface = Color(0xFF101628).copy(alpha = 0.56f)
    val SurfaceElevated = Color(0xFF18223C).copy(alpha = 0.74f)
    val SurfaceHighlight = Color(0xFFFFFFFF).copy(alpha = 0.12f)
    val GlassStroke = Color(0xFFFFFFFF).copy(alpha = 0.22f)
    val GlassFill = Color(0xFFFFFFFF).copy(alpha = 0.08f)
    val Border = Color(0xFFFFFFFF).copy(alpha = 0.13f)
    val TextPrimary = Color(0xFFF6F8FF)
    val TextSecondary = Color(0xFFC2CEE6)
    val TextMuted = Color(0xFF8493B2)
    // New v1.5.0 Signature Liquid Glass Palette: Electric Sapphire / Luminous Violet / Ice Cyan
    val Gold = Color(0xFF7EA6FF)       // Primary accent (Electric Sapphire)
    val GoldDim = Color(0xFF1B2B56).copy(alpha = 0.76f)
    val Cyan = Color(0xFFB594FF)       // Secondary accent (Luminous Violet)
    val CyanDim = Color(0xFF2B204D).copy(alpha = 0.76f)
    val Emerald = Color(0xFF34E6A8)    // Verified / Applied / Bit-Perfect
    val EmeraldDim = Color(0xFF0D382A).copy(alpha = 0.76f)
    val Rose = Color(0xFFFF6E93)       // Favorite / Alert
    val RoseDim = Color(0xFF471626).copy(alpha = 0.76f)
}

private val AuraDarkScheme = darkColorScheme(
    primary = AuraColors.Gold,
    onPrimary = Color(0xFF080E1E),
    secondary = AuraColors.Cyan,
    onSecondary = Color(0xFF120B24),
    tertiary = AuraColors.Emerald,
    background = AuraColors.Obsidian,
    onBackground = AuraColors.TextPrimary,
    surface = AuraColors.Surface,
    onSurface = AuraColors.TextPrimary,
    surfaceVariant = AuraColors.SurfaceElevated,
    onSurfaceVariant = AuraColors.TextSecondary,
    outline = AuraColors.Border,
    error = AuraColors.Rose
)

val MonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

private val AuraTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        color = AuraColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = AuraColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = AuraColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        color = AuraColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        color = AuraColors.TextMuted
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = AuraColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun AuraDacTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkScheme,
        typography = AuraTypography,
        content = content
    )
}
