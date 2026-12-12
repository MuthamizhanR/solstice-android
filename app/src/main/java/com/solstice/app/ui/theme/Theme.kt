package com.solstice.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class SolsticeExtendedColors(
    val looksGold: Color,
    val healthMint: Color,
    val sleepViolet: Color,
    val mindSky: Color,
    val companionRose: Color,
    val painSafe: Color,
    val painCaution: Color,
    val painDanger: Color,
    val twilightGradientStart: Color,
    val twilightGradientEnd: Color
)

private val DarkExtendedColors = SolsticeExtendedColors(
    looksGold = PillarLooksGold,
    healthMint = PillarHealthMint,
    sleepViolet = PillarSleepViolet,
    mindSky = PillarMindSky,
    companionRose = CompanionRose,
    painSafe = PainSafeGreen,
    painCaution = PainCautionAmber,
    painDanger = PainDangerRed,
    twilightGradientStart = Color(0xFF281D35),
    twilightGradientEnd = Color(0xFF15121B)
)

private val LightExtendedColors = SolsticeExtendedColors(
    looksGold = Color(0xFFB8651B),
    healthMint = Color(0xFF0E7A56),
    sleepViolet = Color(0xFF5B45B0),
    mindSky = Color(0xFF0B6D9A),
    companionRose = Color(0xFFB33951),
    painSafe = Color(0xFF0F7B55),
    painCaution = Color(0xFFB7791F),
    painDanger = Color(0xFFC53030),
    twilightGradientStart = Color(0xFFFFEFE0),
    twilightGradientEnd = Color(0xFFFDF7F2)
)

val LocalSolsticeColors = staticCompositionLocalOf { DarkExtendedColors }

private val SolsticeDarkColorScheme = darkColorScheme(
    primary = SolsticePrimary,
    onPrimary = SolsticeOnPrimary,
    primaryContainer = SolsticePrimaryContainer,
    onPrimaryContainer = SolsticeOnPrimaryContainer,
    secondary = SolsticeSecondary,
    onSecondary = SolsticeOnSecondary,
    secondaryContainer = SolsticeSecondaryContainer,
    onSecondaryContainer = SolsticeOnSecondaryContainer,
    tertiary = SolsticeTertiary,
    onTertiary = SolsticeOnTertiary,
    tertiaryContainer = SolsticeTertiaryContainer,
    onTertiaryContainer = SolsticeOnTertiaryContainer,
    background = SolsticeSurface,
    onBackground = SolsticeOnSurface,
    surface = SolsticeSurface,
    onSurface = SolsticeOnSurface,
    surfaceVariant = SolsticeSurfaceContainerHighest,
    onSurfaceVariant = SolsticeOnSurfaceVariant,
    surfaceContainerLowest = SolsticeSurfaceLowest,
    surfaceContainerLow = SolsticeSurfaceLow,
    surfaceContainer = SolsticeSurfaceContainer,
    surfaceContainerHigh = SolsticeSurfaceContainerHigh,
    surfaceContainerHighest = SolsticeSurfaceContainerHighest,
    outline = SolsticeOutline,
    outlineVariant = SolsticeOutlineVariant,
    error = SolsticeError,
    onError = SolsticeOnError,
    errorContainer = SolsticeErrorContainer,
    onErrorContainer = SolsticeOnErrorContainer
)

private val SolsticeLightColorScheme = lightColorScheme(
    primary = Color(0xFF8A500F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC0),
    onPrimaryContainer = Color(0xFF2D1600),
    secondary = Color(0xFF9C3D50),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9DD),
    onSecondaryContainer = Color(0xFF400013),
    tertiary = Color(0xFF006C4E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF80F9C8),
    onTertiaryContainer = Color(0xFF002115),
    background = Color(0xFFFDF7F2),
    onBackground = Color(0xFF1F1A24),
    surface = Color(0xFFFDF7F2),
    onSurface = Color(0xFF1F1A24),
    surfaceVariant = Color(0xFFF0E4DA),
    onSurfaceVariant = Color(0xFF524439),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F1EB),
    surfaceContainer = Color(0xFFF3EAE2),
    surfaceContainerHigh = Color(0xFFEDE2D9),
    surfaceContainerHighest = Color(0xFFE7DAD0),
    outline = Color(0xFF847468),
    outlineVariant = Color(0xFFD7C3B4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

val SolsticeTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val SolsticeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SolsticeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SolsticeDarkColorScheme else SolsticeLightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    CompositionLocalProvider(LocalSolsticeColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SolsticeTypography,
            shapes = SolsticeShapes,
            content = content
        )
    }
}
