package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.safeher.shared.design.SafeHerDesignTokens

// =============================================================================
// Official SafeHer Purple-Lavender-White Design System Palette
// Bound 1:1 to shared SafeHerDesignTokens (Single Source of Truth for Android & iOS)
//
// Primary Purple: #8B45D8 | Light Purple: #A855E8 | Deep Purple: #673AB7 | Accent: #9654D8
// Lavender Canvas: #F7F2FF | Light Lavender: #F0E6FF | Soft: #F5EEFF | Card: #F3EAFF
// Pure White: #FFFFFF | Primary Text: #241B4B | Secondary: #777783 | Muted: #A09BAA
// Borders: #E5E1EA (Primary) | #DCC9F4 (Light Lavender) | #8B45D8 (Active)
// =============================================================================

// A. Official Primary Purple Colors
val PrimaryPurple = Color(SafeHerDesignTokens.Colors.PRIMARY_PURPLE_HEX)             // #8B45D8
val LightPurple = Color(SafeHerDesignTokens.Colors.LIGHT_PURPLE_HEX)                 // #A855E8
val DeepPurple = Color(SafeHerDesignTokens.Colors.DEEP_PURPLE_HEX)                   // #673AB7
val PurpleAccent = Color(SafeHerDesignTokens.Colors.PURPLE_ACCENT_HEX)               // #9654D8

// B. Official Lavender Background Colors
val MainLavender = Color(SafeHerDesignTokens.Colors.MAIN_LAVENDER_HEX)               // #F7F2FF
val LightLavenderBg = Color(SafeHerDesignTokens.Colors.LIGHT_LAVENDER_HEX)           // #F0E6FF
val SoftLavender = Color(SafeHerDesignTokens.Colors.SOFT_LAVENDER_HEX)               // #F5EEFF
val LavenderCardBg = Color(SafeHerDesignTokens.Colors.LAVENDER_CARD_HEX)             // #F3EAFF

// C. Official White Surface
val PureWhite = Color(SafeHerDesignTokens.Colors.PURE_WHITE_HEX)                     // #FFFFFF

// D. Official Text Colors
val PrimaryNavyText = Color(SafeHerDesignTokens.Colors.PRIMARY_TEXT_HEX)             // #241B4B
val SecondaryGrayText = Color(SafeHerDesignTokens.Colors.SECONDARY_TEXT_HEX)         // #777783
val MutedLavenderText = Color(SafeHerDesignTokens.Colors.MUTED_TEXT_HEX)             // #A09BAA

// E. Official Border & Divider Colors
val PrimaryBorder = Color(SafeHerDesignTokens.Colors.PRIMARY_BORDER_HEX)             // #E5E1EA
val LightLavenderBorder = Color(SafeHerDesignTokens.Colors.LIGHT_LAVENDER_BORDER_HEX)// #DCC9F4
val ActivePurpleBorder = Color(SafeHerDesignTokens.Colors.ACTIVE_PURPLE_BORDER_HEX)  // #8B45D8

// Official SafeHer Gradients
val SafeHerPrimaryGradient = listOf(LightPurple, PrimaryPurple)                      // #A855E8 -> #8B45D8
val SafeHerDeepGradient = listOf(PurpleAccent, DeepPurple)                           // #9654D8 -> #673AB7

// Core Brand Aliases (mapped strictly to the Official SafeHer Palette)
val BrandPrimary = PrimaryPurple                                                     // #8B45D8
val BrandPrimaryLight = LightPurple                                                  // #A855E8
val BrandPrimaryDark = DeepPurple                                                    // #673AB7
val BrandPrimarySoft = LavenderCardBg                                                // #F3EAFF
val BrandPrimaryBorder = LightLavenderBorder                                         // #DCC9F4

val BrandSecondary = PurpleAccent                                                    // #9654D8
val BrandSecondaryDark = DeepPurple                                                  // #673AB7
val BrandSecondarySoft = MainLavender                                                // #F7F2FF

// Unified Purple-Lavender Status Tokens (no off-brand green/amber decorative themes)
val BrandSuccess = PrimaryPurple                                                     // #8B45D8
val BrandSuccessDark = DeepPurple                                                    // #673AB7
val BrandSuccessSoft = LavenderCardBg                                                // #F3EAFF

val BrandWarning = PurpleAccent                                                      // #9654D8
val BrandWarningDark = DeepPurple                                                    // #673AB7
val BrandWarningSoft = SoftLavender                                                  // #F5EEFF

// Functional-Only Emergency SOS Red (strictly for SOS actions & critical error states)
val BrandEmergency = Color(SafeHerDesignTokens.Colors.EMERGENCY_SOS_HEX)             // #E53935
val BrandEmergencyDark = Color(SafeHerDesignTokens.Colors.EMERGENCY_SOS_DARK_HEX)    // #C62828
val BrandEmergencySoft = Color(SafeHerDesignTokens.Colors.EMERGENCY_SOS_SOFT_HEX)    // #FDEDED

// Unified Surface & Typography Aliases
val LavenderCanvas = MainLavender                                                    // #F7F2FF
val LightLavender = LightLavenderBg                                                  // #F0E6FF
val SurfaceWhite = PureWhite                                                         // #FFFFFF
val LavenderSurfaceMuted = SoftLavender                                              // #F5EEFF
val LavenderHairlineBorder = PrimaryBorder                                           // #E5E1EA
val DarkNavyText = PrimaryNavyText                                                   // #241B4B

// Screen Semantic Aliases (100% consistent across all screens)
val SlateCanvas = MainLavender
val SlateSurfaceMuted = SoftLavender
val SlateBorder = PrimaryBorder
val SlateTextPrimary = PrimaryNavyText
val SlateTextSecondary = SecondaryGrayText
val SlateTextMuted = MutedLavenderText

val LavenderMist = LightLavenderBg
val LavenderSurfaceTint = LavenderCardBg
val LavenderChipBg = LavenderCardBg
val CardWhite = PureWhite
val CardBorderLavender = LightLavenderBorder
val InputBorderLavender = PrimaryBorder

val RoyalViolet = PrimaryPurple
val RoyalVioletLight = LightPurple
val RoyalVioletDark = DeepPurple
val RoyalVioletDeep = DeepPurple
val VioletGlow = LightLavenderBg

val MidnightIndigo = PrimaryNavyText
val SlateLavender = SecondaryGrayText
val MutedLilacText = MutedLavenderText

val SosCrimson = BrandEmergency
val SosCrimsonDark = BrandEmergencyDark
val SosCrimsonSoft = BrandEmergencySoft

val SafeEmerald = PrimaryPurple
val SafeEmeraldSoft = LavenderCardBg

val AmberWarn = PurpleAccent
val AmberWarnSoft = SoftLavender

val CommunityBlue = DeepPurple
val CommunityBlueSoft = LavenderCardBg

// Map Vector Surface Colors (Soft Lavender-Neutral Cartography)
val MapBaseBg = MainLavender
val MapParkSage = LightLavenderBg
val MapWaterMist = LavenderCardBg
val MapBlockNeutral = SoftLavender
