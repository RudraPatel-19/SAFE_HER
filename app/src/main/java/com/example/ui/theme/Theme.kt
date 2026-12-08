package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SafeHerLightColors = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = LightLavender,
    onPrimaryContainer = DarkNavyText,
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = BrandSecondarySoft,
    onSecondaryContainer = BrandPrimaryDark,
    tertiary = BrandSuccess,
    onTertiary = Color.White,
    tertiaryContainer = BrandSuccessSoft,
    onTertiaryContainer = BrandSuccessDark,
    background = LavenderCanvas,
    onBackground = DarkNavyText,
    surface = SurfaceWhite,
    onSurface = DarkNavyText,
    surfaceVariant = LavenderSurfaceMuted,
    onSurfaceVariant = SecondaryGrayText,
    outline = LavenderHairlineBorder,
    outlineVariant = BrandPrimaryBorder,
    error = BrandEmergency,
    onError = Color.White,
    errorContainer = BrandEmergencySoft,
    onErrorContainer = BrandEmergencyDark
)

private val SafeHerDarkColors = darkColorScheme(
    primary = Color(0xFFB97EFF),
    onPrimary = Color(0xFF1A0A2E),
    primaryContainer = Color(0xFF331C57),
    onPrimaryContainer = Color(0xFFF0E6FF),
    secondary = Color(0xFFC9A0FF),
    onSecondary = Color(0xFF1A0A2E),
    secondaryContainer = Color(0xFF2B174D),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = BrandSuccess,
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF052E16),
    onTertiaryContainer = Color(0xFF86EFAC),
    background = DarkSlateCanvas,
    onBackground = DarkSlateTextPrimary,
    surface = DarkSlateSurface,
    onSurface = DarkSlateTextPrimary,
    surfaceVariant = DarkSlateCard,
    onSurfaceVariant = DarkSlateTextSecondary,
    outline = DarkSlateBorder,
    outlineVariant = Color(0xFF4C3575),
    error = Color(0xFFEF4444),
    onError = Color.White,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val SafeHerHighContrastLightColors = lightColorScheme(
    primary = Color(0xFF5B21B6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF140B29),
    secondary = Color(0xFF4C1D95),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9D5FF),
    onSecondaryContainer = Color(0xFF140B29),
    tertiary = Color(0xFF166534),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF052E16),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF5F0FF),
    onSurfaceVariant = Color(0xFF1F1638),
    outline = Color(0xFF5B21B6),
    outlineVariant = Color(0xFF1F1638),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A)
)

private val SafeHerHighContrastDarkColors = darkColorScheme(
    primary = Color(0xFFD8B4FE),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFE9D5FF),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF581C87),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0E0818),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF221638),
    onSurfaceVariant = Color(0xFFF7F2FF),
    outline = Color(0xFFD8B4FE),
    outlineVariant = Color.White,
    error = Color(0xFFF87171),
    onError = Color.Black,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color.White
)

val SafeHerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SafeHerTheme(
    darkTheme: Boolean = false,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme && highContrast -> SafeHerHighContrastDarkColors
        highContrast -> SafeHerHighContrastLightColors
        darkTheme -> SafeHerDarkColors
        else -> SafeHerLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SafeHerTypography,
        shapes = SafeHerShapes,
        content = content
    )
}
