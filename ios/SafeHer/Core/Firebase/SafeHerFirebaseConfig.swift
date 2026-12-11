import FirebaseAppCheck
import FirebaseCore
import Foundation

enum FirebaseBootstrapState: Equatable {
    case configured(projectID: String)
    case misconfigured(message: String)

    var isConfigured: Bool {
        if case .configured = self { return true }
        return false
    }
}

enum SafeHerFirebaseError: LocalizedError, Equatable {
    case notConfigured(String)

    var errorDescription: String? {
        switch self {
        case .notConfigured(let reason):
            return reason
        }
    }
}

private final class SafeHerAppCheckProviderFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        #if DEBUG
        return AppCheckDebugProvider(app: app)
        #else
        if #available(iOS 14.0, *) {
            return AppAttestProvider(app: app)
        }
        return DeviceCheckProvider(app: app)
        #endif
    }
}

/// Central Firebase Authentication & App Check configuration for SafeHer iOS.
/// Firebase handles user identity/sessions only; application data lives in Supabase PostgreSQL.
final class SafeHerFirebaseConfig {
    static let expectedFirebaseProjectID = "gen-lang-client-0178664543"

    static let shared = SafeHerFirebaseConfig()

    private(set) var state: FirebaseBootstrapState = .misconfigured(
        message: "Firebase Authentication has not been initialized yet."
    )

    private(set) var projectID: String = expectedFirebaseProjectID

    private init() {}

    @discardableResult
    func configureIfNeeded() -> FirebaseBootstrapState {
        if case .configured = state, FirebaseApp.app() != nil {
            return state
        }

        guard let plistPath = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
              let dict = NSDictionary(contentsOfFile: plistPath) as? [String: Any] else {
            let message = "Missing GoogleService-Info.plist in app bundle. Copy ios/GoogleService-Info.plist.example to ios/SafeHer/Resources/GoogleService-Info.plist with your Firebase iOS app configuration."
            state = .misconfigured(message: message)
            return state
        }

        let requiredKeys = ["API_KEY", "GOOGLE_APP_ID", "PROJECT_ID", "BUNDLE_ID"]
        for key in requiredKeys {
            guard let rawValue = dict[key] as? String,
                  !rawValue.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                  !rawValue.contains("REPLACE_WITH_") else {
                let message = "GoogleService-Info.plist contains placeholder or missing values for \(key). Download the real iOS plist from Firebase Console."
                state = .misconfigured(message: message)
                return state
            }
        }

        let resolvedProjectID = (dict["PROJECT_ID"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? Self.expectedFirebaseProjectID

        if FirebaseApp.app() == nil {
            AppCheck.setAppCheckProviderFactory(SafeHerAppCheckProviderFactory())
            FirebaseApp.configure()
        }

        guard FirebaseApp.app() != nil else {
            let message = "FirebaseApp.configure() did not produce an active FirebaseApp instance."
            state = .misconfigured(message: message)
            return state
        }

        projectID = resolvedProjectID
        state = .configured(projectID: resolvedProjectID)
        return state
    }
}
