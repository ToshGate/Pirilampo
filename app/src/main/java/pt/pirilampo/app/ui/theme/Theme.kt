package pt.pirilampo.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.pirilampo.app.data.ThemeMode

val Brand = Color(0xFF0E6E63)
val BrandDark = Color(0xFF0A4F47)
val Glow = Color(0xFFFFC53D)

/** Colors with meaning: money in, money out, money moved, plus the chart palette. */
@Immutable
data class FinanceColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val incomeBg: Color,
    val expenseBg: Color,
    val transferBg: Color,
    val chart: List<Color>,
)

private val chartPalette = listOf(
    Color(0xFF0E9F8E), Color(0xFFF59E0B), Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFF22C55E),
    Color(0xFF0EA5E9), Color(0xFFF97316), Color(0xFFA855F7), Color(0xFF84CC16), Color(0xFF94A3B8),
)

private val LightFinance = FinanceColors(
    income = Color(0xFF12805C), expense = Color(0xFFD92D20), transfer = Color(0xFF2563EB),
    incomeBg = Color(0xFFE3F5EC), expenseBg = Color(0xFFFDE8E6), transferBg = Color(0xFFE5EDFD), chart = chartPalette,
)
private val DarkFinance = FinanceColors(
    income = Color(0xFF4ADE80), expense = Color(0xFFF87171), transfer = Color(0xFF60A5FA),
    incomeBg = Color(0xFF15301F), expenseBg = Color(0xFF3A1A1A), transferBg = Color(0xFF172742), chart = chartPalette,
)

val LocalFinance = staticCompositionLocalOf { LightFinance }

private val LightScheme = lightColorScheme(
    primary = Brand, onPrimary = Color.White, primaryContainer = Color(0xFFCDEDE8), onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF8A5A00), secondaryContainer = Color(0xFFFFE9B8), onSecondaryContainer = Color(0xFF2B1B00),
    background = Color(0xFFF6F7F9), onBackground = Color(0xFF15191C),
    surface = Color(0xFFF6F7F9), onSurface = Color(0xFF15191C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEEF0F3), surfaceContainerHighest = Color(0xFFE6E9ED),
    surfaceVariant = Color(0xFFE6E9ED), onSurfaceVariant = Color(0xFF5B646C), outline = Color(0xFFC3C9CF), outlineVariant = Color(0xFFE3E6EA),
    error = Color(0xFFD92D20),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF5FD3C2), onPrimary = Color(0xFF00382F), primaryContainer = Color(0xFF0E4F47), onPrimaryContainer = Color(0xFFCDEDE8),
    secondary = Glow, secondaryContainer = Color(0xFF4A3500), onSecondaryContainer = Color(0xFFFFE9B8),
    background = Color(0xFF0F1214), onBackground = Color(0xFFE6E9EC),
    surface = Color(0xFF0F1214), onSurface = Color(0xFFE6E9EC),
    surfaceContainerLowest = Color(0xFF0B0E10), surfaceContainerLow = Color(0xFF171B1E), surfaceContainer = Color(0xFF181C1F),
    surfaceContainerHigh = Color(0xFF22272B), surfaceContainerHighest = Color(0xFF2B3136),
    surfaceVariant = Color(0xFF2B3136), onSurfaceVariant = Color(0xFF9AA4AD), outline = Color(0xFF4A535B), outlineVariant = Color(0xFF2B3136),
    error = Color(0xFFF87171),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp),
)

/** Big amounts use tabular figures so they don't jump while typing. */
val AmountStyle = TextStyle(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

@Composable
fun PirilampoTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalFinance provides if (dark) DarkFinance else LightFinance) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

val isDarkTheme: Boolean @Composable get() = MaterialTheme.colorScheme.background.luminanceBelowHalf()
private fun Color.luminanceBelowHalf() = (0.299 * red + 0.587 * green + 0.114 * blue) < 0.5
