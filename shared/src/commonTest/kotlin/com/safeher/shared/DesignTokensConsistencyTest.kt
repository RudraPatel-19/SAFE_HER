package com.safeher.shared

import com.safeher.shared.design.SafeHerDesignTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DesignTokensConsistencyTest {

    private fun Long.toRgbHexString(): String {
        val rgb = (this and 0xFFFFFFL).toInt()
        return "#" + rgb.toString(16).uppercase().padStart(6, '0')
    }

    @Test
    fun canonicalHexMapMatchesAllOfficialSafeHerPaletteConstants() {
        val expected = mapOf(
            "primaryPurple" to SafeHerDesignTokens.Colors.PRIMARY_PURPLE_HEX.toRgbHexString(),
            "lightPurple" to SafeHerDesignTokens.Colors.LIGHT_PURPLE_HEX.toRgbHexString(),
            "deepPurple" to SafeHerDesignTokens.Colors.DEEP_PURPLE_HEX.toRgbHexString(),
            "purpleAccent" to SafeHerDesignTokens.Colors.PURPLE_ACCENT_HEX.toRgbHexString(),
            "mainLavender" to SafeHerDesignTokens.Colors.MAIN_LAVENDER_HEX.toRgbHexString(),
            "lightLavender" to SafeHerDesignTokens.Colors.LIGHT_LAVENDER_HEX.toRgbHexString(),
            "softLavender" to SafeHerDesignTokens.Colors.SOFT_LAVENDER_HEX.toRgbHexString(),
            "lavenderCard" to SafeHerDesignTokens.Colors.LAVENDER_CARD_HEX.toRgbHexString(),
            "pureWhite" to SafeHerDesignTokens.Colors.PURE_WHITE_HEX.toRgbHexString(),
            "primaryText" to SafeHerDesignTokens.Colors.PRIMARY_TEXT_HEX.toRgbHexString(),
            "secondaryText" to SafeHerDesignTokens.Colors.SECONDARY_TEXT_HEX.toRgbHexString(),
            "mutedText" to SafeHerDesignTokens.Colors.MUTED_TEXT_HEX.toRgbHexString(),
            "primaryBorder" to SafeHerDesignTokens.Colors.PRIMARY_BORDER_HEX.toRgbHexString(),
            "lightLavenderBorder" to SafeHerDesignTokens.Colors.LIGHT_LAVENDER_BORDER_HEX.toRgbHexString(),
            "activePurpleBorder" to SafeHerDesignTokens.Colors.ACTIVE_PURPLE_BORDER_HEX.toRgbHexString(),
            "emergencySos" to SafeHerDesignTokens.Colors.EMERGENCY_SOS_HEX.toRgbHexString(),
            "emergencySosDark" to SafeHerDesignTokens.Colors.EMERGENCY_SOS_DARK_HEX.toRgbHexString(),
            "emergencySosSoft" to SafeHerDesignTokens.Colors.EMERGENCY_SOS_SOFT_HEX.toRgbHexString()
        )

        assertEquals(18, SafeHerDesignTokens.canonicalHexMap.size)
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
        assertEquals("#F7F2FF", SafeHerDesignTokens.canonicalHexMap["mainLavender"])
        assertEquals("#F0E6FF", SafeHerDesignTokens.canonicalHexMap["lightLavender"])
        assertEquals("#F5EEFF", SafeHerDesignTokens.canonicalHexMap["softLavender"])
        assertEquals("#F3EAFF", SafeHerDesignTokens.canonicalHexMap["lavenderCard"])
        assertEquals("#FFFFFF", SafeHerDesignTokens.canonicalHexMap["pureWhite"])
        assertEquals("#241B4B", SafeHerDesignTokens.canonicalHexMap["primaryText"])
        assertEquals("#777783", SafeHerDesignTokens.canonicalHexMap["secondaryText"])
        assertEquals("#A09BAA", SafeHerDesignTokens.canonicalHexMap["mutedText"])
        assertEquals("#E5E1EA", SafeHerDesignTokens.canonicalHexMap["primaryBorder"])
        assertEquals("#DCC9F4", SafeHerDesignTokens.canonicalHexMap["lightLavenderBorder"])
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
