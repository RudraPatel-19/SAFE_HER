import Combine
import FirebaseAuth
import FirebaseMessaging
import Foundation
import UIKit
import UserNotifications

/// Handles APNs registration, Firebase Cloud Messaging token lifecycle,
/// Firestore token registration (`users/{uid}/fcm_tokens/{deviceId}`), and push tap routing.
@MainActor
final class PushMessagingService: NSObject, ObservableObject {
    static let shared = PushMessagingService()

    @Published private(set) var fcmToken: String?
    @Published private(set) var apnsRegistered: Bool = false
    @Published var pendingRouteTab: MainTab?
    @Published var pendingNotificationId: String?

    private weak var firestoreRepository: FirestoreRepository?

    var deviceId: String {
        UIDevice.current.identifierForVendor?.uuidString ?? "ios-device"
    }

    func attach(firestoreRepository: FirestoreRepository) {
        self.firestoreRepository = firestoreRepository
        Messaging.messaging().delegate = self
        UNUserNotificationCenter.current().delegate = self
    }

    func requestPermissionAndRegisterForRemoteNotifications() async -> Bool {
        let center = UNUserNotificationCenter.current()
        let granted = (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
        if granted {
            UIApplication.shared.registerForRemoteNotifications()
        }
        return granted
    }

    func syncCurrentTokenIfSignedIn() async {
        guard let uid = Auth.auth().currentUser?.uid,
              let repo = firestoreRepository else { return }
        if let token = fcmToken ?? (try? await Messaging.messaging().token()), !token.isEmpty {
            fcmToken = token
            try? await repo.registerFcmToken(uid: uid, deviceId: deviceId, token: token)
        }
    }

    func removeTokenBeforeSignOut(uid: String) async {
        guard let repo = firestoreRepository else { return }
        try? await repo.removeFcmToken(uid: uid, deviceId: deviceId)
    }

    func handleApnsDeviceToken(_ deviceToken: Data) {
        Messaging.messaging().apnsToken = deviceToken
        apnsRegistered = true
        Task { await syncCurrentTokenIfSignedIn() }
    }

    func handleApnsRegistrationFailure(_ error: Error) {
        apnsRegistered = false
    }

    private func handleNotificationPayload(_ userInfo: [AnyHashable: Any]) {
        let navTarget = (userInfo["navTarget"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased() ?? ""
        if let rawId = userInfo["notificationId"] as? String {
            let cleanId = rawId.trimmingCharacters(in: .whitespacesAndNewlines)
            let allowedSet = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "_-"))
            if !cleanId.isEmpty,
               cleanId.count <= 128,
               cleanId.unicodeScalars.allSatisfy({ allowedSet.contains($0) }) {
                pendingNotificationId = cleanId
                if let uid = Auth.auth().currentUser?.uid, let repo = firestoreRepository {
                    Task { try? await repo.acknowledgeNotification(uid: uid, notificationId: cleanId) }
                }
            }
        }
        switch navTarget {
        case "sos": pendingRouteTab = .sos
        case "live_tracking", "routes": pendingRouteTab = .routes
        case "community", "alerts": pendingRouteTab = .community
        default: pendingRouteTab = .dashboard
        }
    }
}

extension PushMessagingService: MessagingDelegate {
    nonisolated func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        guard let token = fcmToken, !token.isEmpty else { return }
        Task { @MainActor in
            self.fcmToken = token
            await self.syncCurrentTokenIfSignedIn()
        }
    }
}

extension PushMessagingService: UNUserNotificationCenterDelegate {
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .badge]
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let userInfo = response.notification.request.content.userInfo
        await MainActor.run {
            self.handleNotificationPayload(userInfo)
        }
    }
}

/// UIApplicationDelegate bridge for SwiftUI lifecycle APNs token forwarding.
final class SafeHerAppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data
    ) {
        Task { @MainActor in
            PushMessagingService.shared.handleApnsDeviceToken(deviceToken)
        }
    }

    func application(
        _ application: UIApplication,
        didFailToRegisterForRemoteNotificationsWithError error: Error
    ) {
        Task { @MainActor in
            PushMessagingService.shared.handleApnsRegistrationFailure(error)
        }
    }
}
