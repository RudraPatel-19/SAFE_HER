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
    primaryContainer = BrandPrimarySoft,
    onPrimaryContainer = BrandPrimaryDark,
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = BrandSecondarySoft,
    onSecondaryContainer = BrandSecondaryDark,
    tertiary = BrandSuccess,
    onTertiary = Color.White,
    tertiaryContainer = BrandSuccessSoft,
    onTertiaryContainer = BrandSuccessDark,
    background = SlateCanvas,
    onBackground = SlateTextPrimary,
    surface = SurfaceWhite,
    onSurface = SlateTextPrimary,
    surfaceVariant = SlateSurfaceMuted,
    onSurfaceVariant = SlateTextSecondary,
    outline = SlateBorder,
    outlineVariant = BrandPrimaryBorder,
    error = BrandEmergency,
    onError = Color.White,
    errorContainer = BrandEmergencySoft,
    onErrorContainer = BrandEmergencyDark
)

private val SafeHerDarkColors = darkColorScheme(
    primary = BrandPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172554),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF2E1065),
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
    outlineVariant = Color(0xFF1E3A8A),
    error = Color(0xFFEF4444),
    onError = Color.White,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val SafeHerHighContrastLightColors = lightColorScheme(
    primary = Color(0xFF1E40AF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF020617),
    secondary = Color(0xFF5B21B6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF020617),
    tertiary = Color(0xFF166534),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF052E16),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF0F172A),
    outline = Color(0xFF1E40AF),
    outlineVariant = Color(0xFF0F172A),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A)
)

private val SafeHerHighContrastDarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF4C1D95),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF090D16),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFF8FAFC),
    outline = Color(0xFF93C5FD),
    outlineVariant = Color.White,
    error = Color(0xFFF87171),
    onError = Color.Black,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color.White
)

val SafeHerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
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
