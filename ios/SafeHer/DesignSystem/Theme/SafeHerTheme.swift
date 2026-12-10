import SwiftUI
import UIKit

/// SafeHer Official Purple-Lavender-White iOS Design System Theme.
/// Mirrors `shared/src/commonMain/kotlin/com/safeher/shared/design/SafeHerDesignTokens.kt`,
/// `shared/design-system/tokens.json`, and Android `app/src/main/java/com/example/ui/theme/Color.kt` 1:1.
///
/// Enforces the single unified light Purple-Lavender-White visual identity across every screen.
enum SafeHerTheme {
    // MARK: - Canonical HEX Values (1:1 Android & KMP Reference)
    enum Hex {
        // A. Primary & Extended Purple Colors (300 -> 800 Tonal Scale)
        static let primaryPurple: UInt = 0x8B45D8        // #8B45D8 Primary Purple (500)
        static let lightPurple: UInt = 0xA855E8          // #A855E8 Light Purple (300)
        static let deepPurple: UInt = 0x673AB7           // #673AB7 Deep Purple (700)
        static let purpleAccent: UInt = 0x9654D8         // #9654D8 Purple Accent (400)
        static let vividPurple: UInt = 0x7C3AED          // #7C3AED Vivid Purple (600)
        static let royalPurpleDark: UInt = 0x4C1D95      // #4C1D95 Royal Dark Purple (800)

        // B. Lavender Background & Surface Colors (50 -> 300 Tonal Scale)
        static let mainLavender: UInt = 0xF7F2FF         // #F7F2FF Main Lavender (50)
        static let lightLavender: UInt = 0xF0E6FF        // #F0E6FF Light Lavender (200)
        static let softLavender: UInt = 0xF5EEFF         // #F5EEFF Soft Lavender (100)
        static let lavenderCard: UInt = 0xF3EAFF         // #F3EAFF Lavender Card Background (150)
        static let lavenderMist: UInt = 0xE9DCFC         // #E9DCFC Lavender Mist / Pressed Tint (300)

        // C. White Surface
        static let pureWhite: UInt = 0xFFFFFF            // #FFFFFF Pure White

        // D. Text Colors
        static let primaryText: UInt = 0x241B4B          // #241B4B Primary Text (Dark Navy)
        static let secondaryText: UInt = 0x777783        // #777783 Secondary Text
        static let mutedText: UInt = 0xA09BAA            // #A09BAA Muted Text

        // E. Border & Divider Colors
        static let primaryBorder: UInt = 0xE5E1EA        // #E5E1EA Primary Border
        static let lightLavenderBorder: UInt = 0xDCC9F4  // #DCC9F4 Light Lavender Border (400)
        static let lavenderBorderStrong: UInt = 0xC4A6ED // #C4A6ED Strong Lavender Border (500)
        static let activePurpleBorder: UInt = 0x8B45D8   // #8B45D8 Active Purple Border

        // Functional-Only Emergency SOS Red (strictly for SOS & critical errors)
        static let emergencySos: UInt = 0xE53935         // #E53935
        static let emergencySosDark: UInt = 0xC62828     // #C62828
        static let emergencySosSoft: UInt = 0xFDEDED     // #FDEDED
    }

    // MARK: - Official Primary & Extended Purple Palette
    static let primaryPurple = Color(hex: Hex.primaryPurple)               // #8B45D8
    static let lightPurple = Color(hex: Hex.lightPurple)                   // #A855E8
    static let deepPurple = Color(hex: Hex.deepPurple)                     // #673AB7
    static let purpleAccent = Color(hex: Hex.purpleAccent)                 // #9654D8
    static let vividPurple = Color(hex: Hex.vividPurple)                   // #7C3AED
    static let royalPurpleDark = Color(hex: Hex.royalPurpleDark)           // #4C1D95

    // MARK: - Official Lavender Backgrounds & White Surface
    static let mainLavender = Color(hex: Hex.mainLavender)                 // #F7F2FF
    static let lightLavenderBg = Color(hex: Hex.lightLavender)             // #F0E6FF
    static let softLavender = Color(hex: Hex.softLavender)                 // #F5EEFF
    static let lavenderCard = Color(hex: Hex.lavenderCard)                 // #F3EAFF
    static let lavenderMist = Color(hex: Hex.lavenderMist)                 // #E9DCFC
    static let pureWhite = Color(hex: Hex.pureWhite)                       // #FFFFFF

    // MARK: - Official Text Colors
    static let primaryText = Color(hex: Hex.primaryText)                   // #241B4B
    static let secondaryText = Color(hex: Hex.secondaryText)               // #777783
    static let mutedText = Color(hex: Hex.mutedText)                       // #A09BAA

    // MARK: - Official Border & Divider Colors
    static let primaryBorder = Color(hex: Hex.primaryBorder)               // #E5E1EA
    static let lightLavenderBorder = Color(hex: Hex.lightLavenderBorder)   // #DCC9F4
    static let lavenderBorderStrong = Color(hex: Hex.lavenderBorderStrong) // #C4A6ED
    static let activePurpleBorder = Color(hex: Hex.activePurpleBorder)     // #8B45D8

    // MARK: - Official SafeHer Gradients
    /// Primary Button & Emblem Gradient (#A855E8 -> #8B45D8)
    static let primaryGradient = LinearGradient(
        colors: [lightPurple, primaryPurple],
        startPoint: .leading,
        endPoint: .trailing
    )

    /// Deep Purple Emphasis Gradient (#9654D8 -> #673AB7)
    static let deepGradient = LinearGradient(
        colors: [purpleAccent, deepPurple],
        startPoint: .leading,
        endPoint: .trailing
    )

    /// Soft Lavender Ambient Backdrop Gradient (#F7F2FF -> #F0E6FF)
    static let lavenderAmbientGradient = LinearGradient(
        colors: [mainLavender, lightLavenderBg],
        startPoint: .top,
        endPoint: .bottom
    )

    /// Elevated Lavender Card Gradient (#FFFFFF -> #F3EAFF)
    static let softCardGradient = LinearGradient(
        colors: [pureWhite, lavenderCard],
        startPoint: .topLeading,
        endPoint: .bottomTrailing
    )

    // MARK: - Brand Compatibility Aliases (100% mapped to Official Palette)
    static let primaryLavender = primaryPurple
    static let lightLavender = lightLavenderBg
    static let darkLavender = primaryPurple
    static let secondaryDark = deepPurple
    static let pressedPurple = royalPurpleDark
    static let primarySoft = lavenderCard

    // MARK: - Semantic Safety Status Colors (Purple-Lavender Hierarchy + Functional SOS Red)
    static let emergencyRed = Color(hex: Hex.emergencySos)
    static let emergencyRedDark = Color(hex: Hex.emergencySosDark)
    static let emergencyRedSoft = Color(hex: Hex.emergencySosSoft)

    static let safeGreen = primaryPurple
    static let safeGreenDark = deepPurple
    static let safeGreenSoft = lavenderCard

    static let warningAmber = purpleAccent
    static let warningAmberDark = deepPurple
    static let warningAmberSoft = softLavender

    static let infoBlue = deepPurple

    // MARK: - Unified Light Purple-Lavender-White Surfaces (Matches Android SafeHerTheme)
    static let background = mainLavender
    static let surface = softLavender
    static let surfaceVariant = lavenderCard
    static let cardSurface = pureWhite
    static let subtleBorder = primaryBorder
    static let outline = lightLavenderBorder
    static let outlineStrong = lavenderBorderStrong

    // MARK: - Soft Brand Shadow & Overlay Ratios (Matches SafeHerDesignTokens.Elevation)
    static let purpleShadowColor = primaryPurple.opacity(0.18)
    static let chipShadowColor = primaryPurple.opacity(0.12)
    static let cardShadowColor = primaryPurple.opacity(0.08)

    // MARK: - Shared Corner Radii & Spacing (Matching Android SafeHerShapes)
    static let radiusSmall: CGFloat = 12
    static let cornerRadius: CGFloat = 16
    static let radiusLarge: CGFloat = 22
    static let radiusExtraLarge: CGFloat = 28

    static let spacingXS: CGFloat = 4
    static let spacingSM: CGFloat = 8
    static let spacingMD: CGFloat = 12
    static let cardPadding: CGFloat = 16
    static let sectionSpacing: CGFloat = 16
    static let spacingXL: CGFloat = 20
    static let spacingXXL: CGFloat = 24
}

extension Color {
    init(hex: UInt, alpha: Double = 1.0) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0,
            opacity: alpha
        )
    }
}
