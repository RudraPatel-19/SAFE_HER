import SwiftUI

struct DashboardView: View {
    @ObservedObject var environment: AppEnvironment
    @ObservedObject var authViewModel: AuthViewModel
    @ObservedObject var profileViewModel: ProfileAndGuardiansViewModel
    @ObservedObject var sosViewModel: SosViewModel
    @ObservedObject var networkMonitor: NetworkMonitorService
    @ObservedObject var offlineSyncCoordinator: OfflineSyncCoordinator
    var isLocalOfflineSafetyMode: Bool = false
    var isEmailUnverified: Bool = false
    var onSignInOnline: () -> Void = {}
    let onSelectTab: (MainTab) -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: SafeHerTheme.sectionSpacing) {
                    if isLocalOfflineSafetyMode {
                        SafeHerCard {
                            HStack(spacing: 12) {
                                Image(systemName: "icloud.slash")
                                    .foregroundStyle(SafeHerTheme.warningAmber)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Local Offline Safety Mode")
                                        .font(.subheadline.weight(.semibold))
                                    Text("Cloud sync is paused and SOS records stay on this device until you sign in online.")
                                        .font(.caption)
                                        .foregroundStyle(SafeHerTheme.secondaryText)
                                }
                                Spacer()
                                Button("Sign In") {
                                    onSignInOnline()
                                }
                                .font(.caption.weight(.bold))
                                .buttonStyle(.borderedProminent)
                                .tint(SafeHerTheme.darkLavender)
                            }
                        }
                    } else if isEmailUnverified {
                        NavigationLink {
                            EmailVerificationView(
                                email: authViewModel.currentSession?.email ?? "",
                                viewModel: authViewModel
                            )
                        } label: {
                            SafeHerStatusBanner(
                                message: "Email verification pending — tap here to verify or resend your link.",
                                tone: .info
                            )
                        }
                        .buttonStyle(.plain)
                    }
                    headerCard
                    sosShortcutCard
                    quickActionsGrid
                    syncAndReadinessCard
                    recentActivityCard
                }
                .padding(16)
            }
            .background(SafeHerTheme.background)
            .navigationTitle("SafeHer")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink {
                        NotificationsView(
                            authRepository: environment.authRepository,
                            firestoreRepository: environment.firestoreRepository,
                            notificationService: environment.notificationService
                        )
                    } label: {
                        Image(systemName: "bell.badge.fill")
                            .foregroundStyle(SafeHerTheme.darkLavender)
                    }
                    .accessibilityLabel("Notifications and Alerts")
                }
            }
            .task {
                await profileViewModel.loadAll()
            }
            .refreshable {
                await profileViewModel.loadAll()
            }
        }
    }

    private var currentLanguage: SupportedLanguage {
        profileViewModel.profile?.language ?? .en
    }

    private var headerCard: some View {
        let lang = currentLanguage
        return SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(SafeHerLocalization.greeting(lang, name: profileViewModel.profile?.fullName ?? ""))
                            .font(.headline)
                        Text(networkMonitor.connectionDescription)
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                    }
                    Spacer()
                    StatusPill(
                        text: SafeHerLocalization.onlineStatus(lang, isOnline: networkMonitor.isConnected),
                        color: networkMonitor.isConnected ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }

                if !profileViewModel.hasPinsConfigured {
                    SafeHerStatusBanner(
                        message: "Set your 4-digit Normal & Duress PINs in Profile -> Settings to protect SOS deactivation.",
                        tone: .warning
                    )
                }
            }
        }
    }

    private var sosShortcutCard: some View {
        let lang = currentLanguage
        let isActiveVisible: Bool = {
            if case .activeVisible = sosViewModel.mode { return true }
            return false
        }()

        return SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Label(
                        SafeHerLocalization.emergencyHeading(lang, isActive: isActiveVisible),
                        systemImage: isActiveVisible ? "exclamationmark.octagon.fill" : "shield.lefthalf.filled"
                    )
                    .font(.headline)
                    .foregroundStyle(isActiveVisible ? SafeHerTheme.emergencyRed : SafeHerTheme.darkLavender)
                    Spacer()
                }

                Text(
                    isActiveVisible
                        ? "Open the SOS tab to view active location capture or verify deactivation with your PIN."
                        : "Open the SOS tab to trigger a 3-second cancelable emergency record with GPS and optional foreground BLE broadcast."
                )
                .font(.footnote)
                .foregroundStyle(SafeHerTheme.secondaryText)

                SafeHerPrimaryButton(
                    title: SafeHerLocalization.emergencyCta(lang, isActive: isActiveVisible),
                    systemImage: "exclamationmark.triangle.fill",
                    tint: SafeHerTheme.emergencyRed
                ) {
                    onSelectTab(.sos)
                }
            }
        }
    }

    private var quickActionsGrid: some View {
        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
            quickActionTile(
                title: "Safe Routes",
                subtitle: "MapKit directions",
                icon: "map.fill",
                tint: SafeHerTheme.darkLavender
            ) { onSelectTab(.routes) }

            NavigationLink {
                LiveTrackingView(
                    locationService: environment.locationService,
                    profileViewModel: profileViewModel,
                    authRepository: environment.authRepository,
                    firestoreRepository: environment.firestoreRepository,
                    onOpenSafeRoutes: { onSelectTab(.routes) }
                )
            } label: {
                quickActionCardBody(
                    title: "Live Tracking",
                    subtitle: "Share GPS & history",
                    icon: "location.north.line.fill",
                    tint: SafeHerTheme.primaryLavender
                )
            }
            .buttonStyle(.plain)

            NavigationLink {
                EmergencyContactsView(viewModel: profileViewModel)
            } label: {
                quickActionCardBody(
                    title: "Contacts",
                    subtitle: "\(profileViewModel.guardians.count) saved",
                    icon: "person.2.fill",
                    tint: SafeHerTheme.darkLavender
                )
            }
            .buttonStyle(.plain)

            quickActionTile(
                title: "Community",
                subtitle: "Reports & helpers",
                icon: "megaphone.fill",
                tint: SafeHerTheme.darkLavender
            ) { onSelectTab(.community) }

            quickActionTile(
                title: "Offline & BLE",
                subtitle: "\(offlineSyncCoordinator.queuedItems.count) queued",
                icon: "dot.radiowaves.left.and.right",
                tint: SafeHerTheme.warningAmber
            ) { onSelectTab(.sos) }

            NavigationLink {
                HelpAndSupportView()
            } label: {
                quickActionCardBody(
                    title: "Help & Helplines",
                    subtitle: "112 / 911 / Guide",
                    icon: "lifepreserver.fill",
                    tint: SafeHerTheme.emergencyRed
                )
            }
            .buttonStyle(.plain)
        }
    }

    private func quickActionCardBody(
        title: String,
        subtitle: String,
        icon: String,
        tint: Color
    ) -> some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 8) {
                Image(systemName: icon)
                    .font(.title3)
                    .foregroundStyle(tint)
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(SafeHerTheme.primaryText)
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private func quickActionTile(
        title: String,
        subtitle: String,
        icon: String,
        tint: Color,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            SafeHerCard {
                VStack(alignment: .leading, spacing: 8) {
                    Image(systemName: icon)
                        .font(.title3)
                        .foregroundStyle(tint)
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(SafeHerTheme.primaryText)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }
            }
        }
        .buttonStyle(.plain)
    }

    private var syncAndReadinessCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 8) {
                Text("Safety Readiness")
                    .font(.headline)
                HStack {
                    Text("Dual 4-Digit PINs")
                    Spacer()
                    StatusPill(
                        text: profileViewModel.hasPinsConfigured ? "Configured" : "Not Set",
                        color: profileViewModel.hasPinsConfigured ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }
                .font(.subheadline)

                HStack {
                    Text("Offline Queue")
                    Spacer()
                    StatusPill(
                        text: offlineSyncCoordinator.queuedItems.isEmpty
                            ? "All Synced"
                            : "\(offlineSyncCoordinator.queuedItems.count) Pending",
                        color: offlineSyncCoordinator.queuedItems.isEmpty ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }
                .font(.subheadline)
            }
        }
    }

    private var recentActivityCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                Text("Recent Incident History")
                    .font(.headline)
                if profileViewModel.recentIncidents.isEmpty {
                    Text("No emergency incidents recorded yet.")
                        .font(.footnote)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                } else {
                    ForEach(profileViewModel.recentIncidents.prefix(4)) { incident in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(incident.locationLabel.isEmpty ? "Emergency Record" : incident.locationLabel)
                                    .font(.subheadline.weight(.medium))
                                Text("\(incident.triggerType.rawValue) • \(incident.deliveryStatus.rawValue)")
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                            }
                            Spacer()
                            StatusPill(
                                text: incident.status.rawValue,
                                color: incident.status == .active ? SafeHerTheme.emergencyRed : SafeHerTheme.safeGreen
                            )
                        }
                        if incident.id != profileViewModel.recentIncidents.prefix(4).last?.id {
                            Divider()
                        }
                    }
                }
            }
        }
    }
}
