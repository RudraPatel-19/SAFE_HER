import Combine
import Foundation

/// Central dependency graph for SafeHer iOS.
@MainActor
final class AppEnvironment: ObservableObject {
    let firebaseConfig: SafeHerFirebaseConfig
    let firebaseState: FirebaseBootstrapState
    let networkMonitor: NetworkMonitorService
    let pinStore: KeychainPinStore
    let offlineStore: OfflineEmergencyStore
    let authRepository: AuthRepository
    let firestoreRepository: FirestoreRepository
    let offlineSyncCoordinator: OfflineSyncCoordinator
    let locationService: LocationService
    let mapRoutingService: MapRoutingService
    let notificationService: NotificationService
    let pushMessagingService: PushMessagingService
    let storageRepository: StorageRepository
    let bluetoothRelayService: CoreBluetoothRelayService

    init() {
        let config = SafeHerFirebaseConfig.shared
        let bootstrapState = config.configureIfNeeded()
        self.firebaseConfig = config
        self.firebaseState = bootstrapState

        let network = NetworkMonitorService()
        let pins = KeychainPinStore()
        let offline = OfflineEmergencyStore()
        let authRepo = AuthRepository(firebaseConfig: config)
        let firestoreRepo = FirestoreRepository(firebaseConfig: config)
        let syncCoordinator = OfflineSyncCoordinator(
            store: offline,
            firestoreRepository: firestoreRepo,
            networkMonitor: network,
            authRepository: authRepo
        )
        let location = LocationService()
        let mapRouting = MapRoutingService()
        let notifications = NotificationService()
        let pushMessaging = PushMessagingService.shared
        let storageRepo = StorageRepository()
        let bluetooth = CoreBluetoothRelayService()

        self.networkMonitor = network
        self.pinStore = pins
        self.offlineStore = offline
        self.authRepository = authRepo
        self.firestoreRepository = firestoreRepo
        self.offlineSyncCoordinator = syncCoordinator
        self.locationService = location
        self.mapRoutingService = mapRouting
        self.notificationService = notifications
        self.pushMessagingService = pushMessaging
        self.storageRepository = storageRepo
        self.bluetoothRelayService = bluetooth

        pushMessaging.attach(firestoreRepository: firestoreRepo)

        bluetooth.onAcceptedRelayFrame = { [weak authRepo, weak syncCoordinator, weak notifications] frame in
            Task { @MainActor in
                await notifications?.postLocalAlert(
                    identifier: "ble-relay-\(frame.incidentToken)",
                    title: "Nearby SafeHer BLE Signal Detected",
                    body: "Anonymized emergency token \(frame.incidentToken) (hop \(frame.hopCount)) queued for cloud relay."
                )
                guard let session = authRepo?.currentSession else { return }
                let item = OfflineQueuedEmergencyItem(
                    id: "relay-\(frame.incidentToken)-\(frame.hopCount)",
                    incidentId: frame.incidentToken,
                    userId: session.uid,
                    kind: .logBleRelay,
                    triggerType: frame.isDuress ? .duressPin : .button,
                    emergencyType: frame.isDuress ? .duress : .normal,
                    status: .active,
                    silentMode: frame.isDuress,
                    latitude: 0.0,
                    longitude: 0.0,
                    locationLabel: "BLE Relay Hop \(frame.hopCount)",
                    locationAvailable: false,
                    locationAccuracy: -1.0,
                    relayStatus: .relayed,
                    meshHops: frame.hopCount,
                    createdAtEpochSec: TimeInterval(frame.createdAtEpochSec),
                    retryCount: 0,
                    syncState: .pending,
                    lastError: nil
                )
                syncCoordinator?.enqueue(item)
                await syncCoordinator?.syncPendingItems(session: session)
            }
        }
    }
}
