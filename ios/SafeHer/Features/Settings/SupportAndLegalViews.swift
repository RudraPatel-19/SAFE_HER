import SwiftUI

/// Help & Support screen with quick emergency helplines, safety usage guide, and honest capability disclosure.
struct HelpAndSupportView: View {
    private let helplines: [(name: String, number: String, note: String)] = [
        ("Universal Emergency", "112", "24/7 Police, Fire & Medical emergency dispatch (India/EU)"),
        ("Emergency Services (US/CA)", "911", "24/7 Emergency dispatch (North America)"),
        ("Women Helpline", "1091", "Dedicated women in distress police helpline"),
        ("Domestic Abuse Helpline", "181", "24/7 counseling & crisis support")
    ]

    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                SafeHerCard {
                    VStack(alignment: .leading, spacing: 10) {
                        Label("Emergency Helplines", systemImage: "phone.badge.waveform.fill")
                            .font(.headline)
                            .foregroundStyle(SafeHerTheme.emergencyRed)
                        Text("SafeHer does not automatically call emergency services. Tap any helpline below to dial directly via your phone app.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)

                        ForEach(helplines, id: \.number) { item in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("\(item.name) (\(item.number))")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(SafeHerTheme.primaryText)
                                    Text(item.note)
                                        .font(.caption)
                                        .foregroundStyle(SafeHerTheme.secondaryText)
                                }
                                Spacer()
                                if let url = URL(string: "tel://\(item.number)") {
                                    Link("Call", destination: url)
                                        .font(.caption.weight(.bold))
                                        .buttonStyle(.borderedProminent)
                                        .tint(SafeHerTheme.emergencyRed)
                                }
                            }
                            if item.number != helplines.last?.number {
                                Divider()
                            }
                        }
                    }
                }

                SafeHerCard {
                    VStack(alignment: .leading, spacing: 8) {
                        Label("How SafeHer Works", systemImage: "questionmark.circle.fill")
                            .font(.headline)
                            .foregroundStyle(SafeHerTheme.darkLavender)
                        bullet("SOS Activation", "Starts a configurable cancelable countdown, captures live GPS (never fabricated coordinates), and writes an emergency record to Cloud Firestore or queues offline.")
                        bullet("4-Digit Normal vs. Duress PIN", "Normal PIN safely resolves an active alert. Duress PIN switches the UI to neutral standby while escalating a silent DURESS record.")
                        bullet("Live Location & Journeys", "Share time-bounded GPS with trusted SafeHer emails and revoke individual recipients anytime.")
                        bullet("Offline BLE Relay (iOS Limit)", "CoreBluetooth Service Data (0xFE9A) broadcasts operate while SafeHer is open in the foreground.")
                    }
                }
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Help & Support")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func bullet(_ title: String, _ detail: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(SafeHerTheme.primaryText)
            Text(detail)
                .font(.caption)
                .foregroundStyle(SafeHerTheme.secondaryText)
        }
    }
}

/// About SafeHer screen detailing cross-platform architecture, security model, and platform honesty.
struct AboutSafeHerView: View {
    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                SafeHerCard {
                    VStack(spacing: 10) {
                        Image(systemName: "shield.lefthalf.filled")
                            .font(.system(size: 46))
                            .foregroundStyle(SafeHerTheme.darkLavender)
                        Text("SafeHer")
                            .font(.title2.bold())
                            .foregroundStyle(SafeHerTheme.primaryText)
                        Text("Women's Personal Safety Platform • Android & iOS")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        StatusPill(text: "Shared Lavender Design System", color: SafeHerTheme.darkLavender)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
                }

                SafeHerCard {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Architecture & Security Highlights")
                            .font(.headline)
                            .foregroundStyle(SafeHerTheme.primaryText)
                        infoRow("Backend", "Firebase Auth + Named Cloud Firestore + Cloud Functions")
                        infoRow("PIN Protection", "PBKDF2-HMAC-SHA256 stored locally in iOS Keychain (never uploaded)")
                        infoRow("Location", "Real CoreLocation GPS only — never fabricated coordinates")
                        infoRow("Offline Resilience", "Local durable queue with automatic sync on reconnect + Foreground BLE 0xFE9A")
                    }
                }
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("About SafeHer")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func infoRow(_ label: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.caption.weight(.bold))
                .foregroundStyle(SafeHerTheme.darkLavender)
            Text(value)
                .font(.footnote)
                .foregroundStyle(SafeHerTheme.secondaryText)
        }
    }
}

/// Privacy Policy screen mirroring Android LegalAndPrivacyScreen.
struct PrivacyPolicyView: View {
    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                policySection(
                    title: "1. Data We Collect & Why",
                    items: [
                        "Account Identity: Email address, display name, and optional phone or medical details you save in your profile.",
                        "Location Data: Captured strictly when you grant Location permission for SOS alerts, Safe Routes, Live Sharing, or geo-tagged Community Reports. SafeHer never fabricates coordinates when GPS is unavailable.",
                        "Emergency Contacts: Saved privately under users/{uid}/guardians in Cloud Firestore.",
                        "Device Credentials: Your 4-digit Normal and Duress SOS PINs are salted and hashed with PBKDF2-HMAC-SHA256 in iOS Keychain. Plaintext PINs and hashes are never transmitted or logged."
                    ]
                )
                policySection(
                    title: "2. How Your Data Is Protected",
                    items: [
                        "Strict Firestore security rules restrict profiles, contacts, incidents, journeys, and notifications to your authenticated account.",
                        "Live Location Shares are strictly time-bounded, explicitly scoped to recipients you choose, and revocable at any moment.",
                        "BLE emergency relay packets carry only anonymized rotating tokens and hop counts—never your name, email, or phone number."
                    ]
                )
                policySection(
                    title: "3. Your Rights & Account Deletion",
                    items: [
                        "You can edit or delete any emergency contact, stop any live share, or delete your own community reports directly in the app.",
                        "Using Delete Account & All Data in Profile permanently removes your Firestore records and Firebase Authentication account."
                    ]
                )
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Privacy Policy")
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// Terms & Conditions screen mirroring Android LegalAndPrivacyScreen.
struct TermsAndConditionsView: View {
    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                policySection(
                    title: "1. Emergency Disclaimer",
                    items: [
                        "SafeHer is a personal safety companion designed to assist with emergency alerts, journey check-ins, and community awareness.",
                        "SafeHer does NOT automatically dispatch police, ambulance, or government emergency services. Always dial your local emergency number (e.g., 112 or 911) whenever safe to do so."
                    ]
                )
                policySection(
                    title: "2. Platform & Connectivity Limits",
                    items: [
                        "Cloud alert dispatch, push notifications, and live location sharing require internet connectivity and valid notification permissions.",
                        "iOS restricts background CoreBluetooth Service Data advertising; BLE relay works while SafeHer is open in the foreground."
                    ]
                )
                policySection(
                    title: "3. Community Conduct",
                    items: [
                        "Community reports must describe truthful safety observations without hate speech, harassment, or personal doxxing.",
                        "Abusive or inaccurate reports may be flagged by community members for review."
                    ]
                )
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Terms & Conditions")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private func policySection(title: String, items: [String]) -> some View {
    SafeHerCard {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.headline)
                .foregroundStyle(SafeHerTheme.darkLavender)
            ForEach(items, id: \.self) { item in
                HStack(alignment: .top, spacing: 6) {
                    Text("•")
                        .font(.footnote.bold())
                        .foregroundStyle(SafeHerTheme.darkLavender)
                    Text(item)
                        .font(.footnote)
                        .foregroundStyle(SafeHerTheme.primaryText)
                }
            }
        }
    }
}

/// Phase 13 In-App Feedback, Bug Reporting, Feature Suggestion & Rating view synced to Firestore `users/{uid}/feedback`.
struct FeedbackAndSupportFormView: View {
    @ObservedObject var environment: AppEnvironment
    let userId: String?

    enum SubmissionType: String, CaseIterable, Identifiable {
        case feedback = "FEEDBACK"
        case bugReport = "BUG_REPORT"
        case featureRequest = "FEATURE_REQUEST"

        var id: String { rawValue }
        var label: String {
            switch self {
            case .feedback: return "Feedback"
            case .bugReport: return "Report Bug"
            case .featureRequest: return "Feature"
            }
        }
    }

    enum FeedbackCategoryOption: String, CaseIterable, Identifiable {
        case uiUx = "UI_UX"
        case login = "LOGIN"
        case sos = "SOS"
        case location = "LOCATION"
        case notification = "NOTIFICATION"
        case performance = "PERFORMANCE"
        case other = "OTHER"

        var id: String { rawValue }
        var label: String {
            switch self {
            case .uiUx: return "UI/UX issue"
            case .login: return "Login issue"
            case .sos: return "SOS issue"
            case .location: return "Location issue"
            case .notification: return "Notification issue"
            case .performance: return "Performance issue"
            case .other: return "Other"
            }
        }
    }

    @State private var selectedType: SubmissionType = .feedback
    @State private var selectedCategory: FeedbackCategoryOption = .uiUx
    @State private var rating: Int = 0
    @State private var message: String = ""
    @State private var isSubmitting: Bool = false
    @State private var statusBanner: String?
    @State private var isErrorBanner: Bool = false

    private var appVersion: String {
        (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0.0"
    }

    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                SafeHerCard {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Submit Feedback or Report an Issue")
                            .font(.headline)
                            .foregroundStyle(SafeHerTheme.primaryText)
                        Text("Saved privately under your SafeHer account. Do not include passwords, PINs, or private contact numbers.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)

                        Picker("Type", selection: $selectedType) {
                            ForEach(SubmissionType.allCases) { item in
                                Text(item.label).tag(item)
                            }
                        }
                        .pickerStyle(.segmented)

                        Picker("Category", selection: $selectedCategory) {
                            ForEach(FeedbackCategoryOption.allCases) { item in
                                Text(item.label).tag(item)
                            }
                        }
                        .pickerStyle(.menu)

                        HStack(spacing: 8) {
                            Text("Rating (optional):")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.secondaryText)
                            ForEach(1...5, id: \.self) { star in
                                Button {
                                    rating = (rating == star) ? 0 : star
                                } label: {
                                    Image(systemName: star <= rating ? "star.fill" : "star")
                                        .foregroundStyle(star <= rating ? SafeHerTheme.warningAmber : SafeHerTheme.secondaryText)
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        TextEditor(text: $message)
                            .frame(minHeight: 110)
                            .padding(8)
                            .background(SafeHerTheme.surface)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(SafeHerTheme.subtleBorder, lineWidth: 1)
                            )

                        if let statusBanner {
                            SafeHerStatusBanner(
                                message: statusBanner,
                                tone: isErrorBanner ? .danger : .success
                            )
                        }

                        Button {
                            Task { await submit() }
                        } label: {
                            HStack {
                                if isSubmitting {
                                    ProgressView().tint(.white)
                                }
                                Text(isSubmitting ? "Submitting..." : "Submit to SafeHer Support")
                                    .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(SafeHerTheme.darkLavender)
                        .disabled(isSubmitting)
                    }
                }

                SafeHerCard {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Support & Version Policy")
                            .font(.headline)
                            .foregroundStyle(SafeHerTheme.primaryText)
                        Text("• Support Email: support@safeher.app (placeholder — replace before App Store submission)")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        Text("• Installed Version: v\(appVersion)")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        Text("• Emergency Disclaimer: Support is not an emergency dispatch service. Dial 911 / 112 in immediate danger.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                    }
                }
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Feedback & Support")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func submit() async {
        guard let uid = userId, !uid.isEmpty else {
            isErrorBanner = true
            statusBanner = "Sign in to submit feedback securely to Firebase."
            return
        }
        isSubmitting = true
        statusBanner = nil
        do {
            let refId = try await environment.firestoreRepository.submitUserFeedback(
                uid: uid,
                type: selectedType.rawValue,
                category: selectedCategory.rawValue,
                rating: rating,
                message: message,
                appVersion: appVersion
            )
            isErrorBanner = false
            statusBanner = "Thank you! Feedback saved (Ref: \(String(refId.prefix(8))))."
            message = ""
            rating = 0
        } catch {
            isErrorBanner = true
            statusBanner = error.localizedDescription
        }
        isSubmitting = false
    }
}

