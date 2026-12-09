import SwiftUI

@main
struct SafeHerApp: App {
    @StateObject private var environment = AppEnvironment()

    var body: some Scene {
        WindowGroup {
            AppCoordinatorView(environment: environment)
        }
    }
}
