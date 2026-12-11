import Combine
import Foundation

enum SosUiMode: Equatable {
    case idle
    case countdown(secondsRemaining: Int)
    case activeVisible(incidentId: String)
    /// Neutral appearance shown after Duress PIN is entered while alert remains silently active.
    case discreetStandby(incidentId: String)
}

@MainActor
final class SosViewModel: ObservableObject {
    @Published private(set) var mode: SosUiMode = .idle
    @Published private(set) var deliveryLabel: String = "Standby"
    @Published private(set) var lastLocationLabel: String = "Location not captured yet"
    @Published var isShowingPinSheet: Bool = false
    @Published var pinErrorMessage: String?
    @Published var statusBanner: String?
    @Published var errorMessage: String?
    @Published var enableBleOnSos: Bool = true

    private let authRepository: AuthRepository
    private let firestoreRepository: FirestoreRepository
    private let offlineSyncCoordinator: OfflineSyncCoordinator
    private let locationService: LocationService
    private let notificationService: NotificationService
    private let bluetoothRelayService: CoreBluetoothRelayService
    private let pinStore: KeychainPinStore

    private var countdownTask: Task<Void, Never>?
    private var lastCapturedLocation: CapturedLocation = .unavailable

    init(
        authRepository: AuthRepository,
        firestoreRepository: FirestoreRepository,
        offlineSyncCoordinator: OfflineSyncCoordinator,
        locationService: LocationService,
        notificationService: NotificationService,
        bluetoothRelayService: CoreBluetoothRelayService,
        pinStore: KeychainPinStore
    ) {
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
        self.offlineSyncCoordinator = offlineSyncCoordinator
        self.locationService = locationService
        self.notificationService = notificationService
        self.bluetoothRelayService = bluetoothRelayService
        self.pinStore = pinStore

        restoreActiveSessionIfAny()
    }

    var hasPinsConfigured: Bool {
        pinStore.hasConfiguredPins
    }

    var activeIncidentId: String? {
        switch mode {
        case .activeVisible(let id), .discreetStandby(let id):
            return id
        case .idle, .countdown:
            return nil
        }
    }

    private func restoreActiveSessionIfAny() {
        guard let persisted = pinStore.readActiveSession(), persisted.isActive else { return }
        if persisted.isDuress {
            // Keep UI completely neutral after relaunch while duress session stays active.
            mode = .discreetStandby(incidentId: persisted.incidentId)
            deliveryLabel = "Standby"
        } else {
            mode = .activeVisible(incidentId: persisted.incidentId)
            deliveryLabel = "Emergency active (restored)"
        }
    }

    func beginCountdown(seconds: Int = 3) {
        guard case .idle = mode else { return }
        errorMessage = nil
        statusBanner = nil
        countdownTask?.cancel()

        countdownTask = Task { [weak self] in
            guard let self else { return }
            for remaining in stride(from: seconds, through: 1, by: -1) {
                self.mode = .countdown(secondsRemaining: remaining)
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                if Task.isCancelled { return }
            }
            await self.activateEmergency()
        }
    }

    func cancelCountdown() {
        countdownTask?.cancel()
        countdownTask = nil
        if case .countdown = mode {
            mode = .idle
            statusBanner = "SOS activation cancelled before dispatch."
        }
    }

    func requestStopWithPin() {
        pinErrorMessage = nil
        guard activeIncidentId != nil else { return }
        if !pinStore.hasConfiguredPins {
            errorMessage = "Configure your 4-digit Normal and Duress PINs in Settings to verify deactivation. Resolving without PIN for initial setup."
            Task { await resolveEmergency(byNormalPin: true) }
            return
        }
        isShowingPinSheet = true
    }

    func handlePinSubmission(_ enteredPin: String) {
        let outcome = pinStore.verify(enteredPin: enteredPin)
        switch outcome {
        case .normalPin:
            pinErrorMessage = nil
            isShowingPinSheet = false
            Task { await resolveEmergency(byNormalPin: true) }

        case .duressPin:
            pinErrorMessage = nil
            isShowingPinSheet = false
            Task { await escalateToDuressSilently() }

        case .incorrect(let remaining):
            pinErrorMessage = "Incorrect PIN. \(remaining) attempt(s) remaining before temporary lockout."

        case .lockedOut(let until):
            let mins = max(1, Int(ceil(until.timeIntervalSinceNow / 60.0)))
            pinErrorMessage = "Too many incorrect attempts. Try again in about \(mins) minute(s)."

        case .notConfigured:
            isShowingPinSheet = false
            Task { await resolveEmergency(byNormalPin: true) }
        }
    }

    private func activateEmergency() async {
        let incidentId = "sos_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(16))"
        mode = .activeVisible(incidentId: incidentId)
        deliveryLabel = "Capturing location..."

        locationService.startUpdatingLocation()
        let captured = await locationService.captureCurrentLocation()
        lastCapturedLocation = captured
        lastLocationLabel = captured.label

        pinStore.saveActiveSession(
            PersistedEmergencySession(
                incidentId: incidentId,
                isDuress: false,
                isActive: true,
                startedAtEpochSec: Date().timeIntervalSince1970
            )
        )

        if enableBleOnSos {
            bluetoothRelayService.startEmergencyBroadcast(incidentId: incidentId, isDuress: false)
        }

        await notificationService.postLocalAlert(
            identifier: "sos-active-\(incidentId)",
            title: "SafeHer Emergency Active",
            body: "Emergency record \(incidentId) is active. Enter your 4-digit PIN in SafeHer to deactivate."
        )

        guard let session = authRepository.currentSession else {
            deliveryLabel = "Local only (sign in required for cloud sync)"
            statusBanner = "Emergency active locally. Note: SafeHer does not automatically call emergency services—dial local emergency numbers directly if needed."
            return
        }

        let incident = IncidentRecord(
            id: incidentId,
            triggerType: .button,
            status: .active,
            silentMode: false,
            latitude: captured.latitude,
            longitude: captured.longitude,
            locationLabel: captured.label,
            deliveryStatus: .syncedCloud,
            meshHops: 0
        )

        let eventPayload = EmergencyEventWritePayload(
            incidentId: incidentId,
            userId: session.uid,
            emergencyType: .normal,
            status: .active,
            location: EmergencyLocationPayload(
                latitude: captured.latitude,
                longitude: captured.longitude,
                label: captured.label,
                available: captured.isAvailable
            ),
            locationAccuracy: captured.horizontalAccuracy,
            relayStatus: enableBleOnSos ? .advertisingBle : .synced
        )

        do {
            try await firestoreRepository.createIncident(
                uid: session.uid,
                incident: incident,
                isEmailVerified: session.isEmailVerified
            )
            try await firestoreRepository.createEmergencyEvent(
                eventPayload,
                isEmailVerified: session.isEmailVerified
            )
            deliveryLabel = enableBleOnSos
                ? "Recorded in SafeHer Cloud + Foreground BLE Active"
                : "Recorded in SafeHer Cloud"
            statusBanner = "Emergency recorded in SafeHer Cloud. SafeHer does not automatically dispatch police or ambulance—call your local emergency number directly if in immediate danger."
        } catch {
            enqueueOfflineEmergency(
                incidentId: incidentId,
                userId: session.uid,
                kind: .createEmergencyIncident,
                triggerType: .button,
                emergencyType: .normal,
                status: .active,
                silentMode: false,
                captured: captured
            )
            deliveryLabel = enableBleOnSos
                ? "Queued Offline + Foreground BLE Active"
                : "Queued Offline (will sync automatically when online)"
            statusBanner = "No cloud connection right now. Your emergency record is safely queued on-device and will sync when connectivity returns."
        }
    }

    private func resolveEmergency(byNormalPin: Bool) async {
        guard let incidentId = activeIncidentId else { return }
        pinStore.clearActiveSession()
        bluetoothRelayService.stopAll()
        locationService.stopUpdatingLocation()
        mode = .idle
        deliveryLabel = "Standby"
        statusBanner = byNormalPin
            ? "Emergency resolved and deactivated."
            : "Emergency session ended."

        guard let session = authRepository.currentSession else { return }

        let updatePayload = EmergencyEventWritePayload(
            incidentId: incidentId,
            userId: session.uid,
            emergencyType: .normal,
            status: .resolved,
            location: EmergencyLocationPayload(
                latitude: lastCapturedLocation.latitude,
                longitude: lastCapturedLocation.longitude,
                label: lastCapturedLocation.label,
                available: lastCapturedLocation.isAvailable
            ),
            locationAccuracy: lastCapturedLocation.horizontalAccuracy,
            relayStatus: .synced
        )

        do {
            try await firestoreRepository.updateIncidentStatus(
                uid: session.uid,
                incidentId: incidentId,
                currentStatus: .active,
                newStatus: .resolved,
                deliveryStatus: .syncedCloud,
                isEmailVerified: session.isEmailVerified
            )
            try await firestoreRepository.updateEmergencyEvent(
                updatePayload,
                isEmailVerified: session.isEmailVerified
            )
        } catch {
            enqueueOfflineEmergency(
                incidentId: incidentId,
                userId: session.uid,
                kind: .updateEmergencyStatus,
                triggerType: .button,
                emergencyType: .normal,
                status: .resolved,
                silentMode: false,
                captured: lastCapturedLocation
            )
        }
    }

    /// Duress PIN entered: outwardly switches UI to neutral standby while silently creating
    /// a dedicated `DURESS` + `ACTIVE` emergency event (honoring `firestore.rules` immutability
    /// of `emergencyType` on update) and continuing foreground BLE broadcast.
    private func escalateToDuressSilently() async {
        guard activeIncidentId != nil else { return }
        let duressIncidentId = "dur_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(16))"
        mode = .discreetStandby(incidentId: duressIncidentId)
        deliveryLabel = "Standby"
        statusBanner = nil
        errorMessage = nil

        pinStore.saveActiveSession(
            PersistedEmergencySession(
                incidentId: duressIncidentId,
                isDuress: true,
                isActive: true,
                startedAtEpochSec: Date().timeIntervalSince1970
            )
        )

        if enableBleOnSos {
            bluetoothRelayService.startEmergencyBroadcast(incidentId: duressIncidentId, isDuress: true)
        }

        let captured = await locationService.captureCurrentLocation()
        lastCapturedLocation = captured

        guard let session = authRepository.currentSession else { return }

        let duressIncident = IncidentRecord(
            id: duressIncidentId,
            triggerType: .duressPin,
            status: .active,
            silentMode: true,
            latitude: captured.latitude,
            longitude: captured.longitude,
            locationLabel: captured.label,
            deliveryStatus: .syncedCloud,
            meshHops: 0
        )

        let duressPayload = EmergencyEventWritePayload(
            incidentId: duressIncidentId,
            userId: session.uid,
            emergencyType: .duress,
            status: .active,
            location: EmergencyLocationPayload(
                latitude: captured.latitude,
                longitude: captured.longitude,
                label: captured.label,
                available: captured.isAvailable
            ),
            locationAccuracy: captured.horizontalAccuracy,
            relayStatus: enableBleOnSos ? .advertisingBle : .synced
        )

        do {
            try await firestoreRepository.createIncident(
                uid: session.uid,
                incident: duressIncident,
                isEmailVerified: session.isEmailVerified
            )
            try await firestoreRepository.createEmergencyEvent(
                duressPayload,
                isEmailVerified: session.isEmailVerified
            )
        } catch {
            enqueueOfflineEmergency(
                incidentId: duressIncidentId,
                userId: session.uid,
                kind: .createEmergencyIncident,
                triggerType: .duressPin,
                emergencyType: .duress,
                status: .active,
                silentMode: true,
                captured: captured
            )
        }
    }

    private func enqueueOfflineEmergency(
        incidentId: String,
        userId: String,
        kind: QueuedOperationKind,
        triggerType: IncidentTriggerType,
        emergencyType: EmergencyEventType,
        status: IncidentStatus,
        silentMode: Bool,
        captured: CapturedLocation
    ) {
        let item = OfflineQueuedEmergencyItem(
            id: "\(incidentId)-\(kind.rawValue)-\(emergencyType.rawValue)-\(status.rawValue)",
            incidentId: incidentId,
            userId: userId,
            kind: kind,
            triggerType: triggerType,
            emergencyType: emergencyType,
            status: status,
            silentMode: silentMode,
            latitude: captured.latitude,
            longitude: captured.longitude,
            locationLabel: captured.label,
            locationAvailable: captured.isAvailable,
            locationAccuracy: captured.horizontalAccuracy,
            relayStatus: enableBleOnSos ? .advertisingBle : .queuedOffline,
            meshHops: 0,
            createdAtEpochSec: Date().timeIntervalSince1970,
            retryCount: 0,
            syncState: .pending,
            lastError: nil
        )
        offlineSyncCoordinator.enqueue(item)
    }
}
