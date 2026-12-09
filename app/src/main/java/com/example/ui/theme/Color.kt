package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// SafeHer Lavender Personal Safety Design System Palette
// Primary: #B57EDC | Secondary: #DCC6F5 | Accent: #8E5BBE
// Background: #FFFFFF | Surface: #F8F6FA | Emergency: #E53935
// =============================================================================

// Core Brand Lavender Accents
val BrandPrimary = Color(0xFFB57EDC)          // Primary Lavender (#B57EDC)
val BrandPrimaryLight = Color(0xFFDCC6F5)     // Secondary Soft Lavender (#DCC6F5)
val BrandPrimaryDark = Color(0xFF8E5BBE)      // Accent Deep Lavender (#8E5BBE)
val BrandPrimarySoft = Color(0xFFF5EEFC)      // Ultra-soft Lavender Container
val BrandPrimaryBorder = Color(0xFFE6DAF5)    // Hairline Lavender Border

val BrandSecondary = Color(0xFFDCC6F5)        // Secondary Lavender (#DCC6F5)
val BrandSecondaryDark = Color(0xFF70419E)    // High-contrast Pressed Accent
val BrandSecondarySoft = Color(0xFFF8F6FA)    // Soft Lavender Surface (#F8F6FA)

// Semantic Safety Status Colors
val BrandSuccess = Color(0xFF4CAF50)          // SafeHer Success Green (#4CAF50)
val BrandSuccessDark = Color(0xFF2E7D32)      // Accessible Success text
val BrandSuccessSoft = Color(0xFFE8F5E9)      // Soft Success Tint

val BrandWarning = Color(0xFFF59E0B)          // Amber (#F59E0B)
val BrandWarningDark = Color(0xFFB45309)      // Accessible Amber text
val BrandWarningSoft = Color(0xFFFFFBEB)      // Soft Amber Tint

val BrandEmergency = Color(0xFFE53935)        // Emergency Red (#E53935)
val BrandEmergencyDark = Color(0xFFC62828)    // Deep Emergency Red
val BrandEmergencySoft = Color(0xFFFDEDED)    // Soft Emergency Tint

// Light Mode Surfaces & Typography Neutrals
val LavenderCanvas = Color(0xFFFFFFFF)        // Clean White Background (#FFFFFF)
val LightLavender = Color(0xFFF8F6FA)         // Soft Lavender Surface (#F8F6FA)
val SurfaceWhite = Color(0xFFFFFFFF)          // Crisp White Card Surface (#FFFFFF)
val LavenderSurfaceMuted = Color(0xFFF8F6FA)  // Soft Lavender Surface (#F8F6FA)
val LavenderHairlineBorder = Color(0xFFECE6F2)// Soft Neutral Lavender Border
val DarkNavyText = Color(0xFF1F1633)          // High-contrast Deep Plum-Navy Text
val SecondaryGrayText = Color(0xFF6B657A)     // Muted Lavender-Slate Secondary Text
val MutedLavenderText = Color(0xFF9790A6)     // Placeholder / Muted Text

// Dark Mode Surfaces & Typography Neutrals (Deep Plum-Indigo Harmony)
val DarkSlateCanvas = Color(0xFF130E1F)       // Deep Plum Canvas
val DarkSlateSurface = Color(0xFF1C152B)      // Elevated Plum Surface
val DarkSlateCard = Color(0xFF261D38)         // Card Surface
val DarkSlateBorder = Color(0xFF3C2F54)       // Subtle Violet Border
val DarkSlateTextPrimary = Color(0xFFF8F6FA)  // High-contrast Soft Lavender White
val DarkSlateTextSecondary = Color(0xFFB8AFC9)// Muted Lavender-Gray Secondary Text

// Primary Signature Brand Gradient (#B57EDC -> #8E5BBE)
val SafeHerPrimaryGradient = listOf(BrandPrimary, BrandPrimaryDark)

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
val LavenderChipBg = BrandPrimarySoft
val CardWhite = SurfaceWhite
val CardBorderLavender = LavenderHairlineBorder
val InputBorderLavender = LavenderHairlineBorder

val RoyalViolet = BrandPrimaryDark
val RoyalVioletLight = BrandPrimary
val RoyalVioletDark = BrandPrimaryDark
val RoyalVioletDeep = BrandSecondaryDark
val VioletGlow = BrandSecondary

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

val CommunityBlue = BrandPrimaryDark
val CommunityBlueSoft = BrandPrimarySoft

// Map Vector Surface Colors (Soft Lavender-Neutral Cartography)
val MapBaseBg = Color(0xFFF8F6FA)
val MapParkSage = Color(0xFFDCFCE7)
val MapWaterMist = Color(0xFFEBE0FA)
val MapBlockNeutral = Color(0xFFEEE8F6)

// Dark Theme Legacy Aliases
val DarkLavenderBg = DarkSlateCanvas
val DarkLavenderSurface = DarkSlateSurface
val DarkLavenderCard = DarkSlateCard
val DarkBorderViolet = DarkSlateBorder
val DarkTextPrimary = DarkSlateTextPrimary
val DarkTextSecondary = DarkSlateTextSecondary
