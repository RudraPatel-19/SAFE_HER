import FirebaseAppCheck
import FirebaseCore
import FirebaseFirestore
import Foundation

enum FirebaseBootstrapState: Equatable {
    case configured(databaseID: String)
    case misconfigured(message: String)

    var isConfigured: Bool {
        if case .configured = self { return true }
        return false
    }
}

enum SafeHerFirebaseError: LocalizedError, Equatable {
    case notConfigured(String)
    case namedDatabaseUnavailable(String)

    var errorDescription: String? {
        switch self {
        case .notConfigured(let reason):
            return reason
        case .namedDatabaseUnavailable(let databaseID):
            return "SafeHer could not initialize Cloud Firestore database '\(databaseID)'. Check GoogleService-Info.plist and Firebase project settings."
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

/// Central Firebase configuration for SafeHer iOS.
/// Explicitly binds to the existing named Cloud Firestore database and never falls back to `(default)`.
final class SafeHerFirebaseConfig {
    static let defaultNamedDatabaseID = "ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99"

    static let shared = SafeHerFirebaseConfig()

    private(set) var state: FirebaseBootstrapState = .misconfigured(
        message: "Firebase has not been initialized yet."
    )

    private var cachedDatabase: Firestore?

    var databaseID: String {
        if let configured = Bundle.main.object(forInfoDictionaryKey: "SafeHerFirestoreDatabaseID") as? String {
            let trimmed = configured.trimmingCharacters(in: .whitespacesAndNewlines)
            if !trimmed.isEmpty {
                return trimmed
            }
        }
        return Self.defaultNamedDatabaseID
    }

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

        let targetDatabaseID = databaseID
        guard !targetDatabaseID.isEmpty, targetDatabaseID != "(default)" else {
            let message = "Invalid Firestore database ID configuration. SafeHer requires the named database '\(Self.defaultNamedDatabaseID)'."
            state = .misconfigured(message: message)
            return state
        }

        if FirebaseApp.app() == nil {
            AppCheck.setAppCheckProviderFactory(SafeHerAppCheckProviderFactory())
            FirebaseApp.configure()
        }

        guard let app = FirebaseApp.app() else {
            let message = "FirebaseApp.configure() did not produce an active FirebaseApp instance."
            state = .misconfigured(message: message)
            return state
        }

        let db = Firestore.firestore(app: app, database: targetDatabaseID)
        let settings = db.settings
        settings.cacheSettings = PersistentCacheSettings()
        db.settings = settings

        cachedDatabase = db
        state = .configured(databaseID: targetDatabaseID)
        return state
    }

    func firestore() throws -> Firestore {
        if let cachedDatabase {
            return cachedDatabase
        }
        let result = configureIfNeeded()
        switch result {
        case .configured(let id):
            guard let db = cachedDatabase else {
                throw SafeHerFirebaseError.namedDatabaseUnavailable(id)
            }
            return db
        case .misconfigured(let message):
            throw SafeHerFirebaseError.notConfigured(message)
        }
    }
}
