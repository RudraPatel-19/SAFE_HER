package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Master SafeHer Design System Palette (matched to Login, Guardian Setup & OTP Verification references)
val LavenderCanvas = Color(0xFFF7F2FF)       // Primary soft lavender canvas
val LavenderMist = Color(0xFFF7F2FF)         // Soft lavender section tint
val LavenderSurfaceTint = Color(0xFFF0E6FF)  // Light lavender badge, circle & pill fill
val LavenderChipBg = Color(0xFFF0E6FF)       // Light lavender chip fill
val CardWhite = Color(0xFFFFFFFF)            // Crisp white card & input surface
val CardBorderLavender = Color(0xFFE5E1EA)   // Thin light gray-lavender card border
val InputBorderLavender = Color(0xFFE5E1EA)  // Thin light gray-lavender input border

// Primary SafeHer Purple Brand Family (#A855E8 -> #8B45D8 gradient + #673AB7 deep)
val RoyalViolet = Color(0xFF8B45D8)          // Primary Purple
val RoyalVioletLight = Color(0xFFA855E8)     // Light Purple (Gradient Start)
val RoyalVioletDark = Color(0xFF673AB7)      // Deep Purple
val RoyalVioletDeep = Color(0xFF5A2CA0)      // Deep Purple Accent
val VioletGlow = Color(0xFFDEC9FA)           // Soft lavender halo / border highlight

// Signature primary button & highlight gradient (#A855E8 -> #8B45D8)
val SafeHerPrimaryGradient = listOf(RoyalVioletLight, RoyalViolet)

// Typography Neutrals (Dark Navy headings + Secondary Gray body text)
val MidnightIndigo = Color(0xFF241B4B)       // Dark Navy Headings & Primary Text
val SlateLavender = Color(0xFF777783)        // Secondary Gray Text
val MutedLilacText = Color(0xFF9694A3)       // Placeholder & subtle muted text

// Semantic Safety Accent Colors (kept restrained and harmonious for SOS & status indicators)
val SosCrimson = Color(0xFFE5252A)
val SosCrimsonDark = Color(0xFFC01B20)
val SosCrimsonSoft = Color(0xFFFEECEC)

val SafeEmerald = Color(0xFF16A34A)
val SafeEmeraldSoft = Color(0xFFE9F9EF)

val AmberWarn = Color(0xFFD97706)
val AmberWarnSoft = Color(0xFFFEF5E6)

val CommunityBlue = Color(0xFF673AB7)
val CommunityBlueSoft = Color(0xFFF0E6FF)

// Map Vector Surface Colors (kept natural and readable for route navigation)
val MapBaseBg = Color(0xFFF5F6FA)
val MapParkSage = Color(0xFFE3F2E7)
val MapWaterMist = Color(0xFFE2EEFA)
val MapBlockNeutral = Color(0xFFECEEF6)

// Optional Dark theme counterparts preserving SafeHer purple identity
val DarkLavenderBg = Color(0xFF141026)
val DarkLavenderSurface = Color(0xFF1D1736)
val DarkLavenderCard = Color(0xFF272047)
val DarkBorderViolet = Color(0xFF3E3369)
val DarkTextPrimary = Color(0xFFF7F2FF)
val DarkTextSecondary = Color(0xFFBDB6D6)
