package com.mathgame.quickmath.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val BrandBlue = Color(0xFF4C6FFF)
val BrandBlueDark = Color(0xFF17255C)
val BrandBlueLight = Color(0xFFDDE4FF)
val BrandOrange = Color(0xFFFF8A3D)
val BrandOrangeLight = Color(0xFFFFE7D3)
val BrandGreen = Color(0xFF12B76A)
val BrandGreenLight = Color(0xFFD5F6E5)
val BrandRed = Color(0xFFE5484D)
val BrandRedLight = Color(0xFFFDE3E3)
val PageBackground = Color(0xFFF5F7FE)
val CardBackground = Color(0xFFFFFFFF)
val MutedText = Color(0xFF6B7089)
val Outline = Color(0xFFE3E7F3)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueLight,
    onPrimaryContainer = BrandBlueDark,
    secondary = BrandOrange,
    onSecondary = Color.White,
    secondaryContainer = BrandOrangeLight,
    onSecondaryContainer = Color(0xFF5A2A00),
    tertiary = BrandGreen,
    onTertiary = Color.White,
    tertiaryContainer = BrandGreenLight,
    onTertiaryContainer = Color(0xFF053B25),
    background = PageBackground,
    onBackground = Color(0xFF1A1C2B),
    surface = CardBackground,
    onSurface = Color(0xFF1A1C2B),
    surfaceVariant = Color(0xFFEDF0FA),
    onSurfaceVariant = MutedText,
    surfaceDim = Color(0xFFDDE1EE),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFF),
    surfaceContainer = Color(0xFFF7F9FF),
    surfaceContainerHigh = Color(0xFFF2F4FD),
    surfaceContainerHighest = Color(0xFFEDF0FA),
    outline = Outline,
    outlineVariant = Color(0xFFEDEFF7),
    error = BrandRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB1FF),
    onPrimary = Color(0xFF10214F),
    primaryContainer = Color(0xFF2A3C7A),
    onPrimaryContainer = Color(0xFFDDE4FF),
    secondary = Color(0xFFFFB37A),
    onSecondary = Color(0xFF4A2100),
    tertiary = Color(0xFF5FDB9F),
    onTertiary = Color(0xFF00391F),
    background = Color(0xFF11121A),
    onBackground = Color(0xFFE6E8F2),
    surface = Color(0xFF1B1D29),
    onSurface = Color(0xFFE6E8F2),
    surfaceVariant = Color(0xFF2A2D3C),
    onSurfaceVariant = Color(0xFFB6BACB),
    surfaceDim = Color(0xFF0E0F16),
    surfaceBright = Color(0xFF34384A),
    surfaceContainerLowest = Color(0xFF0B0C11),
    surfaceContainerLow = Color(0xFF15171F),
    surfaceContainer = Color(0xFF191B25),
    surfaceContainerHigh = Color(0xFF222533),
    surfaceContainerHighest = Color(0xFF2A2D3C),
    outline = Color(0xFF3A3E50),
    outlineVariant = Color(0xFF2A2D3C)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun QuickMathTheme(useDarkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
