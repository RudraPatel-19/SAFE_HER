import SwiftUI

struct SplashView: View {
    var body: some View {
        ZStack {
            SafeHerTheme.background
                .ignoresSafeArea()

            VStack(spacing: 18) {
                ZStack {
                    RoundedRectangle(cornerRadius: 28, style: .continuous)
                        .fill(SafeHerTheme.primaryGradient)
                        .frame(width: 112, height: 112)
                        .shadow(color: SafeHerTheme.primaryPurple.opacity(0.22), radius: 14, x: 0, y: 6)
                    RoundedRectangle(cornerRadius: 25, style: .continuous)
                        .fill(SafeHerTheme.pureWhite)
                        .frame(width: 106, height: 106)
                    Image("SafeHerShieldHeart")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 72, height: 72)
                        .accessibilityLabel("SafeHer Shield Logo")
                }

                Text("SafeHer")
                    .font(.system(size: 30, weight: .bold))
                    .foregroundStyle(SafeHerTheme.primaryText)

                Text("Your Safety. Your Journey. Always Protected.")
                    .font(.subheadline)
                    .foregroundStyle(SafeHerTheme.secondaryText)
                    .multilineTextAlignment(.center)

                ProgressView()
                    .tint(SafeHerTheme.primaryPurple)
                    .padding(.top, 10)
            }
            .padding(28)
        }
    }
}

struct OnboardingView: View {
    let onComplete: () -> Void
    @State private var currentPage = 0

    private let slides: [(icon: String, title: String, subtitle: String)] = [
        (
            "exclamationmark.shield.fill",
            "Fast Emergency SOS",
            "Trigger a 3-second cancelable SOS with GPS location capture, Cloud Firestore recording, and automatic offline queueing."
        ),
        (
            "lock.shield.fill",
            "Normal & Duress PINs",
            "Protect deactivation with two 4-digit PINs stored strictly in iOS Keychain. Your Duress PIN shows a neutral screen while keeping emergency logging active."
        ),
        (
            "dot.radiowaves.left.and.right",
            "Routes, Safe Places & BLE Relay",
            "Check walking routes and nearby police stations or hospitals via Apple Maps, and opt into foreground Bluetooth emergency relaying when offline."
        )
    ]

    var body: some View {
        VStack(spacing: 24) {
            Spacer()

            TabView(selection: $currentPage) {
                ForEach(Array(slides.enumerated()), id: \.offset) { index, slide in
                    VStack(spacing: 20) {
                        ZStack {
                            Circle()
                                .fill(SafeHerTheme.lightLavender.opacity(0.45))
                                .frame(width: 112, height: 112)
                            Image(systemName: slide.icon)
                                .font(.system(size: 46))
                                .foregroundStyle(SafeHerTheme.darkLavender)
                        }

                        Text(slide.title)
                            .font(.title2.bold())
                            .multilineTextAlignment(.center)

                        Text(slide.subtitle)
                            .font(.body)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 12)
                    }
                    .tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .always))
            .frame(maxHeight: 360)

            Spacer()

            VStack(spacing: 12) {
                if currentPage < slides.count - 1 {
                    SafeHerPrimaryButton(title: "Continue") {
                        withAnimation { currentPage += 1 }
                    }
                    Button("Skip") {
                        onComplete()
                    }
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(SafeHerTheme.darkLavender)
                    .padding(.vertical, 6)
                } else {
                    SafeHerPrimaryButton(title: "Get Started", systemImage: "arrow.right") {
                        onComplete()
                    }
                }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 24)
        }
        .background(SafeHerTheme.background.ignoresSafeArea())
    }
}

struct FirebaseMisconfiguredView: View {
    let reason: String
    var onContinueOffline: (() -> Void)? = nil

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    SafeHerStatusBanner(message: reason, tone: .danger)

                    SafeHerCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Firebase Auth & Supabase Setup Required")
                                .font(.headline)
                            Text("SafeHer iOS authenticates with Firebase project and syncs data to Supabase PostgreSQL:")
                                .font(.subheadline)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                            Text(SafeHerFirebaseConfig.expectedFirebaseProjectID)
                                .font(.caption.monospaced())
                                .padding(8)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(SafeHerTheme.background)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            Text("1. Download GoogleService-Info.plist for your registered iOS bundle ID from Firebase Console.\n2. Copy it to ios/SafeHer/Resources/GoogleService-Info.plist (kept out of Git).\n3. Set SafeHerSupabaseURL and SafeHerSupabasePublishableKey in Info.plist, then rebuild in Xcode.")
                                .font(.footnote)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }

                    if let onContinueOffline {
                        SafeHerPrimaryButton(
                            title: "Continue in Local Offline Safety Mode",
                            systemImage: "lock.shield"
                        ) {
                            onContinueOffline()
                        }
                        Text("Offline Safety Mode stays on-device without a Firebase account. Cloud sync and remote contact delivery stay paused until Firebase is configured.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                    }
                }
                .padding()
            }
            .background(SafeHerTheme.background)
            .navigationTitle("SafeHer Setup")
        }
    }
}
