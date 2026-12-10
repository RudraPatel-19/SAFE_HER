package com.safeher.shared

import com.safeher.shared.design.SafeHerDesignTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesignTokensConsistencyTest {

    @Test
    fun canonicalHexMapMatchesAllOfficialSafeHerPaletteConstants() {
        val expected = mapOf(
            "primaryPurple" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.PRIMARY_PURPLE_HEX),
            "lightPurple" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.LIGHT_PURPLE_HEX),
            "deepPurple" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.DEEP_PURPLE_HEX),
            "purpleAccent" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.PURPLE_ACCENT_HEX),
            "vividPurple" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.VIVID_PURPLE_HEX),
            "royalPurpleDark" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.ROYAL_PURPLE_DARK_HEX),
            "mainLavender" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.MAIN_LAVENDER_HEX),
            "lightLavender" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.LIGHT_LAVENDER_HEX),
            "softLavender" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.SOFT_LAVENDER_HEX),
            "lavenderCard" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.LAVENDER_CARD_HEX),
            "lavenderMist" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.LAVENDER_MIST_HEX),
            "pureWhite" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.PURE_WHITE_HEX),
            "primaryText" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.PRIMARY_TEXT_HEX),
            "secondaryText" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.SECONDARY_TEXT_HEX),
            "mutedText" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.MUTED_TEXT_HEX),
            "primaryBorder" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.PRIMARY_BORDER_HEX),
            "lightLavenderBorder" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.LIGHT_LAVENDER_BORDER_HEX),
            "lavenderBorderStrong" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.LAVENDER_BORDER_STRONG_HEX),
            "activePurpleBorder" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.ACTIVE_PURPLE_BORDER_HEX),
            "emergencySos" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.EMERGENCY_SOS_HEX),
            "emergencySosDark" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.EMERGENCY_SOS_DARK_HEX),
            "emergencySosSoft" to SafeHerDesignTokens.toRgbHex(SafeHerDesignTokens.Colors.EMERGENCY_SOS_SOFT_HEX)
        )

        assertEquals(22, SafeHerDesignTokens.canonicalHexMap.size)
        for ((key, hex) in expected) {
            assertEquals(hex, SafeHerDesignTokens.canonicalHexMap[key], "Mismatch for token '$key'")
        }
    }

    @Test
    fun officialSafeHerPurpleLavenderWhiteHexValuesAreExact() {
        assertEquals("#8B45D8", SafeHerDesignTokens.canonicalHexMap["primaryPurple"])
        assertEquals("#A855E8", SafeHerDesignTokens.canonicalHexMap["lightPurple"])
        assertEquals("#673AB7", SafeHerDesignTokens.canonicalHexMap["deepPurple"])
        assertEquals("#9654D8", SafeHerDesignTokens.canonicalHexMap["purpleAccent"])
        assertEquals("#7C3AED", SafeHerDesignTokens.canonicalHexMap["vividPurple"])
        assertEquals("#4C1D95", SafeHerDesignTokens.canonicalHexMap["royalPurpleDark"])

        assertEquals("#F7F2FF", SafeHerDesignTokens.canonicalHexMap["mainLavender"])
        assertEquals("#F0E6FF", SafeHerDesignTokens.canonicalHexMap["lightLavender"])
        assertEquals("#F5EEFF", SafeHerDesignTokens.canonicalHexMap["softLavender"])
        assertEquals("#F3EAFF", SafeHerDesignTokens.canonicalHexMap["lavenderCard"])
        assertEquals("#E9DCFC", SafeHerDesignTokens.canonicalHexMap["lavenderMist"])

        assertEquals("#FFFFFF", SafeHerDesignTokens.canonicalHexMap["pureWhite"])
        assertEquals("#241B4B", SafeHerDesignTokens.canonicalHexMap["primaryText"])
        assertEquals("#777783", SafeHerDesignTokens.canonicalHexMap["secondaryText"])
        assertEquals("#A09BAA", SafeHerDesignTokens.canonicalHexMap["mutedText"])
        assertEquals("#E5E1EA", SafeHerDesignTokens.canonicalHexMap["primaryBorder"])
        assertEquals("#DCC9F4", SafeHerDesignTokens.canonicalHexMap["lightLavenderBorder"])
        assertEquals("#C4A6ED", SafeHerDesignTokens.canonicalHexMap["lavenderBorderStrong"])
        assertEquals("#8B45D8", SafeHerDesignTokens.canonicalHexMap["activePurpleBorder"])
        assertEquals("#E53935", SafeHerDesignTokens.canonicalHexMap["emergencySos"])

        // Deprecated legacy colors must not exist in the canonical palette
        val allValues = SafeHerDesignTokens.canonicalHexMap.values
        assertFalse(allValues.contains("#B57EDC"))
        assertFalse(allValues.contains("#8E5BBE"))
        assertFalse(allValues.contains("#130E1F"))
        assertFalse(allValues.contains("#4CAF50"))
        assertFalse(allValues.contains("#F59E0B"))
    }

    @Test
    fun lavenderAndPurpleTonalScalesAreStrictlyOrderedByLuminance() {
        val lavenderLuminances = SafeHerDesignTokens.LavenderScale.orderedHexSteps.map {
            SafeHerDesignTokens.Contrast.relativeLuminance(it)
        }
        assertEquals(7, lavenderLuminances.size)
        for (i in 0 until lavenderLuminances.lastIndex) {
            assertTrue(
                lavenderLuminances[i] > lavenderLuminances[i + 1],
                "Lavender scale step $i should be brighter than step ${i + 1}"
            )
        }

        val purpleLuminances = SafeHerDesignTokens.PurpleScale.orderedHexSteps.map {
            SafeHerDesignTokens.Contrast.relativeLuminance(it)
        }
        assertEquals(6, purpleLuminances.size)
        for (i in 0 until purpleLuminances.lastIndex) {
            assertTrue(
                purpleLuminances[i] > purpleLuminances[i + 1],
                "Purple scale step $i should be brighter than step ${i + 1}"
            )
        }
    }

    @Test
    fun primaryTextAndPurpleButtonsMeetWcagAAContrastStandards() {
        assertTrue(
            SafeHerDesignTokens.Contrast.meetsWcagAA(
                SafeHerDesignTokens.Colors.PRIMARY_TEXT_HEX,
                SafeHerDesignTokens.Colors.MAIN_LAVENDER_HEX
            )
        )
        assertTrue(
            SafeHerDesignTokens.Contrast.meetsWcagAA(
                SafeHerDesignTokens.Colors.PURE_WHITE_HEX,
                SafeHerDesignTokens.Colors.PRIMARY_PURPLE_HEX
            )
        )
        assertTrue(
            SafeHerDesignTokens.Contrast.meetsWcagAA(
                SafeHerDesignTokens.Colors.PURE_WHITE_HEX,
                SafeHerDesignTokens.Colors.DEEP_PURPLE_HEX
            )
        )
        assertTrue(
            SafeHerDesignTokens.Contrast.meetsWcagAA(
                SafeHerDesignTokens.Colors.ROYAL_PURPLE_DARK_HEX,
                SafeHerDesignTokens.Colors.LAVENDER_CARD_HEX
            )
        )
    }

    @Test
    fun radiusAndSpacingScaleMatchMaterial3AndSwiftUiTokens() {
        assertEquals(12, SafeHerDesignTokens.Radius.SMALL_DP)
        assertEquals(16, SafeHerDesignTokens.Radius.MEDIUM_DP)
        assertEquals(22, SafeHerDesignTokens.Radius.LARGE_DP)
        assertEquals(28, SafeHerDesignTokens.Radius.EXTRA_LARGE_DP)

        assertEquals(4, SafeHerDesignTokens.Spacing.XS_DP)
        assertEquals(8, SafeHerDesignTokens.Spacing.SM_DP)
        assertEquals(12, SafeHerDesignTokens.Spacing.MD_DP)
        assertEquals(16, SafeHerDesignTokens.Spacing.LG_DP)
        assertEquals(20, SafeHerDesignTokens.Spacing.XL_DP)
        assertEquals(24, SafeHerDesignTokens.Spacing.XXL_DP)
    }
}
