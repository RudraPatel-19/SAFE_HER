import Combine
import Foundation

@MainActor
final class OfflineSyncCoordinator: ObservableObject {
    @Published private(set) var queuedItems: [OfflineQueuedEmergencyItem] = []
    @Published private(set) var isSyncing: Bool = false
    @Published private(set) var lastSyncSummary: String?

    private let store: OfflineEmergencyStore
    private let firestoreRepository: FirestoreRepository
    private var cancellables: Set<AnyCancellable> = []

    init(
        store: OfflineEmergencyStore,
        firestoreRepository: FirestoreRepository,
        networkMonitor: NetworkMonitorService,
        authRepository: AuthRepository
    ) {
        self.store = store
        self.firestoreRepository = firestoreRepository
        self.queuedItems = store.loadAll()

        networkMonitor.$isConnected
            .removeDuplicates()
            .filter { $0 }
            .sink { [weak self] _ in
                guard let self, let session = authRepository.currentSession else { return }
                Task { @MainActor in
                    await self.syncPendingItems(session: session)
                }
            }
            .store(in: &cancellables)
    }

    func enqueue(_ item: OfflineQueuedEmergencyItem) {
        queuedItems = store.enqueue(item)
    }

    func refreshFromDisk() {
        queuedItems = store.loadAll()
    }

    func clearQueue() {
        queuedItems = store.clearAll()
        lastSyncSummary = "Offline queue cleared."
    }

    func syncPendingItems(session: AuthSession) async {
        guard !isSyncing else { return }
        let snapshot = store.loadAll()
        guard !snapshot.isEmpty else {
            queuedItems = []
            return
        }
        guard session.isEmailVerified else {
            lastSyncSummary = "Verify your email to sync \(snapshot.count) pending item(s)."
            return
        }

        isSyncing = true
        defer { isSyncing = false }

        var syncedCount = 0
        for item in snapshot where item.userId == session.uid {
            do {
                switch item.kind {
                case .createEmergencyIncident:
                    let incident = IncidentRecord(
                        id: item.incidentId,
                        triggerType: item.triggerType,
                        status: item.status,
                        silentMode: item.silentMode,
                        latitude: item.latitude,
                        longitude: item.longitude,
                        locationLabel: item.locationLabel,
                        deliveryStatus: .syncedCloud,
                        meshHops: item.meshHops
                    )
                    try await firestoreRepository.createIncident(
                        uid: session.uid,
                        incident: incident,
                        isEmailVerified: session.isEmailVerified
                    )
                    let eventPayload = EmergencyEventWritePayload(
                        incidentId: item.incidentId,
                        userId: session.uid,
                        emergencyType: item.emergencyType,
                        status: item.status,
                        location: EmergencyLocationPayload(
                            latitude: item.latitude,
                            longitude: item.longitude,
                            label: item.locationLabel,
                            available: item.locationAvailable
                        ),
                        locationAccuracy: item.locationAccuracy,
                        relayStatus: .synced
                    )
                    try await firestoreRepository.createEmergencyEvent(
                        eventPayload,
                        isEmailVerified: session.isEmailVerified
                    )

                case .updateEmergencyStatus:
                    try await firestoreRepository.updateIncidentStatus(
                        uid: session.uid,
                        incidentId: item.incidentId,
                        currentStatus: .active,
                        newStatus: item.status,
                        deliveryStatus: .syncedCloud,
                        isEmailVerified: session.isEmailVerified
                    )
                    let updatePayload = EmergencyEventWritePayload(
                        incidentId: item.incidentId,
                        userId: session.uid,
                        emergencyType: item.emergencyType,
                        status: item.status,
                        location: EmergencyLocationPayload(
                            latitude: item.latitude,
                            longitude: item.longitude,
                            label: item.locationLabel,
                            available: item.locationAvailable
                        ),
                        locationAccuracy: item.locationAccuracy,
                        relayStatus: .synced
                    )
                    try await firestoreRepository.updateEmergencyEvent(
                        updatePayload,
                        isEmailVerified: session.isEmailVerified
                    )

                case .logBleRelay:
                    let relayLog = EmergencyRelayLogRecord(
                        id: item.id,
                        incidentId: item.incidentId,
                        relayUserId: session.uid,
                        relayDeviceReference: "iOS-BLE-Relay",
                        relayStatus: .syncedCloud,
                        hopCount: min(10, item.meshHops)
                    )
                    try await firestoreRepository.createRelayLog(
                        relayLog,
                        isEmailVerified: session.isEmailVerified
                    )
                }

                queuedItems = store.remove(id: item.id)
                syncedCount += 1
            } catch {
                queuedItems = store.markFailed(id: item.id, errorMessage: error.localizedDescription)
            }
        }

        if syncedCount > 0 {
            lastSyncSummary = "Synced \(syncedCount) queued record(s) to SafeHer cloud."
        }
    }
}
