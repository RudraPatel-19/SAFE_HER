package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// SafeHer Unified Purple-Lavender Design System Palette
// =============================================================================

// Core Brand Purple Accents
val BrandPrimary = Color(0xFF8B45D8)          // Primary Purple (#8B45D8)
val BrandPrimaryLight = Color(0xFFA855E8)     // Light Purple (#A855E8)
val BrandPrimaryDark = Color(0xFF673AB7)      // Deep Purple (#673AB7)
val BrandPrimarySoft = Color(0xFFF0E6FF)      // Light Lavender (#F0E6FF)
val BrandPrimaryBorder = Color(0xFFDCCBF7)    // Soft Lavender Border

val BrandSecondary = Color(0xFF673AB7)        // Deep Purple Accent (#673AB7)
val BrandSecondaryDark = Color(0xFF512DA8)    // Deeper Royal Purple
val BrandSecondarySoft = Color(0xFFF3EBFF)    // Subtle Violet Tint

// Semantic Safety Status Colors (preserved for clear emergency legibility)
val BrandSuccess = Color(0xFF22C55E)          // Emerald Green (#22C55E)
val BrandSuccessDark = Color(0xFF15803D)      // Accessible Emerald text
val BrandSuccessSoft = Color(0xFFECFDF5)      // Soft Emerald Tint

val BrandWarning = Color(0xFFF59E0B)          // Amber (#F59E0B)
val BrandWarningDark = Color(0xFFB45309)      // Accessible Amber text
val BrandWarningSoft = Color(0xFFFFFBEB)      // Soft Amber Tint

val BrandEmergency = Color(0xFFDC2626)        // Emergency Red (#DC2626)
val BrandEmergencyDark = Color(0xFFB91C1C)    // Deep Emergency Red
val BrandEmergencySoft = Color(0xFFFEF2F2)    // Soft Emergency Tint

// Light Mode Surfaces & Typography Neutrals
val LavenderCanvas = Color(0xFFF7F2FF)        // Lavender Background (#F7F2FF)
val LightLavender = Color(0xFFF0E6FF)         // Light Lavender Surface (#F0E6FF)
val SurfaceWhite = Color(0xFFFFFFFF)          // Crisp White Card Surface (#FFFFFF)
val LavenderSurfaceMuted = Color(0xFFF4EEFF)  // Soft Muted Lavender Surface
val LavenderHairlineBorder = Color(0xFFE5E1EA)// Light Gray-Lavender Border (#E5E1EA)
val DarkNavyText = Color(0xFF241B4B)          // Dark Navy Primary Text (#241B4B)
val SecondaryGrayText = Color(0xFF777783)     // Secondary Gray Text (#777783)
val MutedLavenderText = Color(0xFF9A95A8)     // Placeholder / Muted Text

// Dark Mode Surfaces & Typography Neutrals (Deep Plum-Indigo Harmony)
val DarkSlateCanvas = Color(0xFF120C21)       // Deep Plum-Navy Canvas
val DarkSlateSurface = Color(0xFF1B1330)      // Elevated Plum Surface
val DarkSlateCard = Color(0xFF251B3E)         // Card Surface
val DarkSlateBorder = Color(0xFF3A2D5C)       // Subtle Violet-Slate Border
val DarkSlateTextPrimary = Color(0xFFF7F2FF)  // High-contrast Soft Lavender White
val DarkSlateTextSecondary = Color(0xFFB7AEC9)// Muted Lavender-Gray Secondary Text

// Primary Signature Brand Gradient (#A855E8 -> #8B45D8)
val SafeHerPrimaryGradient = listOf(BrandPrimaryLight, BrandPrimary)

// =============================================================================
// Semantic Aliases (100% consistent across all screens & legacy references)
// =============================================================================
val SlateCanvas = LavenderCanvas
val SlateSurfaceMuted = LavenderSurfaceMuted
val SlateBorder = LavenderHairlineBorder
val SlateTextPrimary = DarkNavyText
val SlateTextSecondary = SecondaryGrayText
val SlateTextMuted = MutedLavenderText

val LavenderMist = LightLavender
val LavenderSurfaceTint = BrandPrimarySoft
val LavenderChipBg = LightLavender
val CardWhite = SurfaceWhite
val CardBorderLavender = LavenderHairlineBorder
val InputBorderLavender = LavenderHairlineBorder

val RoyalViolet = BrandPrimary
val RoyalVioletLight = BrandPrimaryLight
val RoyalVioletDark = BrandPrimaryDark
val RoyalVioletDeep = BrandSecondaryDark
val VioletGlow = BrandPrimaryBorder

val MidnightIndigo = DarkNavyText
val SlateLavender = SecondaryGrayText
val MutedLilacText = MutedLavenderText

val SosCrimson = BrandEmergency
val SosCrimsonDark = BrandEmergencyDark
val SosCrimsonSoft = BrandEmergencySoft

val SafeEmerald = BrandSuccess
val SafeEmeraldSoft = BrandSuccessSoft

val AmberWarn = BrandWarning
val AmberWarnSoft = BrandWarningSoft

val CommunityBlue = BrandPrimary
val CommunityBlueSoft = BrandPrimarySoft

// Map Vector Surface Colors (Soft Lavender-Neutral Cartography)
val MapBaseBg = Color(0xFFF6F2FC)
val MapParkSage = Color(0xFFDCFCE7)
val MapWaterMist = Color(0xFFE5DBFF)
val MapBlockNeutral = Color(0xFFEBE4F5)

// Dark Theme Legacy Aliases
val DarkLavenderBg = DarkSlateCanvas
val DarkLavenderSurface = DarkSlateSurface
val DarkLavenderCard = DarkSlateCard
val DarkBorderViolet = DarkSlateBorder
val DarkTextPrimary = DarkSlateTextPrimary
val DarkTextSecondary = DarkSlateTextSecondary
