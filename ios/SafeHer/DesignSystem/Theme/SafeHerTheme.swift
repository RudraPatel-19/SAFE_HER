import SwiftUI

enum SafeHerTheme {
    // Primary SafeHer brand palette
    static let primaryLavender = Color(hex: 0xB57EDC)
    static let lightLavender = Color(hex: 0xDCC6F5)
    static let darkLavender = Color(hex: 0x8E5BBE)
    static let emergencyRed = Color(hex: 0xE53935)
    static let emergencyRedDark = Color(hex: 0xB71C1C)
    static let safeGreen = Color(hex: 0x4CAF50)
    static let safeGreenDark = Color(hex: 0x2E7D32)
    static let warningAmber = Color(hex: 0xED6C02)

    // Adaptive surfaces supporting Light and Dark Mode
    static let background = Color(uiColor: .systemGroupedBackground)
    static let cardSurface = Color(uiColor: .secondarySystemGroupedBackground)
    static let subtleBorder = Color(uiColor: .separator).opacity(0.35)
    static let primaryText = Color(uiColor: .label)
    static let secondaryText = Color(uiColor: .secondaryLabel)

    static let cornerRadius: CGFloat = 16
    static let cardPadding: CGFloat = 16
    static let sectionSpacing: CGFloat = 16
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
