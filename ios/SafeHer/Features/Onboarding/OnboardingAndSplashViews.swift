import SwiftUI

struct SplashView: View {
    var body: some View {
        ZStack {
            LinearGradient(
                colors: [SafeHerTheme.darkLavender, SafeHerTheme.primaryLavender],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            VStack(spacing: 16) {
                Image(systemName: "shield.lefthalf.filled")
                    .font(.system(size: 64))
                    .foregroundStyle(.white)
                Text("SafeHer")
                    .font(.largeTitle.bold())
                    .foregroundStyle(.white)
                Text("Personal Safety & Emergency Protection")
                    .font(.subheadline)
                    .foregroundStyle(.white.opacity(0.9))
                ProgressView()
                    .tint(.white)
                    .padding(.top, 12)
            }
            .padding()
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
                            Text("Firebase iOS Setup Required")
                                .font(.headline)
                            Text("SafeHer iOS connects to your existing Firebase project and named Firestore database:")
                                .font(.subheadline)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                            Text(SafeHerFirebaseConfig.defaultNamedDatabaseID)
                                .font(.caption.monospaced())
                                .padding(8)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(SafeHerTheme.background)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            Text("1. Download GoogleService-Info.plist for your registered iOS bundle ID from Firebase Console.\n2. Copy it to ios/SafeHer/Resources/GoogleService-Info.plist (kept out of Git).\n3. Rebuild and run in Xcode.")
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
