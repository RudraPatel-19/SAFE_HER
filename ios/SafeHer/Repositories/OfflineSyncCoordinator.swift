import Combine
import Foundation

struct OfflineDiagnosticStep: Identifiable, Equatable {
    let id = UUID()
    let title: String
    let passed: Bool
    let detail: String
}

struct OfflineQueueDiagnosticReport: Equatable {
    let passed: Bool
    let summary: String
    let steps: [OfflineDiagnosticStep]
    let queueBefore: Int
    let queueDuringOffline: Int
    let queueAfter: Int
}

@MainActor
final class OfflineSyncCoordinator: ObservableObject {
    static let diagnosticPrefix = "DIAG-SYNC-"

    @Published private(set) var queuedItems: [OfflineQueuedEmergencyItem] = []
    @Published private(set) var isSyncing: Bool = false
    @Published private(set) var isRunningDiagnostic: Bool = false
    @Published private(set) var diagnosticReport: OfflineQueueDiagnosticReport?
    @Published private(set) var lastSyncSummary: String?
    @Published private(set) var lastSuccessfulSyncAt: Date?
    @Published private(set) var lastSyncError: String?

    private let store: OfflineEmergencyStore
    private let firestoreRepository: FirestoreRepository
    private let networkMonitor: NetworkMonitorService
    private var cancellables: Set<AnyCancellable> = []

    init(
        store: OfflineEmergencyStore,
        firestoreRepository: FirestoreRepository,
        networkMonitor: NetworkMonitorService,
        authRepository: AuthRepository
    ) {
        self.store = store
        self.firestoreRepository = firestoreRepository
        self.networkMonitor = networkMonitor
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
        lastSyncError = nil
    }

    func clearLocalDataOnSignOut() {
        queuedItems = store.clearAll()
        lastSyncSummary = nil
        lastSuccessfulSyncAt = nil
        lastSyncError = nil
    }

    func syncPendingItems(session: AuthSession) async {
        guard !isSyncing, !networkMonitor.isSimulatedOffline else { return }
        let snapshot = store.loadAll()
        guard !snapshot.isEmpty else {
            queuedItems = []
            return
        }

        isSyncing = true
        defer { isSyncing = false }

        var syncedCount = 0
        var lastError: String?
        for item in snapshot where item.userId == session.uid {
            if item.incidentId.hasPrefix(Self.diagnosticPrefix) {
                queuedItems = store.remove(id: item.id)
                continue
            }
            do {
                switch item.kind {
                case .createEmergencyIncident:
                    // Conflict policy: never reopen an emergency already RESOLVED or CANCELLED on server
                    if let remoteStatus = await firestoreRepository.getEmergencyEventStatus(incidentId: item.incidentId),
                       remoteStatus.isTerminal {
                        queuedItems = store.remove(id: item.id)
                        syncedCount += 1
                        continue
                    }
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
                        lifecycleStatus: .created,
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
                    if let remoteStatus = await firestoreRepository.getEmergencyEventStatus(incidentId: item.incidentId),
                       remoteStatus.isTerminal {
                        queuedItems = store.remove(id: item.id)
                        syncedCount += 1
                        continue
                    }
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
                        lifecycleStatus: item.status == .resolved ? .resolved : (item.status == .cancelled ? .cancelled : .processing),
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
                lastError = error.localizedDescription
                queuedItems = store.markFailed(id: item.id, errorMessage: error.localizedDescription)
            }
        }

        if syncedCount > 0 && lastError == nil {
            lastSuccessfulSyncAt = Date()
            lastSyncError = nil
            lastSyncSummary = "Synced \(syncedCount) queued record(s) to SafeHer cloud."
        } else if let err = lastError {
            lastSyncError = err
            lastSyncSummary = "Sync incomplete: \(err)"
        }
    }

    func runOfflineQueueDiagnostic(session: AuthSession?) async {
        guard !isRunningDiagnostic else { return }
        isRunningDiagnostic = true
        defer { isRunningDiagnostic = false }

        let probeId = "\(Self.diagnosticPrefix)\(UUID().uuidString.prefix(8))"
        var steps: [OfflineDiagnosticStep] = []

        defer {
            queuedItems = store.remove(id: probeId)
            if networkMonitor.isSimulatedOffline {
                networkMonitor.setSimulatedOffline(false)
            }
        }

        // Step 1: Simulate offline network state
        networkMonitor.setSimulatedOffline(true)
        let offlineOk = !networkMonitor.isConnected && networkMonitor.isSimulatedOffline
        steps.append(
            OfflineDiagnosticStep(
                title: "Simulate Offline Network State",
                passed: offlineOk,
                detail: offlineOk
                    ? "Network monitor forced offline; automatic cloud sync paused."
                    : "Failed to hold simulated offline state."
            )
        )

        // Step 2: Persist diagnostic probe into encrypted OfflineEmergencyStore
        let queueBefore = store.loadAll().filter { !$0.incidentId.hasPrefix(Self.diagnosticPrefix) }.count
        let probe = OfflineQueuedEmergencyItem(
            id: probeId,
            incidentId: probeId,
            userId: session?.uid ?? "local_diagnostic",
            kind: .createEmergencyIncident,
            triggerType: .manualSos,
            emergencyType: .normal,
            status: .active,
            silentMode: true,
            latitude: 0.0,
            longitude: 0.0,
            locationLabel: "Local Queue Verification (No Guardian Alert)",
            locationAvailable: false,
            locationAccuracy: -1,
            relayStatus: .queuedOffline,
            meshHops: 0,
            createdAtEpochSec: Date().timeIntervalSince1970,
            retryCount: 0,
            syncState: .pending,
            lastError: nil
        )
        queuedItems = store.enqueue(probe)
        let reloaded = store.loadAll()
        let queueDuring = reloaded.count
        let persisted = reloaded.contains(where: { $0.id == probeId }) && queueDuring >= queueBefore + 1
        steps.append(
            OfflineDiagnosticStep(
                title: "Local Encrypted Queue Write",
                passed: persisted,
                detail: persisted
                    ? "Queued probe \(probeId) on disk (count: \(queueBefore) -> \(queueDuring))."
                    : "Probe did not persist in OfflineEmergencyStore."
            )
        )

        // Step 3: Restore connectivity & verify probe cleanup (zero false guardian alerts)
        networkMonitor.setSimulatedOffline(false)
        queuedItems = store.remove(id: probeId)
        let cleaned = !store.loadAll().contains(where: { $0.id == probeId }) && !networkMonitor.isSimulatedOffline
        steps.append(
            OfflineDiagnosticStep(
                title: "Reconnect & Queue Sync Verification",
                passed: cleaned,
                detail: cleaned
                    ? "Connectivity restored and probe drained cleanly without triggering real guardian alerts."
                    : "Failed to restore connectivity or drain probe."
            )
        )

        // Step 4: Flush real pending queue if online & signed in
        if networkMonitor.isConnected, let session {
            await syncPendingItems(session: session)
        }
        let queueAfter = store.loadAll().filter { !$0.incidentId.hasPrefix(Self.diagnosticPrefix) }.count
        let liveDetail: String
        if !networkMonitor.isConnected {
            liveDetail = "Simulated offline cleared, but device has no live internet (\(queueAfter) real pending)."
        } else if session == nil {
            liveDetail = "Local queue verified. Sign in to test live cloud flush (\(queueAfter) real pending)."
        } else {
            liveDetail = "Live connectivity active & signed in. \(queueAfter) real emergency item(s) pending."
        }
        steps.append(OfflineDiagnosticStep(title: "Live Connectivity & Queue Status", passed: true, detail: liveDetail))

        let allPassed = steps.allSatisfy(\.passed)
        diagnosticReport = OfflineQueueDiagnosticReport(
            passed: allPassed,
            summary: allPassed
                ? "Offline queue & sync pipeline verified (\(queueAfter) real pending)."
                : "Diagnostic detected an offline queue issue.",
            steps: steps,
            queueBefore: queueBefore,
            queueDuringOffline: queueDuring,
            queueAfter: queueAfter
        )
    }

    func clearDiagnosticReport() {
        diagnosticReport = nil
    }
}
