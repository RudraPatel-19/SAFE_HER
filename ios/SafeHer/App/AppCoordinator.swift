import SwiftUI

enum MainTab: Hashable {
    case dashboard
    case routes
    case sos
    case community
    case profile
}

struct AppCoordinatorView: View {
    @ObservedObject var environment: AppEnvironment
    @ObservedObject var authRepository: AuthRepository
    @AppStorage("safeher_ios_onboarding_completed") private var hasCompletedOnboarding: Bool = false

    @StateObject private var authViewModel: AuthViewModel
    @StateObject private var profileViewModel: ProfileAndGuardiansViewModel
    @StateObject private var sosViewModel: SosViewModel
    @StateObject private var safeRoutesViewModel: SafeRoutesViewModel
    @StateObject private var communityViewModel: CommunityReportsViewModel

    @State private var selectedTab: MainTab = .dashboard
    @State private var isLocalOfflineSafetyMode: Bool = false

    init(environment: AppEnvironment) {
        self.environment = environment
        self.authRepository = environment.authRepository
        _authViewModel = StateObject(
            wrappedValue: AuthViewModel(
                authRepository: environment.authRepository,
                firestoreRepository: environment.firestoreRepository
            )
        )
        _profileViewModel = StateObject(
            wrappedValue: ProfileAndGuardiansViewModel(
                authRepository: environment.authRepository,
                firestoreRepository: environment.firestoreRepository,
                pinStore: environment.pinStore
            )
        )
        _sosViewModel = StateObject(
            wrappedValue: SosViewModel(
                authRepository: environment.authRepository,
                firestoreRepository: environment.firestoreRepository,
                offlineSyncCoordinator: environment.offlineSyncCoordinator,
                locationService: environment.locationService,
                notificationService: environment.notificationService,
                bluetoothRelayService: environment.bluetoothRelayService,
                pinStore: environment.pinStore
            )
        )
        _safeRoutesViewModel = StateObject(
            wrappedValue: SafeRoutesViewModel(
                mapRoutingService: environment.mapRoutingService,
                locationService: environment.locationService,
                authRepository: environment.authRepository,
                firestoreRepository: environment.firestoreRepository
            )
        )
        _communityViewModel = StateObject(
            wrappedValue: CommunityReportsViewModel(
                authRepository: environment.authRepository,
                firestoreRepository: environment.firestoreRepository,
                locationService: environment.locationService
            )
        )
    }

    var body: some View {
        Group {
            if isLocalOfflineSafetyMode {
                mainTabShell
            } else if case .misconfigured(let reason) = environment.firebaseState {
                FirebaseMisconfiguredView(
                    reason: reason,
                    onContinueOffline: {
                        hasCompletedOnboarding = true
                        isLocalOfflineSafetyMode = true
                    }
                )
            } else if !authRepository.hasResolvedInitialState {
                SplashView()
                    .task {
                        try? await Task.sleep(nanoseconds: 3_000_000_000)
                        authRepository.resolveInitialStateFallback()
                    }
            } else if !hasCompletedOnboarding && authRepository.currentSession == nil {
                OnboardingView {
                    hasCompletedOnboarding = true
                }
            } else if authRepository.currentSession != nil {
                mainTabShell
            } else {
                AuthView(
                    viewModel: authViewModel,
                    onContinueOffline: {
                        hasCompletedOnboarding = true
                        isLocalOfflineSafetyMode = true
                    }
                )
            }
        }
        .tint(SafeHerTheme.darkLavender)
        .onChange(of: authRepository.currentSession?.uid) { _, newUid in
            if newUid != nil {
                Task { await environment.pushMessagingService.syncCurrentTokenIfSignedIn() }
            }
        }
        .onReceive(environment.pushMessagingService.$pendingRouteTab) { routeTab in
            if let routeTab {
                selectedTab = routeTab
                environment.pushMessagingService.pendingRouteTab = nil
            }
        }
    }

    private var mainTabShell: some View {
        TabView(selection: $selectedTab) {
            DashboardView(
                profileViewModel: profileViewModel,
                sosViewModel: sosViewModel,
                networkMonitor: environment.networkMonitor,
                offlineSyncCoordinator: environment.offlineSyncCoordinator,
                isLocalOfflineSafetyMode: isLocalOfflineSafetyMode,
                isEmailUnverified: authRepository.currentSession?.isEmailVerified == false,
                onSignInOnline: {
                    isLocalOfflineSafetyMode = false
                },
                onSelectTab: { tab in selectedTab = tab }
            )
            .tabItem {
                Label("Home", systemImage: "house.fill")
            }
            .tag(MainTab.dashboard)

            SafeRoutesAndPlacesView(
                viewModel: safeRoutesViewModel,
                locationService: environment.locationService
            )
            .tabItem {
                Label("Routes", systemImage: "map.fill")
            }
            .tag(MainTab.routes)

            SosView(
                viewModel: sosViewModel,
                offlineSyncCoordinator: environment.offlineSyncCoordinator,
                bluetoothRelayService: environment.bluetoothRelayService,
                authRepository: environment.authRepository,
                networkMonitor: environment.networkMonitor
            )
            .tabItem {
                Label("SOS", systemImage: "exclamationmark.triangle.fill")
            }
            .tag(MainTab.sos)

            CommunityReportsView(viewModel: communityViewModel)
                .tabItem {
                    Label("Community", systemImage: "megaphone.fill")
                }
                .tag(MainTab.community)

            ProfileAndSettingsView(
                profileViewModel: profileViewModel,
                authViewModel: authViewModel,
                locationService: environment.locationService,
                notificationService: environment.notificationService
            )
            .tabItem {
                Label("Profile", systemImage: "person.crop.circle.fill")
            }
            .tag(MainTab.profile)
        }
    }
}
