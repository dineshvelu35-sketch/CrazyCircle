package com.crazycircle.truthordare.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.crazycircle.truthordare.R

/** Colours sampled from the supplied Sunshine Pop (light) and Midnight Charm (dark) screens. */
@Immutable
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val outline: Color,
    val text: Color,
    val muted: Color,
    val primary: Color,
    val onPrimary: Color,
    val hero: Color,
    val onHero: Color,
    val truth: Color,
    val dare: Color,
    val orchid: Color,
    val butter: Color,
    val mint: Color,
    val pink: Color,
    val lime: Color,
    val onTile: Color,
    val coral: Color,
    val navActive: Color,
) {
    /** Tile colours in a fixed order, used for modes and tools. */
    val tiles: List<Color> get() = listOf(truth, dare, orchid, butter, mint, pink, lime)
}

val SunshinePop = Palette(
    dark = false,
    bg = Color(0xFFF6F7FC),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEFF1FA),
    outline = Color(0xFFE2E5F2),
    text = Color(0xFF1F2340),
    muted = Color(0xFF666B8C),
    primary = Color(0xFF4A55C8),
    onPrimary = Color(0xFFFFFFFF),
    hero = Color(0xFFE8E7FB),
    onHero = Color(0xFF2A2F66),
    truth = Color(0xFFDCEBFA),
    dare = Color(0xFFFADCD6),
    orchid = Color(0xFFE8E0F7),
    butter = Color(0xFFFCF0C2),
    mint = Color(0xFFDFF4E8),
    pink = Color(0xFFFBE5EE),
    lime = Color(0xFFEAF3D6),
    onTile = Color(0xFF2A2D4A),
    coral = Color(0xFFE0606E),
    navActive = Color(0xFFDCEBFA),
)

val MidnightCharm = Palette(
    dark = true,
    bg = Color(0xFF1D1A21),
    surface = Color(0xFF2A2630),
    surface2 = Color(0xFF332E3A),
    outline = Color(0xFF443E4C),
    text = Color(0xFFF7F2F5),
    muted = Color(0xFFBDB4C2),
    primary = Color(0xFFF4BFA8),
    onPrimary = Color(0xFF2A1E1A),
    hero = Color(0xFFF4C9B0),
    onHero = Color(0xFF2B2028),
    truth = Color(0xFFBDEAD3),
    dare = Color(0xFFF4BFA8),
    orchid = Color(0xFFD7C4F4),
    butter = Color(0xFFF8DD98),
    mint = Color(0xFFBDEAD3),
    pink = Color(0xFFF1C4D8),
    lime = Color(0xFFE1EFC4),
    onTile = Color(0xFF26212B),
    coral = Color(0xFFE0606E),
    navActive = Color(0xFF4A3B44),
)

val LocalPalette = staticCompositionLocalOf { SunshinePop }

val Display = FontFamily(Font(R.font.archivo_black, FontWeight.Normal))
val Body = FontFamily(
    Font(R.font.fira_sans_regular, FontWeight.Normal),
    Font(R.font.fira_sans_medium, FontWeight.Medium),
    Font(R.font.fira_sans_semibold, FontWeight.SemiBold),
    Font(R.font.fira_sans_bold, FontWeight.Bold),
)

private fun typography() = Typography(
    displaySmall = TextStyle(fontFamily = Display, fontSize = 30.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = Display, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp),
)

@Composable
fun CrazyTheme(p: Palette, content: @Composable () -> Unit) {
    val scheme = if (p.dark) darkColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        outline = p.outline,
        // dialogs, menus and sheets read these; pin them to our palette so nothing falls back to stock colours
        surfaceContainerLowest = p.bg, surfaceContainerLow = p.surface, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface, surfaceContainerHighest = p.surface2, surfaceTint = p.surface,
        inverseSurface = p.text, inverseOnSurface = p.bg,
    ) else lightColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        outline = p.outline,
        // dialogs, menus and sheets read these; pin them to our palette so nothing falls back to stock colours
        surfaceContainerLowest = p.bg, surfaceContainerLow = p.surface, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface, surfaceContainerHighest = p.surface2, surfaceTint = p.surface,
        inverseSurface = p.text, inverseOnSurface = p.bg,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = typography(), content = content)
    }
}
