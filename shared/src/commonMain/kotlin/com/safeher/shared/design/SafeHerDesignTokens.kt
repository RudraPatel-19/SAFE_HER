package com.safeher.shared.design

/**
 * Canonical SafeHer Cross-Platform Design System Tokens.
 *
 * Official Purple-Lavender-White Brand System (Single Source of Truth for Android & iOS):
 * - Primary Purple Colors: #8B45D8, #A855E8, #673AB7, #9654D8
 * - Lavender Backgrounds:  #F7F2FF, #F0E6FF, #F5EEFF, #F3EAFF
 * - White Surface:         #FFFFFF
 * - Text Hierarchy:        #241B4B (Primary), #777783 (Secondary), #A09BAA (Muted)
 * - Borders & Dividers:    #E5E1EA (Primary), #DCC9F4 (Light Lavender), #8B45D8 (Active)
 * - Official Gradients:    #A855E8 -> #8B45D8 (Primary), #9654D8 -> #673AB7 (Deep)
 *
 * Android (`app/src/main/java/com/example/ui/theme/Color.kt`) and
 * iOS (`ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift`) mirror these exact HEX values 1:1.
 */
object SafeHerDesignTokens {

    object Colors {
        // A. Primary Purple Colors
        const val PRIMARY_PURPLE_HEX: Long = 0xFF8B45D8         // #8B45D8 Primary Purple
        const val LIGHT_PURPLE_HEX: Long = 0xFFA855E8           // #A855E8 Light Purple
        const val DEEP_PURPLE_HEX: Long = 0xFF673AB7            // #673AB7 Deep Purple
        const val PURPLE_ACCENT_HEX: Long = 0xFF9654D8          // #9654D8 Purple Accent

        // B. Lavender Background Colors
        const val MAIN_LAVENDER_HEX: Long = 0xFFF7F2FF          // #F7F2FF Main Lavender
        const val LIGHT_LAVENDER_HEX: Long = 0xFFF0E6FF         // #F0E6FF Light Lavender
        const val SOFT_LAVENDER_HEX: Long = 0xFFF5EEFF          // #F5EEFF Soft Lavender
        const val LAVENDER_CARD_HEX: Long = 0xFFF3EAFF          // #F3EAFF Lavender Card Background

        // C. White Colors
        const val PURE_WHITE_HEX: Long = 0xFFFFFFFF             // #FFFFFF Pure White

        // D. Text Colors
        const val PRIMARY_TEXT_HEX: Long = 0xFF241B4B           // #241B4B Primary Text (Dark Navy)
        const val SECONDARY_TEXT_HEX: Long = 0xFF777783         // #777783 Secondary Text
        const val MUTED_TEXT_HEX: Long = 0xFFA09BAA             // #A09BAA Muted Text

        // E. Border & Divider Colors
        const val PRIMARY_BORDER_HEX: Long = 0xFFE5E1EA         // #E5E1EA Primary Border
        const val LIGHT_LAVENDER_BORDER_HEX: Long = 0xFFDCC9F4  // #DCC9F4 Light Lavender Border
        const val ACTIVE_PURPLE_BORDER_HEX: Long = 0xFF8B45D8   // #8B45D8 Active Purple Border

        // Functional-Only Emergency SOS Red (strictly reserved for SOS & critical error clarity)
        const val EMERGENCY_SOS_HEX: Long = 0xFFE53935          // #E53935 Functional Emergency Red
        const val EMERGENCY_SOS_DARK_HEX: Long = 0xFFC62828     // #C62828 Deep Emergency Red
        const val EMERGENCY_SOS_SOFT_HEX: Long = 0xFFFDEDED     // #FDEDED Soft Emergency Tint

        // Canonical Aliases bound strictly to the Official SafeHer Palette
        const val PRIMARY_HEX: Long = PRIMARY_PURPLE_HEX
        const val SECONDARY_HEX: Long = LIGHT_PURPLE_HEX
        const val ACCENT_HEX: Long = DEEP_PURPLE_HEX
        const val PRIMARY_SOFT_HEX: Long = LAVENDER_CARD_HEX
        const val SECONDARY_DARK_HEX: Long = DEEP_PURPLE_HEX

        const val BACKGROUND_LIGHT_HEX: Long = MAIN_LAVENDER_HEX
        const val SURFACE_LIGHT_HEX: Long = SOFT_LAVENDER_HEX
        const val CARD_LIGHT_HEX: Long = PURE_WHITE_HEX
        const val BORDER_LIGHT_HEX: Long = PRIMARY_BORDER_HEX
        const val TEXT_PRIMARY_LIGHT_HEX: Long = PRIMARY_TEXT_HEX
        const val TEXT_SECONDARY_LIGHT_HEX: Long = SECONDARY_TEXT_HEX
        const val TEXT_MUTED_LIGHT_HEX: Long = MUTED_TEXT_HEX

        // Non-emergency status roles unified into the approved Purple-Lavender hierarchy
        const val SUCCESS_HEX: Long = PRIMARY_PURPLE_HEX
        const val SUCCESS_DARK_HEX: Long = DEEP_PURPLE_HEX
        const val SUCCESS_SOFT_HEX: Long = LAVENDER_CARD_HEX

        const val WARNING_HEX: Long = PURPLE_ACCENT_HEX
        const val WARNING_DARK_HEX: Long = DEEP_PURPLE_HEX
        const val WARNING_SOFT_HEX: Long = SOFT_LAVENDER_HEX
    }

    object Radius {
        const val SMALL_DP: Int = 12
        const val MEDIUM_DP: Int = 16
        const val LARGE_DP: Int = 22
        const val EXTRA_LARGE_DP: Int = 28
    }

    object Spacing {
        const val XS_DP: Int = 4
        const val SM_DP: Int = 8
        const val MD_DP: Int = 12
        const val LG_DP: Int = 16
        const val XL_DP: Int = 20
        const val XXL_DP: Int = 24
    }

    /**
     * Canonical RGB 6-digit hex strings (#RRGGBB) used for cross-platform parity verification.
     */
    val canonicalHexMap: Map<String, String> = mapOf(
        "primaryPurple" to "#8B45D8",
        "lightPurple" to "#A855E8",
        "deepPurple" to "#673AB7",
        "purpleAccent" to "#9654D8",
        "mainLavender" to "#F7F2FF",
        "lightLavender" to "#F0E6FF",
        "softLavender" to "#F5EEFF",
        "lavenderCard" to "#F3EAFF",
        "pureWhite" to "#FFFFFF",
        "primaryText" to "#241B4B",
        "secondaryText" to "#777783",
        "mutedText" to "#A09BAA",
        "primaryBorder" to "#E5E1EA",
        "lightLavenderBorder" to "#DCC9F4",
        "activePurpleBorder" to "#8B45D8",
        "emergencySos" to "#E53935",
        "emergencySosDark" to "#C62828",
        "emergencySosSoft" to "#FDEDED"
    )
}
