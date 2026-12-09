import Foundation

enum QueuedOperationKind: String, Codable, Equatable {
    case createEmergencyIncident = "CREATE_EMERGENCY_INCIDENT"
    case updateEmergencyStatus = "UPDATE_EMERGENCY_STATUS"
    case logBleRelay = "LOG_BLE_RELAY"
}

enum QueuedSyncState: String, Codable, Equatable {
    case pending = "PENDING"
    case syncing = "SYNCING"
    case failed = "FAILED"
}

struct OfflineQueuedEmergencyItem: Codable, Identifiable, Equatable {
    let id: String
    let incidentId: String
    let userId: String
    let kind: QueuedOperationKind
    let triggerType: IncidentTriggerType
    let emergencyType: EmergencyEventType
    let status: IncidentStatus
    let silentMode: Bool
    let latitude: Double
    let longitude: Double
    let locationLabel: String
    let locationAvailable: Bool
    let locationAccuracy: Double
    let relayStatus: EmergencyRelayStatus
    let meshHops: Int
    let createdAtEpochSec: TimeInterval
    var retryCount: Int
    var syncState: QueuedSyncState
    var lastError: String?
}

/// File-protected local persistence queue for offline SOS records and BLE relay logs.
/// Uses `.completeFileProtection` and atomic writes; never stores plaintext PINs.
final class OfflineEmergencyStore {
    private let fileURL: URL
    private let encoder: JSONEncoder
    private let decoder: JSONDecoder
    private let queue = DispatchQueue(label: "com.safeher.ios.offlinequeue")

    init(directoryURL: URL? = nil, fileName: String = "safeher_offline_emergency_queue_v1.json") {
        let baseDir: URL
        if let directoryURL {
            baseDir = directoryURL
        } else {
            let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            baseDir = appSupport.appendingPathComponent("SafeHer", isDirectory: true)
        }
        try? FileManager.default.createDirectory(at: baseDir, withIntermediateDirectories: true)
        self.fileURL = baseDir.appendingPathComponent(fileName)
        self.encoder = JSONEncoder()
        self.decoder = JSONDecoder()
    }

    func loadAll() -> [OfflineQueuedEmergencyItem] {
        queue.sync {
            readItemsUnsafe()
        }
    }

    /// Deduplicates by `(incidentId, kind)` so retries or duplicate taps never emit duplicate Firestore records.
    @discardableResult
    func enqueue(_ item: OfflineQueuedEmergencyItem) -> [OfflineQueuedEmergencyItem] {
        queue.sync {
            var items = readItemsUnsafe()
            if let existingIndex = items.firstIndex(where: {
                $0.incidentId == item.incidentId && $0.kind == item.kind
            }) {
                items[existingIndex] = item
            } else {
                items.append(item)
            }
            writeItemsUnsafe(items)
            return items
        }
    }

    @discardableResult
    func remove(id: String) -> [OfflineQueuedEmergencyItem] {
        queue.sync {
            var items = readItemsUnsafe()
            items.removeAll { $0.id == id }
            writeItemsUnsafe(items)
            return items
        }
    }

    @discardableResult
    func markFailed(id: String, errorMessage: String) -> [OfflineQueuedEmergencyItem] {
        queue.sync {
            var items = readItemsUnsafe()
            if let index = items.firstIndex(where: { $0.id == id }) {
                items[index].retryCount += 1
                items[index].syncState = .failed
                items[index].lastError = errorMessage
                writeItemsUnsafe(items)
            }
            return items
        }
    }

    @discardableResult
    func clearAll() -> [OfflineQueuedEmergencyItem] {
        queue.sync {
            try? FileManager.default.removeItem(at: fileURL)
            return []
        }
    }

    private func readItemsUnsafe() -> [OfflineQueuedEmergencyItem] {
        guard let data = try? Data(contentsOf: fileURL),
              let decoded = try? decoder.decode([OfflineQueuedEmergencyItem].self, from: data) else {
            return []
        }
        return decoded
    }

    private func writeItemsUnsafe(_ items: [OfflineQueuedEmergencyItem]) {
        guard let data = try? encoder.encode(items) else { return }
        try? data.write(to: fileURL, options: [.atomic, .completeFileProtection])
    }
}
