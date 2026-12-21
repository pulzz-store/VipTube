package com.viptube.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object VipColors {
    val BgObsidian = Color(0xFF09090B)
    val SurfaceElevated = Color(0xFF121215)
    val SurfaceGlass = Color(0xCC121215)
    val SurfaceGlassStrong = Color(0xE6121215)
    val BorderHairline = Color(0x14FFFFFF) // rgba(255,255,255,0.08)
    val BorderStrong = Color(0x29FFFFFF)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextTertiary = Color(0xFF71717A)
    val AccentNeutral = Color(0xFFF4F4F5)
    val AccentMuted = Color(0xFF27272A)
    val AccentDanger = Color(0xFFE11D48)
    val SponsorSegment = Color(0xA622C55E)
    val IntroSegment = Color(0xA63B82F6)
}

val TabularNumberStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontFeatureSettings = "tnum"
)

private val VipDarkColorScheme = darkColorScheme(
    primary = VipColors.AccentNeutral,
    onPrimary = VipColors.BgObsidian,
    background = VipColors.BgObsidian,
    onBackground = VipColors.TextPrimary,
    surface = VipColors.SurfaceElevated,
    onSurface = VipColors.TextPrimary,
    surfaceVariant = VipColors.AccentMuted,
    onSurfaceVariant = VipColors.TextSecondary,
    outline = VipColors.BorderHairline,
    error = VipColors.AccentDanger
)

private val VipTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = VipColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = VipColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = VipColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = VipColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        color = VipColors.TextSecondary
    )
)

@Composable
fun VipTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VipDarkColorScheme,
        typography = VipTypography,
        content = content
    )
}
