package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TrinetraSemanticColors(
    val safe: Color,
    val safeContainer: Color,
    val onSafeContainer: Color,
    val suspicious: Color,
    val suspiciousContainer: Color,
    val onSuspiciousContainer: Color,
    val highRisk: Color,
    val highRiskContainer: Color,
    val onHighRiskContainer: Color,
    val shieldInactive: Color,
    val cardBorder: Color,
    val highlightBg: Color,
    val glowTeal: Color,
    val goldIris: Color
)

private val DarkSemanticColors = TrinetraSemanticColors(
    safe = EmeraldSafe,
    safeContainer = EmeraldContainerDark,
    onSafeContainer = EmeraldSoft,
    suspicious = GoldIris,
    suspiciousContainer = GoldContainerDark,
    onSuspiciousContainer = Color(0xFFFDE68A),
    highRisk = CrimsonAlert,
    highRiskContainer = CrimsonContainerDark,
    onHighRiskContainer = CrimsonSoft,
    shieldInactive = TextMutedDark,
    cardBorder = ObsidianBorder,
    highlightBg = Color(0xFF4A1D24),
    glowTeal = TealGlow,
    goldIris = GoldIris
)

private val LightSemanticColors = TrinetraSemanticColors(
    safe = EmeraldLight,
    safeContainer = EmeraldContainerLight,
    onSafeContainer = Color(0xFF065F46),
    suspicious = AmberLight,
    suspiciousContainer = AmberContainerLight,
    onSuspiciousContainer = Color(0xFF92400E),
    highRisk = CrimsonLight,
    highRiskContainer = CrimsonContainerLight,
    onHighRiskContainer = Color(0xFF991B1B),
    shieldInactive = Color(0xFF64748B),
    cardBorder = LightBorder,
    highlightBg = Color(0xFFFECACA),
    glowTeal = TealPrimaryLight,
    goldIris = AmberLight
)

val LocalTrinetraColors = staticCompositionLocalOf { DarkSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = TealGlow,
    onPrimary = Color(0xFF042024),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealBright,
    secondary = SkyIce,
    onSecondary = Color(0xFF041D30),
    secondaryContainer = SkyContainerDark,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = GoldIris,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF172B47),
    error = CrimsonAlert,
    onError = Color(0xFFFFFFFF),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = CrimsonSoft
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = SkySecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SkyContainerLight,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = AmberLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = LightSurfaceHigh,
    surfaceContainerHigh = Color(0xFFDAE5F3),
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = CrimsonLight,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val TrinetraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

object TrinetraThemeExtras {
    val colors: TrinetraSemanticColors
        @Composable
        get() = LocalTrinetraColors.current
}

@Composable
fun TrinetraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalTrinetraColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TrinetraTypography,
            shapes = TrinetraShapes,
            content = content
        )
    }
}
