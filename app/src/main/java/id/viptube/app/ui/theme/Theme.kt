package id.viptube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Deep iOS Obsidian + Frosted Glass tokens (zero lag, crisp luxury look)
val VtBackground = Color(0xFF09090B)
val VtSurface = Color(0xCC18181B)       // Frosted dark glass (80% opacity)
val VtGlassSolid = Color(0xE61C1C20)    // Floating pill / nav glass (90% opacity)
val VtGlassBorder = Color(0x24FFFFFF)   // Crisp 1px hairline glass border (14% white)
val VtGlassHighlight = Color(0x14FFFFFF)
val VtChip = Color(0xCC242429)
val VtChipActive = Color(0xFFFFFFFF)
val VtAccentRed = Color(0xFFFF2D55)     // Refined iOS ruby-red accent
val VtSponsorGreen = Color(0xFF30D158)  // Crisp iOS emerald green
val VtTextPrimary = Color(0xFFF5F5F7)
val VtTextSecondary = Color(0xFF98989F)
val VtDivider = Color(0x1AFFFFFF)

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
