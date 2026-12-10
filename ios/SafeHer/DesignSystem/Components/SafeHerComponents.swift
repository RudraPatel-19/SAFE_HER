import SwiftUI

struct SafeHerCard<Content: View>: View {
    let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        content
            .padding(SafeHerTheme.cardPadding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(SafeHerTheme.cardSurface)
            .clipShape(RoundedRectangle(cornerRadius: SafeHerTheme.cornerRadius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: SafeHerTheme.cornerRadius, style: .continuous)
                    .stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1)
            )
            .shadow(color: SafeHerTheme.cardShadowColor, radius: 10, x: 0, y: 4)
    }
}

struct SafeHerPrimaryButton: View {
    let title: String
    var systemImage: String? = nil
    var tint: Color? = nil
    var showsTrailingArrow: Bool = false
    var isLoading: Bool = false
    var isDisabled: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .tint(.white)
                } else if let systemImage {
                    Image(systemName: systemImage)
                }
                Text(title)
                    .fontWeight(.semibold)
                if !isLoading && showsTrailingArrow {
                    Image(systemName: "arrow.right")
                        .font(.subheadline.weight(.semibold))
                }
            }
            .frame(maxWidth: .infinity, minHeight: 52)
            .foregroundStyle(.white)
            .background {
                if let tint {
                    (isDisabled ? tint.opacity(0.45) : tint)
                } else {
                    SafeHerTheme.primaryGradient.opacity(isDisabled ? 0.45 : 1.0)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: SafeHerTheme.cornerRadius, style: .continuous))
            .shadow(
                color: isDisabled ? .clear : (tint ?? SafeHerTheme.primaryPurple).opacity(0.28),
                radius: 10,
                x: 0,
                y: 5
            )
        }
        .disabled(isLoading || isDisabled)
    }
}

struct SafeHerSecondaryButton: View {
    let title: String
    var systemImage: String? = nil
    var isDisabled: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let systemImage {
                    Image(systemName: systemImage)
                }
                Text(title)
                    .fontWeight(.semibold)
            }
            .frame(maxWidth: .infinity, minHeight: 50)
            .foregroundStyle(SafeHerTheme.primaryPurple)
            .background(SafeHerTheme.pureWhite)
            .clipShape(RoundedRectangle(cornerRadius: SafeHerTheme.radiusSmall + 2, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: SafeHerTheme.radiusSmall + 2, style: .continuous)
                    .stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1)
            )
        }
        .disabled(isDisabled)
        .opacity(isDisabled ? 0.55 : 1.0)
    }
}

struct SafeHerStatusBanner: View {
    enum Tone {
        case info
        case success
        case warning
        case danger

        var color: Color {
            switch self {
            case .info: return SafeHerTheme.primaryPurple
            case .success: return SafeHerTheme.deepPurple
            case .warning: return SafeHerTheme.purpleAccent
            case .danger: return SafeHerTheme.emergencyRed
            }
        }

        var containerColor: Color {
            switch self {
            case .info: return SafeHerTheme.lavenderCard
            case .success: return SafeHerTheme.lavenderCard
            case .warning: return SafeHerTheme.softLavender
            case .danger: return SafeHerTheme.emergencyRedSoft
            }
        }

        var borderColor: Color {
            switch self {
            case .danger: return SafeHerTheme.emergencyRed.opacity(0.28)
            default: return SafeHerTheme.lightLavenderBorder
            }
        }

        var icon: String {
            switch self {
            case .info: return "info.circle.fill"
            case .success: return "checkmark.circle.fill"
            case .warning: return "exclamationmark.triangle.fill"
            case .danger: return "exclamationmark.octagon.fill"
            }
        }
    }

    let message: String
    let tone: Tone

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: tone.icon)
                .foregroundStyle(tone.color)
                .padding(.top, 2)
            Text(message)
                .font(.footnote)
                .foregroundStyle(SafeHerTheme.primaryText)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(12)
        .background(tone.containerColor)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .stroke(tone.borderColor, lineWidth: 1)
        )
    }
}

struct StatusPill: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .foregroundStyle(color)
            .background(color == SafeHerTheme.emergencyRed ? SafeHerTheme.emergencyRedSoft : SafeHerTheme.lavenderCard)
            .clipShape(Capsule())
    }
}

/// Reusable 4-digit PIN entry sheet for Normal vs Duress SOS verification.
/// Never echoes PIN values in logs or accessibility hints.
struct FourDigitPinSheet: View {
    let title: String
    let subtitle: String
    let errorMessage: String?
    let onSubmit: (String) -> Void
    let onCancel: () -> Void

    @State private var digits: String = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                VStack(spacing: 8) {
                    Image(systemName: "lock.shield.fill")
                        .font(.system(size: 36))
                        .foregroundStyle(SafeHerTheme.primaryPurple)
                    Text(title)
                        .font(.title3.bold())
                        .foregroundStyle(SafeHerTheme.primaryText)
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                        .multilineTextAlignment(.center)
                }

                HStack(spacing: 16) {
                    ForEach(0..<4, id: \.self) { index in
                        Circle()
                            .fill(index < digits.count ? SafeHerTheme.primaryPurple : Color.clear)
                            .frame(width: 18, height: 18)
                            .overlay(
                                Circle()
                                    .stroke(SafeHerTheme.activePurpleBorder, lineWidth: 2)
                            )
                    }
                }
                .accessibilityLabel("PIN digits entered: \(digits.count) of 4")

                if let errorMessage, !errorMessage.isEmpty {
                    SafeHerStatusBanner(message: errorMessage, tone: .danger)
                }

                pinKeypad

                Spacer()
            }
            .padding(24)
            .background(SafeHerTheme.mainLavender.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onCancel)
                        .foregroundStyle(SafeHerTheme.primaryPurple)
                }
            }
        }
        .preferredColorScheme(.light)
        .tint(SafeHerTheme.primaryPurple)
    }

    private var pinKeypad: some View {
        let rows = [
            ["1", "2", "3"],
            ["4", "5", "6"],
            ["7", "8", "9"],
            ["Clear", "0", "Delete"]
        ]
        return VStack(spacing: 12) {
            ForEach(rows, id: \.self) { row in
                HStack(spacing: 16) {
                    ForEach(row, id: \.self) { key in
                        Button {
                            handleKey(key)
                        } label: {
                            Text(key == "Delete" ? "⌫" : key)
                                .font(key.count > 1 ? .subheadline.weight(.medium) : .title2.weight(.semibold))
                                .frame(maxWidth: .infinity, minHeight: 54)
                                .background(SafeHerTheme.pureWhite)
                                .foregroundStyle(SafeHerTheme.primaryText)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1)
                                )
                        }
                    }
                }
            }
        }
    }

    private func handleKey(_ key: String) {
        switch key {
        case "Clear":
            digits = ""
        case "Delete":
            if !digits.isEmpty { digits.removeLast() }
        default:
            guard digits.count < 4 else { return }
            digits.append(key)
            if digits.count == 4 {
                let submitted = digits
                digits = ""
                onSubmit(submitted)
            }
        }
    }
}
