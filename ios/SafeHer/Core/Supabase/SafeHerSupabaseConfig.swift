import FirebaseAuth
import Foundation
import Supabase

enum SafeHerSupabaseError: LocalizedError, Equatable {
    case notConfigured(String)
    case secretKeyRejected
    case unauthenticated
    case permissionDenied(String)
    case requestFailed(statusCode: Int, message: String)

    var errorDescription: String? {
        switch self {
        case .notConfigured(let reason):
            return reason
        case .secretKeyRejected:
            return "Supabase configuration error: secret/service_role keys are strictly prohibited in the iOS app. Configure only the publishable key."
        case .unauthenticated:
            return "Please sign in with your SafeHer Firebase account before syncing cloud records."
        case .permissionDenied(let message):
            return message
        case .requestFailed(_, let message):
            return message
        }
    }
}

struct SafeHerSupabaseValidationResult: Equatable {
    let isValid: Bool
    let error: SafeHerSupabaseError?
}

/// Central Firebase-authenticated Supabase client and PostgREST bridge for SafeHer iOS.
///
/// Architecture:
/// - Firebase Authentication owns user accounts, sessions, and UIDs.
/// - Supabase PostgreSQL + RLS + Storage own all application data.
/// - Supabase Auth is intentionally NOT used; every request passes the fresh Firebase ID token
///   via `accessToken` / `Authorization: Bearer <firebase_id_token>`.
final class SafeHerSupabaseConfig {
    static let shared = SafeHerSupabaseConfig()

    static let mediaBucket = "safeher-media"
    static let evidenceBucket = "evidence-vault"

    private let lock = NSLock()
    private var cachedClient: SupabaseClient?

    var supabaseURLString: String {
        if let env = ProcessInfo.processInfo.environment["SUPABASE_URL"]?.trimmingCharacters(in: .whitespacesAndNewlines),
           !env.isEmpty {
            return env
        }
        return (Bundle.main.object(forInfoDictionaryKey: "SafeHerSupabaseURL") as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    }

    var supabasePublishableKey: String {
        if let env = ProcessInfo.processInfo.environment["SUPABASE_PUBLISHABLE_KEY"]?.trimmingCharacters(in: .whitespacesAndNewlines),
           !env.isEmpty {
            return env
        }
        return (Bundle.main.object(forInfoDictionaryKey: "SafeHerSupabasePublishableKey") as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    }

    private init() {}

    static func validateConfig(urlString: String, publishableKey: String) -> SafeHerSupabaseValidationResult {
        let trimmedUrl = urlString.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedKey = publishableKey.trimmingCharacters(in: .whitespacesAndNewlines)

        if trimmedKey.lowercased().hasPrefix("sb_secret_")
            || trimmedKey.lowercased().contains("service_role") {
            return SafeHerSupabaseValidationResult(isValid: false, error: .secretKeyRejected)
        }

        guard !trimmedUrl.isEmpty,
              let parsed = URL(string: trimmedUrl),
              parsed.scheme?.lowercased() == "https",
              let host = parsed.host,
              !host.isEmpty,
              !trimmedUrl.contains("YOUR_PROJECT_REF") else {
            return SafeHerSupabaseValidationResult(
                isValid: false,
                error: .notConfigured("Supabase URL is not configured in Info.plist (SafeHerSupabaseURL). Set your https://<project-ref>.supabase.co URL.")
            )
        }

        guard !trimmedKey.isEmpty,
              !trimmedKey.contains("YOUR_PUBLISHABLE_KEY") else {
            return SafeHerSupabaseValidationResult(
                isValid: false,
                error: .notConfigured("Supabase publishable key is not configured in Info.plist (SafeHerSupabasePublishableKey).")
            )
        }

        return SafeHerSupabaseValidationResult(isValid: true, error: nil)
    }

    func client() throws -> SupabaseClient {
        lock.lock()
        if let existing = cachedClient {
            lock.unlock()
            return existing
        }
        lock.unlock()

        let urlStr = supabaseURLString
        let key = supabasePublishableKey
        let validation = Self.validateConfig(urlString: urlStr, publishableKey: key)
        if let err = validation.error {
            throw err
        }
        guard let url = URL(string: urlStr) else {
            throw SafeHerSupabaseError.notConfigured("Invalid SafeHerSupabaseURL.")
        }

        let created = SupabaseClient(
            supabaseURL: url,
            supabaseKey: key,
            options: SupabaseClientOptions(
                auth: .init(
                    accessToken: {
                        guard let user = Auth.auth().currentUser else { return nil }
                        return try await user.getIDToken()
                    }
                )
            )
        )

        lock.lock()
        cachedClient = created
        lock.unlock()
        return created
    }

    /// Executes an authenticated PostgREST request using the active Firebase ID token.
    /// Automatically retries once with `getIDTokenForcingRefresh(true)` on HTTP 401.
    func authenticatedRestRequest(
        method: String,
        table: String,
        queryItems: [URLQueryItem] = [],
        jsonBody: Any? = nil,
        prefer: String? = nil
    ) async throws -> Data {
        let urlStr = supabaseURLString
        let key = supabasePublishableKey
        let validation = Self.validateConfig(urlString: urlStr, publishableKey: key)
        if let err = validation.error {
            throw err
        }

        guard let user = Auth.auth().currentUser else {
            throw SafeHerSupabaseError.unauthenticated
        }

        let normalizedBase = urlStr.hasSuffix("/") ? String(urlStr.dropLast()) : urlStr
        guard var components = URLComponents(string: "\(normalizedBase)/rest/v1/\(table)") else {
            throw SafeHerSupabaseError.notConfigured("Invalid Supabase REST endpoint for table '\(table)'.")
        }
        if !queryItems.isEmpty {
            components.queryItems = queryItems
        }
        guard let endpoint = components.url else {
            throw SafeHerSupabaseError.notConfigured("Unable to construct Supabase URL for '\(table)'.")
        }

        var encodedBody: Data?
        if let jsonBody {
            encodedBody = try JSONSerialization.data(withJSONObject: jsonBody, options: [])
        }

        let initialToken = try await user.getIDToken()
        let firstAttempt = try await performRestCall(
            endpoint: endpoint,
            method: method,
            publishableKey: key,
            bearerToken: initialToken,
            body: encodedBody,
            prefer: prefer
        )

        if firstAttempt.statusCode == 401 {
            let refreshedToken = try await user.getIDTokenForcingRefresh(true)
            let retryAttempt = try await performRestCall(
                endpoint: endpoint,
                method: method,
                publishableKey: key,
                bearerToken: refreshedToken,
                body: encodedBody,
                prefer: prefer
            )
            return try handleRestResponse(retryAttempt)
        }

        return try handleRestResponse(firstAttempt)
    }

    private func performRestCall(
        endpoint: URL,
        method: String,
        publishableKey: String,
        bearerToken: String,
        body: Data?,
        prefer: String?
    ) async throws -> (data: Data, statusCode: Int) {
        var request = URLRequest(url: endpoint)
        request.httpMethod = method
        request.timeoutInterval = 20
        request.setValue(publishableKey, forHTTPHeaderField: "apikey")
        request.setValue("Bearer \(bearerToken)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let body {
            request.httpBody = body
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        if let prefer, !prefer.isEmpty {
            request.setValue(prefer, forHTTPHeaderField: "Prefer")
        }

        let (data, response) = try await URLSession.shared.data(for: request)
        let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
        return (data, statusCode)
    }

    private func handleRestResponse(_ response: (data: Data, statusCode: Int)) throws -> Data {
        switch response.statusCode {
        case 200..<300:
            return response.data
        case 401:
            throw SafeHerSupabaseError.permissionDenied(
                "Cloud sync session expired or Firebase JWT was rejected by Supabase. Verify Supabase Third-Party Auth (Firebase project \(SafeHerFirebaseConfig.expectedFirebaseProjectID)) and sign in again."
            )
        case 403:
            throw SafeHerSupabaseError.permissionDenied(
                "Cloud sync permission denied by Supabase Row Level Security. Verify the Firebase Auth 'role: authenticated' claim and Supabase RLS policies."
            )
        default:
            let rawText = String(data: response.data, encoding: .utf8) ?? ""
            if rawText.contains("42501") || rawText.lowercased().contains("row-level security") {
                throw SafeHerSupabaseError.permissionDenied(
                    "Cloud sync permission denied by Supabase Row Level Security. Verify your account session and RLS policies."
                )
            }
            throw SafeHerSupabaseError.requestFailed(
                statusCode: response.statusCode,
                message: "Cloud sync could not be completed right now (HTTP \(response.statusCode))."
            )
        }
    }
}
