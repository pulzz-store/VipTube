package id.viptube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val VtBackground = Color(0xFF0F0F0F)
val VtSurface = Color(0xFF1A1A1A)
val VtChip = Color(0xFF272727)
val VtChipActive = Color(0xFFFFFFFF)
val VtAccentRed = Color(0xFFFF0033)
val VtSponsorGreen = Color(0xFF2BA640)
val VtTextPrimary = Color(0xFFFFFFFF)
val VtTextSecondary = Color(0xFFAAAAAA)
val VtDivider = Color(0xFF2E2E2E)

private val VipTubeColors = darkColorScheme(
    primary = VtAccentRed,
    background = VtBackground,
    surface = VtSurface,
    onPrimary = Color.White,
    onBackground = VtTextPrimary,
    onSurface = VtTextPrimary,
    surfaceVariant = VtChip,
    onSurfaceVariant = VtTextSecondary
)

@Composable
fun VipTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VipTubeColors,
        content = content
    )
}
