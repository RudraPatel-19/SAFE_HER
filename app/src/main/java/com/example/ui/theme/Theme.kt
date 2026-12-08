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
    primary = BrandPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = BrandPrimarySoft,
    onPrimaryContainer = DarkNavyText,
    secondary = BrandPrimary,
    onSecondary = Color.White,
    secondaryContainer = BrandSecondary,
    onSecondaryContainer = DarkNavyText,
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
    primary = BrandPrimary,
    onPrimary = Color(0xFF1A0B2E),
    primaryContainer = Color(0xFF392356),
    onPrimaryContainer = Color(0xFFF8F6FA),
    secondary = BrandSecondary,
    onSecondary = Color(0xFF1A0B2E),
    secondaryContainer = Color(0xFF2D1C44),
    onSecondaryContainer = Color(0xFFF5EEFC),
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
    outlineVariant = Color(0xFF523C73),
    error = Color(0xFFEF5350),
    onError = Color.White,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val SafeHerHighContrastLightColors = lightColorScheme(
    primary = Color(0xFF6B3FA0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE0FA),
    onPrimaryContainer = Color(0xFF140B29),
    secondary = Color(0xFF532D82),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCC6F5),
    onSecondaryContainer = Color(0xFF140B29),
    tertiary = Color(0xFF166534),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF052E16),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF8F6FA),
    onSurfaceVariant = Color(0xFF1F1633),
    outline = Color(0xFF6B3FA0),
    outlineVariant = Color(0xFF1F1633),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFDEDED),
    onErrorContainer = Color(0xFF450A0A)
)

private val SafeHerHighContrastDarkColors = darkColorScheme(
    primary = Color(0xFFDCC6F5),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF532D82),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFEADCF9),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF6B3FA0),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF110B1A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF241836),
    onSurfaceVariant = Color(0xFFF8F6FA),
    outline = Color(0xFFDCC6F5),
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
