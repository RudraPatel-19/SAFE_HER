import SwiftUI

@main
struct SafeHerApp: App {
    @UIApplicationDelegateAdaptor(SafeHerAppDelegate.self) private var appDelegate
    @StateObject private var environment = AppEnvironment()

    var body: some Scene {
        WindowGroup {
            AppCoordinatorView(environment: environment)
                .preferredColorScheme(.light)
                .tint(SafeHerTheme.primaryPurple)
        }
    }
}
