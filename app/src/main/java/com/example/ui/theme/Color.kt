package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.safeher.shared.design.SafeHerDesignTokens

// =============================================================================
// Official SafeHer Purple-Lavender-White Design System Palette
// Bound 1:1 to shared SafeHerDesignTokens (Single Source of Truth for Android & iOS)
//
// Purple Scale:    #A855E8 (300) | #9654D8 (400) | #8B45D8 (500) | #7C3AED (600) | #673AB7 (700) | #4C1D95 (800)
// Lavender Scale:  #F7F2FF (50)  | #F5EEFF (100) | #F3EAFF (150) | #F0E6FF (200) | #E9DCFC (300) | #DCC9F4 (400) | #C4A6ED (500)
// Pure White:      #FFFFFF | Primary Text: #241B4B | Secondary: #777783 | Muted: #A09BAA
// Borders:         #E5E1EA (Primary) | #DCC9F4 (Light Lavender) | #C4A6ED (Strong Lavender) | #8B45D8 (Active)
// =============================================================================

// A. Official Primary & Extended Purple Colors
val PrimaryPurple = Color(SafeHerDesignTokens.Colors.PRIMARY_PURPLE_HEX)             // #8B45D8
val LightPurple = Color(SafeHerDesignTokens.Colors.LIGHT_PURPLE_HEX)                 // #A855E8
val DeepPurple = Color(SafeHerDesignTokens.Colors.DEEP_PURPLE_HEX)                   // #673AB7
val PurpleAccent = Color(SafeHerDesignTokens.Colors.PURPLE_ACCENT_HEX)               // #9654D8
val VividPurple = Color(SafeHerDesignTokens.Colors.VIVID_PURPLE_HEX)                 // #7C3AED
val RoyalPurpleDark = Color(SafeHerDesignTokens.Colors.ROYAL_PURPLE_DARK_HEX)        // #4C1D95

// B. Official Lavender Background & Surface Colors
val MainLavender = Color(SafeHerDesignTokens.Colors.MAIN_LAVENDER_HEX)               // #F7F2FF
val LightLavenderBg = Color(SafeHerDesignTokens.Colors.LIGHT_LAVENDER_HEX)           // #F0E6FF
val SoftLavender = Color(SafeHerDesignTokens.Colors.SOFT_LAVENDER_HEX)               // #F5EEFF
val LavenderCardBg = Color(SafeHerDesignTokens.Colors.LAVENDER_CARD_HEX)             // #F3EAFF
val LavenderHoverBg = Color(SafeHerDesignTokens.Colors.LAVENDER_MIST_HEX)            // #E9DCFC

// C. Official White Surface
val PureWhite = Color(SafeHerDesignTokens.Colors.PURE_WHITE_HEX)                     // #FFFFFF

// D. Official Text Colors
val PrimaryNavyText = Color(SafeHerDesignTokens.Colors.PRIMARY_TEXT_HEX)             // #241B4B
val SecondaryGrayText = Color(SafeHerDesignTokens.Colors.SECONDARY_TEXT_HEX)         // #777783
val MutedLavenderText = Color(SafeHerDesignTokens.Colors.MUTED_TEXT_HEX)             // #A09BAA

// E. Official Border & Divider Colors
val PrimaryBorder = Color(SafeHerDesignTokens.Colors.PRIMARY_BORDER_HEX)             // #E5E1EA
val LightLavenderBorder = Color(SafeHerDesignTokens.Colors.LIGHT_LAVENDER_BORDER_HEX)// #DCC9F4
val LavenderBorderStrong = Color(SafeHerDesignTokens.Colors.LAVENDER_BORDER_STRONG_HEX)// #C4A6ED
val ActivePurpleBorder = Color(SafeHerDesignTokens.Colors.ACTIVE_PURPLE_BORDER_HEX)  // #8B45D8

// Official SafeHer Gradients (bound 1:1 to SafeHerDesignTokens.Gradients)
val SafeHerPrimaryGradient = listOf(
    Color(SafeHerDesignTokens.Gradients.PRIMARY_START_HEX),
    Color(SafeHerDesignTokens.Gradients.PRIMARY_END_HEX)
)                                                                                    // #A855E8 -> #8B45D8
val SafeHerDeepGradient = listOf(
    Color(SafeHerDesignTokens.Gradients.DEEP_START_HEX),
    Color(SafeHerDesignTokens.Gradients.DEEP_END_HEX)
)                                                                                    // #9654D8 -> #673AB7
val SafeHerLavenderAmbientGradient = listOf(
    Color(SafeHerDesignTokens.Gradients.LAVENDER_AMBIENT_START_HEX),
    Color(SafeHerDesignTokens.Gradients.LAVENDER_AMBIENT_END_HEX)
)                                                                                    // #F7F2FF -> #F0E6FF
val SafeHerSoftCardGradient = listOf(
    Color(SafeHerDesignTokens.Gradients.SOFT_CARD_START_HEX),
    Color(SafeHerDesignTokens.Gradients.SOFT_CARD_END_HEX)
)                                                                                    // #FFFFFF -> #F3EAFF

// Core Brand Aliases (mapped strictly to the Official SafeHer Palette)
val BrandPrimary = PrimaryPurple                                                     // #8B45D8
val BrandPrimaryLight = LightPurple                                                  // #A855E8
val BrandPrimaryDark = DeepPurple                                                    // #673AB7
val BrandPrimaryPressed = RoyalPurpleDark                                            // #4C1D95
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
val RoyalVioletDeep = RoyalPurpleDark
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

// Functional Safety Zone Map Overlay & Risk Classification Colors
// Strictly used for map safety zone overlays, legends, and risk badges
val SafetyZoneGreen = Color(0xFF16A34A)
val SafetyZoneGreenSoft = Color(0xFFDCFCE7)
val SafetyZoneModerate = Color(0xFFF59E0B)
val SafetyZoneModerateSoft = Color(0xFFFEF3C7)
val SafetyZoneOrange = Color(0xFFEA580C)
val SafetyZoneRed = Color(0xFFDC2626)
val SafetyZoneRedSoft = Color(0xFFFEE2E2)
val SafetyZoneGrey = Color(0xFF64748B)
val SafetyZoneGreySoft = Color(0xFFF1F5F9)
val EmergencyServiceBlue = Color(0xFF2563EB)

