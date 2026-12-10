package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * Official SafeHer Purple-Lavender-White Material 3 Color Scheme.
 * Enforces one unified premium brand identity across every screen (no dark/black backgrounds).
 */
private val SafeHerLightColors = lightColorScheme(
    primary = PrimaryPurple,                 // #8B45D8
    onPrimary = PureWhite,                   // #FFFFFF
    primaryContainer = LavenderCardBg,       // #F3EAFF
    onPrimaryContainer = PrimaryNavyText,    // #241B4B
    secondary = LightPurple,                 // #A855E8
    onSecondary = PureWhite,                 // #FFFFFF
    secondaryContainer = LightLavenderBg,    // #F0E6FF
    onSecondaryContainer = PrimaryNavyText,  // #241B4B
    tertiary = DeepPurple,                   // #673AB7
    onTertiary = PureWhite,                  // #FFFFFF
    tertiaryContainer = SoftLavender,        // #F5EEFF
    onTertiaryContainer = DeepPurple,        // #673AB7
    background = MainLavender,               // #F7F2FF
    onBackground = PrimaryNavyText,          // #241B4B
    surface = PureWhite,                     // #FFFFFF
    onSurface = PrimaryNavyText,             // #241B4B
    surfaceVariant = SoftLavender,           // #F5EEFF
    onSurfaceVariant = SecondaryGrayText,    // #777783
    outline = PrimaryBorder,                 // #E5E1EA
    outlineVariant = LightLavenderBorder,    // #DCC9F4
    error = BrandEmergency,                  // #E53935 (functional SOS/error clarity only)
    onError = PureWhite,                     // #FFFFFF
    errorContainer = BrandEmergencySoft,     // #FDEDED
    onErrorContainer = BrandEmergencyDark    // #C62828
)

/**
 * High-contrast accessible variant strictly within the official Purple-Lavender-White palette.
 * Uses deeper purple accents (#673AB7) and active purple borders (#8B45D8) on white/lavender surfaces.
 */
private val SafeHerHighContrastColors = lightColorScheme(
    primary = DeepPurple,                    // #673AB7
    onPrimary = PureWhite,                   // #FFFFFF
    primaryContainer = LightLavenderBg,      // #F0E6FF
    onPrimaryContainer = PrimaryNavyText,    // #241B4B
    secondary = PrimaryPurple,               // #8B45D8
    onSecondary = PureWhite,                 // #FFFFFF
    secondaryContainer = LavenderCardBg,     // #F3EAFF
    onSecondaryContainer = PrimaryNavyText,  // #241B4B
    tertiary = DeepPurple,                   // #673AB7
    onTertiary = PureWhite,                  // #FFFFFF
    tertiaryContainer = SoftLavender,        // #F5EEFF
    onTertiaryContainer = PrimaryNavyText,   // #241B4B
    background = MainLavender,               // #F7F2FF
    onBackground = PrimaryNavyText,          // #241B4B
    surface = PureWhite,                     // #FFFFFF
    onSurface = PrimaryNavyText,             // #241B4B
    surfaceVariant = LavenderCardBg,         // #F3EAFF
    onSurfaceVariant = PrimaryNavyText,      // #241B4B
    outline = ActivePurpleBorder,            // #8B45D8
    outlineVariant = DeepPurple,             // #673AB7
    error = BrandEmergencyDark,              // #C62828
    onError = PureWhite,                     // #FFFFFF
    errorContainer = BrandEmergencySoft,     // #FDEDED
    onErrorContainer = BrandEmergencyDark    // #C62828
)

val SafeHerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SafeHerTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = false,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (highContrast) SafeHerHighContrastColors else SafeHerLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SafeHerTypography,
        shapes = SafeHerShapes,
        content = content
    )
}
