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
    primary = RoyalViolet,
    onPrimary = Color.White,
    primaryContainer = LavenderSurfaceTint,
    onPrimaryContainer = MidnightIndigo,
    secondary = RoyalVioletLight,
    onSecondary = Color.White,
    secondaryContainer = LavenderChipBg,
    onSecondaryContainer = RoyalVioletDark,
    tertiary = SafeEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SafeEmeraldSoft,
    onTertiaryContainer = SafeEmerald,
    background = LavenderCanvas,
    onBackground = MidnightIndigo,
    surface = CardWhite,
    onSurface = MidnightIndigo,
    surfaceVariant = LavenderMist,
    onSurfaceVariant = SlateLavender,
    outline = CardBorderLavender,
    outlineVariant = VioletGlow,
    error = SosCrimson,
    onError = Color.White,
    errorContainer = SosCrimsonSoft,
    onErrorContainer = SosCrimsonDark
)

private val SafeHerDarkColors = darkColorScheme(
    primary = RoyalVioletLight,
    onPrimary = MidnightIndigo,
    primaryContainer = DarkLavenderCard,
    onPrimaryContainer = DarkTextPrimary,
    secondary = VioletGlow,
    onSecondary = MidnightIndigo,
    secondaryContainer = DarkLavenderCard,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = SafeEmerald,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF10331F),
    onTertiaryContainer = Color(0xFF86EFAC),
    background = DarkLavenderBg,
    onBackground = DarkTextPrimary,
    surface = DarkLavenderSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkLavenderCard,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorderViolet,
    outlineVariant = Color(0xFF4C3F84),
    error = SosCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF451215),
    onErrorContainer = Color(0xFFFFB4B6)
)

private val SafeHerHighContrastLightColors = lightColorScheme(
    primary = Color(0xFF4A0E9E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5D2FF),
    onPrimaryContainer = Color(0xFF0A0614),
    secondary = Color(0xFF320870),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCC3FF),
    onSecondaryContainer = Color(0xFF0A0614),
    tertiary = Color(0xFF005B32),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC2F5DA),
    onTertiaryContainer = Color(0xFF002815),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF0E8FA),
    onSurfaceVariant = Color(0xFF1C162E),
    outline = Color(0xFF4A0E9E),
    outlineVariant = Color(0xFF1C162E),
    error = Color(0xFFB3001B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD8DE),
    onErrorContainer = Color(0xFF450008)
)

private val SafeHerHighContrastDarkColors = darkColorScheme(
    primary = Color(0xFFDCC3FF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2B1352),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFEBD9FF),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF2B1352),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF5CF2A9),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF063A20),
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0D0A14),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1B1429),
    onSurfaceVariant = Color(0xFFF3EEFF),
    outline = Color(0xFFDCC3FF),
    outlineVariant = Color.White,
    error = Color(0xFFFF5C6C),
    onError = Color.Black,
    errorContainer = Color(0xFF520810),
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
