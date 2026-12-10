package com.safeher.shared.design

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Canonical SafeHer Cross-Platform Design System Tokens.
 *
 * Official Purple-Lavender-White Brand System (Single Source of Truth for Android & iOS):
 * - Purple Tonal Scale:    #A855E8 (300 Light) -> #9654D8 (400 Accent) -> #8B45D8 (500 Primary)
 *                          -> #7C3AED (600 Vivid) -> #673AB7 (700 Deep) -> #4C1D95 (800 Royal Dark)
 * - Lavender Tonal Scale:  #F7F2FF (50 Canvas) -> #F5EEFF (100 Soft) -> #F3EAFF (150 Card)
 *                          -> #F0E6FF (200 Light) -> #E9DCFC (300 Mist) -> #DCC9F4 (400 Border)
 *                          -> #C4A6ED (500 Strong Border)
 * - White Surface:         #FFFFFF
 * - Text Hierarchy:        #241B4B (Primary), #777783 (Secondary), #A09BAA (Muted)
 * - Borders & Dividers:    #E5E1EA (Primary), #DCC9F4 (Light Lavender), #C4A6ED (Strong Lavender), #8B45D8 (Active)
 * - Official Gradients:    #A855E8 -> #8B45D8 (Primary), #9654D8 -> #673AB7 (Deep),
 *                          #F7F2FF -> #F0E6FF (Lavender Ambient), #FFFFFF -> #F3EAFF (Soft Card)
 *
 * Machine-readable manifest: `shared/design-system/tokens.json`
 * Brand specification:       `shared/design-system/DESIGN_TOKENS.md`
 * Android Compose binding:   `app/src/main/java/com/example/ui/theme/Color.kt` & `Theme.kt`
 * iOS SwiftUI binding:       `ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift`
 */
object SafeHerDesignTokens {

    object Colors {
        // A. Primary & Extended Purple Palette
        const val PRIMARY_PURPLE_HEX: Long = 0xFF8B45D8          // #8B45D8 Primary Purple (500)
        const val LIGHT_PURPLE_HEX: Long = 0xFFA855E8            // #A855E8 Light Purple (300)
        const val DEEP_PURPLE_HEX: Long = 0xFF673AB7             // #673AB7 Deep Purple (700)
        const val PURPLE_ACCENT_HEX: Long = 0xFF9654D8           // #9654D8 Purple Accent (400)
        const val VIVID_PURPLE_HEX: Long = 0xFF7C3AED            // #7C3AED Vivid Purple (600)
        const val ROYAL_PURPLE_DARK_HEX: Long = 0xFF4C1D95       // #4C1D95 Royal Dark Purple (800)

        // B. Lavender Background & Surface Palette
        const val MAIN_LAVENDER_HEX: Long = 0xFFF7F2FF           // #F7F2FF Main Lavender Canvas (50)
        const val LIGHT_LAVENDER_HEX: Long = 0xFFF0E6FF          // #F0E6FF Light Lavender (200)
        const val SOFT_LAVENDER_HEX: Long = 0xFFF5EEFF           // #F5EEFF Soft Lavender (100)
        const val LAVENDER_CARD_HEX: Long = 0xFFF3EAFF           // #F3EAFF Lavender Card Background (150)
        const val LAVENDER_MIST_HEX: Long = 0xFFE9DCFC           // #E9DCFC Lavender Mist / Pressed Tint (300)

        // C. White Colors
        const val PURE_WHITE_HEX: Long = 0xFFFFFFFF              // #FFFFFF Pure White

        // D. Text Colors
        const val PRIMARY_TEXT_HEX: Long = 0xFF241B4B            // #241B4B Primary Text (Dark Navy)
        const val SECONDARY_TEXT_HEX: Long = 0xFF777783          // #777783 Secondary Text
        const val MUTED_TEXT_HEX: Long = 0xFFA09BAA              // #A09BAA Muted Text

        // E. Border & Divider Colors
        const val PRIMARY_BORDER_HEX: Long = 0xFFE5E1EA          // #E5E1EA Primary Border
        const val LIGHT_LAVENDER_BORDER_HEX: Long = 0xFFDCC9F4   // #DCC9F4 Light Lavender Border (400)
        const val LAVENDER_BORDER_STRONG_HEX: Long = 0xFFC4A6ED  // #C4A6ED Strong Lavender Border (500)
        const val ACTIVE_PURPLE_BORDER_HEX: Long = 0xFF8B45D8    // #8B45D8 Active Purple Border

        // Functional-Only Emergency SOS Red (strictly reserved for SOS & critical error clarity)
        const val EMERGENCY_SOS_HEX: Long = 0xFFE53935           // #E53935 Functional Emergency Red
        const val EMERGENCY_SOS_DARK_HEX: Long = 0xFFC62828      // #C62828 Deep Emergency Red
        const val EMERGENCY_SOS_SOFT_HEX: Long = 0xFFFDEDED      // #FDEDED Soft Emergency Tint

        // Canonical Aliases bound strictly to the Official SafeHer Palette
        const val PRIMARY_HEX: Long = PRIMARY_PURPLE_HEX
        const val SECONDARY_HEX: Long = LIGHT_PURPLE_HEX
        const val ACCENT_HEX: Long = DEEP_PURPLE_HEX
        const val PRIMARY_SOFT_HEX: Long = LAVENDER_CARD_HEX
        const val SECONDARY_DARK_HEX: Long = DEEP_PURPLE_HEX
        const val PRESSED_PURPLE_HEX: Long = ROYAL_PURPLE_DARK_HEX
        const val PRESSED_LAVENDER_HEX: Long = LAVENDER_MIST_HEX
        const val POLICE_MARKER_PURPLE_HEX: Long = VIVID_PURPLE_HEX
        const val HIGH_CONTRAST_PRIMARY_HEX: Long = DEEP_PURPLE_HEX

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

    /**
     * Ordered light-to-deep Lavender tonal scale for canvases, grouped containers, pressed states, and borders.
     */
    object LavenderScale {
        const val CANVAS_50: Long = Colors.MAIN_LAVENDER_HEX
        const val SOFT_100: Long = Colors.SOFT_LAVENDER_HEX
        const val CARD_150: Long = Colors.LAVENDER_CARD_HEX
        const val LIGHT_200: Long = Colors.LIGHT_LAVENDER_HEX
        const val MIST_300: Long = Colors.LAVENDER_MIST_HEX
        const val BORDER_400: Long = Colors.LIGHT_LAVENDER_BORDER_HEX
        const val BORDER_STRONG_500: Long = Colors.LAVENDER_BORDER_STRONG_HEX

        val orderedHexSteps: List<Long> = listOf(
            CANVAS_50,
            SOFT_100,
            CARD_150,
            LIGHT_200,
            MIST_300,
            BORDER_400,
            BORDER_STRONG_500
        )
    }

    /**
     * Ordered light-to-deep Purple tonal scale for primary actions, highlights, badges, and high-contrast states.
     */
    object PurpleScale {
        const val LIGHT_300: Long = Colors.LIGHT_PURPLE_HEX
        const val ACCENT_400: Long = Colors.PURPLE_ACCENT_HEX
        const val PRIMARY_500: Long = Colors.PRIMARY_PURPLE_HEX
        const val VIVID_600: Long = Colors.VIVID_PURPLE_HEX
        const val DEEP_700: Long = Colors.DEEP_PURPLE_HEX
        const val ROYAL_DARK_800: Long = Colors.ROYAL_PURPLE_DARK_HEX

        val orderedHexSteps: List<Long> = listOf(
            LIGHT_300,
            ACCENT_400,
            PRIMARY_500,
            VIVID_600,
            DEEP_700,
            ROYAL_DARK_800
        )
    }

    /**
     * Canonical SafeHer gradient stop pairs mirrored across Compose and SwiftUI.
     */
    object Gradients {
        const val PRIMARY_START_HEX: Long = Colors.LIGHT_PURPLE_HEX
        const val PRIMARY_END_HEX: Long = Colors.PRIMARY_PURPLE_HEX

        const val DEEP_START_HEX: Long = Colors.PURPLE_ACCENT_HEX
        const val DEEP_END_HEX: Long = Colors.DEEP_PURPLE_HEX

        const val LAVENDER_AMBIENT_START_HEX: Long = Colors.MAIN_LAVENDER_HEX
        const val LAVENDER_AMBIENT_END_HEX: Long = Colors.LIGHT_LAVENDER_HEX

        const val SOFT_CARD_START_HEX: Long = Colors.PURE_WHITE_HEX
        const val SOFT_CARD_END_HEX: Long = Colors.LAVENDER_CARD_HEX
    }

    /**
     * Standardized brand shadow and overlay opacity ratios.
     */
    object Elevation {
        const val CARD_SHADOW_ALPHA: Float = 0.08f
        const val CHIP_SHADOW_ALPHA: Float = 0.12f
        const val PURPLE_SHADOW_ALPHA: Float = 0.18f
        const val BORDER_SUBTLE_ALPHA: Float = 0.28f
        const val SCRIM_ALPHA: Float = 0.45f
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
     * WCAG 2.1 luminance & contrast ratio helpers for cross-platform accessibility checks.
     */
    object Contrast {
        const val WCAG_AA_NORMAL_TEXT: Double = 4.5
        const val WCAG_AA_LARGE_TEXT_OR_UI: Double = 3.0
        const val WCAG_AAA_NORMAL_TEXT: Double = 7.0

        fun relativeLuminance(argbHex: Long): Double {
            val r = linearize(((argbHex shr 16) and 0xFF) / 255.0)
            val g = linearize(((argbHex shr 8) and 0xFF) / 255.0)
            val b = linearize((argbHex and 0xFF) / 255.0)
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }

        fun contrastRatio(foregroundHex: Long, backgroundHex: Long): Double {
            val l1 = relativeLuminance(foregroundHex)
            val l2 = relativeLuminance(backgroundHex)
            val lighter = max(l1, l2)
            val darker = min(l1, l2)
            return (lighter + 0.05) / (darker + 0.05)
        }

        fun meetsWcagAA(foregroundHex: Long, backgroundHex: Long): Boolean =
            contrastRatio(foregroundHex, backgroundHex) >= WCAG_AA_NORMAL_TEXT

        fun meetsWcagLargeText(foregroundHex: Long, backgroundHex: Long): Boolean =
            contrastRatio(foregroundHex, backgroundHex) >= WCAG_AA_LARGE_TEXT_OR_UI

        private fun linearize(channel: Double): Double =
            if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
    }

    /**
     * Formats a 32-bit ARGB hex Long into a canonical `#RRGGBB` uppercase string.
     */
    fun toRgbHex(argbHex: Long): String {
        val rgb = (argbHex and 0xFFFFFFL).toInt()
        return "#" + rgb.toString(16).uppercase().padStart(6, '0')
    }

    val purplePaletteHexMap: Map<String, String> = mapOf(
        "lightPurple" to "#A855E8",
        "purpleAccent" to "#9654D8",
        "primaryPurple" to "#8B45D8",
        "vividPurple" to "#7C3AED",
        "deepPurple" to "#673AB7",
        "royalPurpleDark" to "#4C1D95"
    )

    val lavenderPaletteHexMap: Map<String, String> = mapOf(
        "mainLavender" to "#F7F2FF",
        "softLavender" to "#F5EEFF",
        "lavenderCard" to "#F3EAFF",
        "lightLavender" to "#F0E6FF",
        "lavenderMist" to "#E9DCFC",
        "lightLavenderBorder" to "#DCC9F4",
        "lavenderBorderStrong" to "#C4A6ED"
    )

    /**
     * Canonical RGB 6-digit hex strings (#RRGGBB) used for cross-platform parity verification.
     */
    val canonicalHexMap: Map<String, String> = mapOf(
        "primaryPurple" to "#8B45D8",
        "lightPurple" to "#A855E8",
        "deepPurple" to "#673AB7",
        "purpleAccent" to "#9654D8",
        "vividPurple" to "#7C3AED",
        "royalPurpleDark" to "#4C1D95",
        "mainLavender" to "#F7F2FF",
        "lightLavender" to "#F0E6FF",
        "softLavender" to "#F5EEFF",
        "lavenderCard" to "#F3EAFF",
        "lavenderMist" to "#E9DCFC",
        "pureWhite" to "#FFFFFF",
        "primaryText" to "#241B4B",
        "secondaryText" to "#777783",
        "mutedText" to "#A09BAA",
        "primaryBorder" to "#E5E1EA",
        "lightLavenderBorder" to "#DCC9F4",
        "lavenderBorderStrong" to "#C4A6ED",
        "activePurpleBorder" to "#8B45D8",
        "emergencySos" to "#E53935",
        "emergencySosDark" to "#C62828",
        "emergencySosSoft" to "#FDEDED"
    )
}
