package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// SafeHer Modern Fintech & Personal Safety Design System Palette
// =============================================================================

// Core Brand Accents
val BrandPrimary = Color(0xFF2563EB)          // Cobalt Blue (#2563EB)
val BrandPrimaryDark = Color(0xFF1D4ED8)      // Deep Cobalt
val BrandPrimaryLight = Color(0xFF3B82F6)     // Bright Cobalt
val BrandPrimarySoft = Color(0xFFEFF6FF)      // Soft Cobalt Tint (Blue 50)
val BrandPrimaryBorder = Color(0xFFBFDBFE)    // Subtle Cobalt Border (Blue 200)

val BrandSecondary = Color(0xFF7C3AED)        // Electric Violet (#7C3AED)
val BrandSecondaryDark = Color(0xFF6D28D9)    // Deep Violet
val BrandSecondarySoft = Color(0xFFF5F3FF)    // Soft Violet Tint (Violet 50)

// Semantic Safety Status Colors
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
val SlateCanvas = Color(0xFFF8FAFC)           // Background (#F8FAFC)
val SurfaceWhite = Color(0xFFFFFFFF)          // Surface (#FFFFFF)
val SlateSurfaceMuted = Color(0xFFF1F5F9)     // Muted Surface (Slate 100)
val SlateBorder = Color(0xFFE2E8F0)           // Subtle Hairline Border (Slate 200)
val SlateTextPrimary = Color(0xFF0F172A)      // Primary Text (#0F172A)
val SlateTextSecondary = Color(0xFF64748B)    // Secondary Text (#64748B)
val SlateTextMuted = Color(0xFF94A3B8)        // Placeholder / Muted Text (Slate 400)

// Dark Mode Surfaces & Typography Neutrals
val DarkSlateCanvas = Color(0xFF0B1120)       // Deep Slate Navy Canvas
val DarkSlateSurface = Color(0xFF111827)      // Elevated Surface
val DarkSlateCard = Color(0xFF1E293B)         // Card Surface
val DarkSlateBorder = Color(0xFF334155)       // Crisp Dark Border
val DarkSlateTextPrimary = Color(0xFFF8FAFC)  // High-contrast Light Text
val DarkSlateTextSecondary = Color(0xFF94A3B8)// Muted Slate Secondary Text

// Primary Signature Brand Gradient (#2563EB -> #7C3AED)
val SafeHerPrimaryGradient = listOf(BrandPrimary, BrandSecondary)

// =============================================================================
// Legacy Token Aliases (remapped to the new palette for 100% app consistency)
// =============================================================================
val LavenderCanvas = SlateCanvas
val LavenderMist = SlateSurfaceMuted
val LavenderSurfaceTint = BrandPrimarySoft
val LavenderChipBg = BrandPrimarySoft
val CardWhite = SurfaceWhite
val CardBorderLavender = SlateBorder
val InputBorderLavender = SlateBorder

val RoyalViolet = BrandPrimary
val RoyalVioletLight = BrandSecondary
val RoyalVioletDark = BrandPrimaryDark
val RoyalVioletDeep = BrandSecondaryDark
val VioletGlow = BrandPrimaryBorder

val MidnightIndigo = SlateTextPrimary
val SlateLavender = SlateTextSecondary
val MutedLilacText = SlateTextMuted

val SosCrimson = BrandEmergency
val SosCrimsonDark = BrandEmergencyDark
val SosCrimsonSoft = BrandEmergencySoft

val SafeEmerald = BrandSuccess
val SafeEmeraldSoft = BrandSuccessSoft

val AmberWarn = BrandWarning
val AmberWarnSoft = BrandWarningSoft

val CommunityBlue = BrandPrimary
val CommunityBlueSoft = BrandPrimarySoft

// Map Vector Surface Colors
val MapBaseBg = Color(0xFFF1F5F9)
val MapParkSage = Color(0xFFDCFCE7)
val MapWaterMist = Color(0xFFDBEAFE)
val MapBlockNeutral = Color(0xFFE2E8F0)

// Dark Theme Legacy Aliases
val DarkLavenderBg = DarkSlateCanvas
val DarkLavenderSurface = DarkSlateSurface
val DarkLavenderCard = DarkSlateCard
val DarkBorderViolet = DarkSlateBorder
val DarkTextPrimary = DarkSlateTextPrimary
val DarkTextSecondary = DarkSlateTextSecondary
