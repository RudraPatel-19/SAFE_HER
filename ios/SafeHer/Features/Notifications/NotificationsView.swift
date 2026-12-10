import FirebaseFirestore
import SwiftUI

/// Dedicated Notifications Dashboard, Emergency Alerts Filter, History & Settings screen.
/// Reads real Firestore `users/{uid}/notifications` records and lets users acknowledge notifications
/// and manage push/local notification permissions.
struct NotificationsView: View {
    let authRepository: AuthRepository
    let firestoreRepository: FirestoreRepository
    @ObservedObject var notificationService: NotificationService

    @State private var notifications: [UserNotificationRecord] = []
    @State private var filter: NotificationFilter = .all
    @State private var statusBanner: String?
    @State private var errorBanner: String?
    @State private var listener: ListenerRegistration?

    private enum NotificationFilter: String, CaseIterable, Identifiable {
        case all = "All"
        case emergency = "Emergency"
        case safety = "Safety"

        var id: String { rawValue }
    }

    private var filteredNotifications: [UserNotificationRecord] {
        switch filter {
        case .all:
            return notifications
        case .emergency:
            return notifications.filter {
                $0.category.uppercased().contains("SOS") ||
                $0.category.uppercased().contains("EMERGENCY") ||
                $0.severity.uppercased() == "CRITICAL" ||
                $0.severity.uppercased() == "HIGH"
            }
        case .safety:
            return notifications.filter {
                !$0.category.uppercased().contains("SOS") &&
                !$0.category.uppercased().contains("EMERGENCY")
            }
        }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                if let error = errorBanner {
                    SafeHerStatusBanner(message: error, tone: .danger)
                }
                if let status = statusBanner {
                    SafeHerStatusBanner(message: status, tone: .success)
                }

                notificationSettingsCard

                Picker("Filter", selection: $filter) {
                    ForEach(NotificationFilter.allCases) { item in
                        Text(item.rawValue).tag(item)
                    }
                }
                .pickerStyle(.segmented)

                if filteredNotifications.isEmpty {
                    SafeHerCard {
                        VStack(spacing: 8) {
                            Image(systemName: "bell.badge")
                                .font(.system(size: 32))
                                .foregroundStyle(SafeHerTheme.darkLavender)
                            Text("No notifications in this category")
                                .font(.headline)
                                .foregroundStyle(SafeHerTheme.primaryText)
                            Text("Real-time emergency alerts, guardian invitations, journey check-ins, and community updates will appear here.")
                                .font(.footnote)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                    }
                } else {
                    ForEach(filteredNotifications) { item in
                        notificationCard(item)
                    }
                }
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Notifications & Alerts")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await notificationService.refreshStatus()
            startObserving()
        }
        .onDisappear {
            listener?.remove()
            listener = nil
        }
    }

    private var notificationSettingsCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Label("Notification Settings", systemImage: "bell.and.waves.left.and.right.fill")
                        .font(.headline)
                        .foregroundStyle(SafeHerTheme.darkLavender)
                    Spacer()
                    StatusPill(
                        text: notificationService.isAuthorized ? "Enabled" : "Disabled",
                        color: notificationService.isAuthorized ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }

                Text("Enable push & local alerts to receive SOS dispatches, live-location invitations, and nearby safety notices.")
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                HStack(spacing: 10) {
                    Button {
                        Task {
                            let granted = await notificationService.requestPermission()
                            _ = await PushMessagingService.shared.requestPermissionAndRegisterForRemoteNotifications()
                            await PushMessagingService.shared.syncCurrentTokenIfSignedIn()
                            statusBanner = granted
                                ? "Push & local safety notifications enabled."
                                : "Notification permission not granted — enable in iOS Settings."
                        }
                    } label: {
                        Label("Enable Push Alerts", systemImage: "bell.fill")
                            .font(.caption.weight(.semibold))
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(SafeHerTheme.darkLavender)

                    if notifications.contains(where: { !$0.read }) {
                        Button("Mark All Read") {
                            Task { await markAllRead() }
                        }
                        .font(.caption.weight(.semibold))
                        .buttonStyle(.bordered)
                        .tint(SafeHerTheme.darkLavender)
                    }
                }
            }
        }
    }

    private func notificationCard(_ item: UserNotificationRecord) -> some View {
        let isCritical = item.severity.uppercased() == "CRITICAL" || item.severity.uppercased() == "HIGH"
        return SafeHerCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    StatusPill(
                        text: item.category,
                        color: isCritical ? SafeHerTheme.emergencyRed : SafeHerTheme.darkLavender
                    )
                    if !item.read {
                        StatusPill(text: "UNREAD", color: SafeHerTheme.warningAmber)
                    }
                    Spacer()
                    if let created = item.createdAt {
                        Text(created.formatted(date: .abbreviated, time: .shortened))
                            .font(.caption2)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                    }
                }

                Text(item.title.isEmpty ? "SafeHer Safety Notice" : item.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(SafeHerTheme.primaryText)

                Text(item.body)
                    .font(.footnote)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                if !item.read {
                    Button("Acknowledge & Mark Read") {
                        Task { await acknowledge(item) }
                    }
                    .font(.caption.weight(.semibold))
                    .buttonStyle(.bordered)
                    .tint(SafeHerTheme.darkLavender)
                }
            }
        }
    }

    private func startObserving() {
        guard let uid = authRepository.currentSession?.uid, !uid.isEmpty else { return }
        listener?.remove()
        listener = firestoreRepository.observeNotifications(uid: uid, limit: 50) { items in
            Task { @MainActor in
                self.notifications = items
            }
        }
    }

    private func acknowledge(_ item: UserNotificationRecord) async {
        guard let uid = authRepository.currentSession?.uid else { return }
        do {
            try await firestoreRepository.acknowledgeNotification(uid: uid, notificationId: item.id)
            if !item.incidentId.isEmpty {
                try? await firestoreRepository.acknowledgeEmergencyIncident(
                    incidentId: item.incidentId,
                    responderUid: uid,
                    responderName: authRepository.currentSession?.displayName ?? "Trusted Contact"
                )
            }
            statusBanner = "Notification acknowledged."
        } catch {
            errorBanner = error.localizedDescription
        }
    }

    private func markAllRead() async {
        guard let uid = authRepository.currentSession?.uid else { return }
        for item in notifications where !item.read {
            try? await firestoreRepository.acknowledgeNotification(uid: uid, notificationId: item.id)
        }
        statusBanner = "All notifications marked as read."
    }
}
