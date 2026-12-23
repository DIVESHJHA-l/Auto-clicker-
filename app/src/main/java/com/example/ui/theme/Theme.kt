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
import com.example.model.ThemeMode

@Immutable
data class ExtendedColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassBorderAccent: Color,
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color,
    val neonCyan: Color,
    val neonViolet: Color,
    val statusEnabled: Color,
    val statusWarning: Color,
    val statusError: Color,
    val subtleText: Color,
    val navBarBg: Color
)

private val DarkExtended = ExtendedColors(
    isDark = true,
    bgTop = ObsidianNavy,
    bgBottom = ObsidianVoid,
    glassFill = Color(0xB8111A31),
    glassFillStrong = Color(0xE0141F3B),
    glassBorder = Color(0x28A5B4FC),
    glassBorderAccent = Color(0x7000E5FF),
    gradientStart = DeepViolet,
    gradientMid = ElectricBlue,
    gradientEnd = NeonCyan,
    neonCyan = NeonCyan,
    neonViolet = NeonViolet,
    statusEnabled = EmeraldMint,
    statusWarning = AmberGlow,
    statusError = RoseCoral,
    subtleText = InkSecondaryDark,
    navBarBg = Color(0xEB070C1A)
)

private val LightExtended = ExtendedColors(
    isDark = false,
    bgTop = Color(0xFFEEF3FC),
    bgBottom = QuartzCanvas,
    glassFill = Color(0xD9FFFFFF),
    glassFillStrong = Color(0xF5FFFFFF),
    glassBorder = Color(0x384F46E5),
    glassBorderAccent = Color(0x800284C7),
    gradientStart = LightTertiary,
    gradientMid = LightPrimary,
    gradientEnd = LightSecondary,
    neonCyan = LightSecondary,
    neonViolet = LightTertiary,
    statusEnabled = Color(0xFF059669),
    statusWarning = Color(0xFFD97706),
    statusError = Color(0xFFE11D48),
    subtleText = InkSecondaryLight,
    navBarBg = Color(0xF5FFFFFF)
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = Color(0xFF10324A),
    onPrimaryContainer = Color(0xFFB8F5FF),
    secondary = NeonViolet,
    onPrimaryFixed = ObsidianVoid,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2B1C54),
    onSecondaryContainer = Color(0xFFE9DDFF),
    tertiary = RoyalBlue,
    onTertiary = Color.White,
    background = ObsidianVoid,
    onBackground = InkPrimaryDark,
    surface = ObsidianSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianNavy,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = OutlineDark,
    outlineVariant = Color(0xFF1B2742),
    error = RoseCoral,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    background = QuartzCanvas,
    onBackground = InkPrimaryLight,
    surface = QuartzSurface,
    onSurface = InkPrimaryLight,
    surfaceVariant = QuartzSurfaceLow,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = QuartzSurfaceLow,
    surfaceContainer = QuartzSurface,
    surfaceContainerHigh = QuartzSurfaceHigh,
    outline = OutlineLight,
    outlineVariant = Color(0xFFE2E8F5),
    error = Color(0xFFE11D48),
    onError = Color.White
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AutoClickerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val scheme = if (useDark) DarkColorScheme else LightColorScheme
    val extended = if (useDark) DarkExtended else LightExtended

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object AppTheme {
    val colors: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}
