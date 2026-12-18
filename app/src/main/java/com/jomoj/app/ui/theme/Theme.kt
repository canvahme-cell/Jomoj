package com.jomoj.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jomoj.app.data.Palette

/** Extra tokens Material3 doesn't have. */
@Immutable
data class JomojColors(
    val hero: Brush,
    val onHeroMuted: Color,
    val muted: Color,
    val line: Color,
    val pill: Color,
    val danger: Color,
)

val LocalJomojColors = staticCompositionLocalOf {
    JomojColors(Brush.linearGradient(listOf(Color(0xFF6D5CF6), Color(0xFF3F7BF2))),
        Color(0xFFDCD8FF), Color(0xFF9CA3C7), Color(0xFF232842), Color(0xFF2A2560), Color(0xFFF87171))
}

private data class PaletteSpec(
    val bg: Long, val surface: Long, val surfaceHigh: Long, val nav: Long, val line: Long,
    val text: Long, val muted: Long, val primary: Long, val secondary: Long, val pill: Long,
    val heroA: Long, val heroB: Long, val onHeroMuted: Long,
)

private fun spec(p: Palette) = when (p) {
    Palette.NEBULA -> PaletteSpec(0xFF0B0D17, 0xFF161A2E, 0xFF1E2340, 0xFF0F1222, 0xFF232842,
        0xFFE6E8F2, 0xFF9CA3C7, 0xFF7C6CFF, 0xFF4F8BFF, 0xFF2A2560, 0xFF6D5CF6, 0xFF3F7BF2, 0xFFDCD8FF)
    Palette.AMETHYST -> PaletteSpec(0xFF0E0B14, 0xFF1A1424, 0xFF241C32, 0xFF130F1B, 0xFF2B2238,
        0xFFEDE7F6, 0xFFB3A9C9, 0xFF9B7BF7, 0xFFF472B6, 0xFF33264F, 0xFF8B6CF0, 0xFFD9589C, 0xFFF3E8FF)
    Palette.AZURE -> PaletteSpec(0xFF0A0F1A, 0xFF131B2B, 0xFF1A2438, 0xFF0D1422, 0xFF1F2A40,
        0xFFE2E8F0, 0xFFA0AEC6, 0xFF3B82F6, 0xFF8B5CF6, 0xFF18305A, 0xFF2F6FE0, 0xFF7B4FE0, 0xFFDBEAFE)
}

private fun scheme(s: PaletteSpec): ColorScheme = darkColorScheme(
    primary = Color(s.primary),
    onPrimary = Color.White,
    primaryContainer = Color(s.pill),
    onPrimaryContainer = Color(s.text),
    secondary = Color(s.secondary),
    onSecondary = Color.White,
    secondaryContainer = Color(s.pill),
    onSecondaryContainer = Color(s.text),
    background = Color(s.bg),
    onBackground = Color(s.text),
    surface = Color(s.bg),
    onSurface = Color(s.text),
    surfaceVariant = Color(s.surface),
    onSurfaceVariant = Color(s.muted),
    surfaceContainerLowest = Color(s.bg),
    surfaceContainerLow = Color(s.nav),
    surfaceContainer = Color(s.surface),
    surfaceContainerHigh = Color(s.surfaceHigh),
    surfaceContainerHighest = Color(s.surfaceHigh),
    outline = Color(s.line).copy(alpha = 1f),
    outlineVariant = Color(s.line),
    error = Color(0xFFF87171),
    onError = Color(0xFF1B0B0B),
    inverseSurface = Color(s.text),
    inverseOnSurface = Color(s.bg),
)

private val JomojTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
)

private val JomojShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JomojTheme(palette: Palette = Palette.NEBULA, content: @Composable () -> Unit) {
    val s = spec(palette)
    val extra = JomojColors(
        hero = Brush.linearGradient(listOf(Color(s.heroA), Color(s.heroB))),
        onHeroMuted = Color(s.onHeroMuted),
        muted = Color(s.muted),
        line = Color(s.line),
        pill = Color(s.pill),
        danger = Color(0xFFF87171),
    )
    CompositionLocalProvider(LocalJomojColors provides extra) {
        MaterialTheme(colorScheme = scheme(s), typography = JomojTypography, shapes = JomojShapes, content = content)
    }
}

object Jomoj {
    val colors: JomojColors @Composable get() = LocalJomojColors.current
}
