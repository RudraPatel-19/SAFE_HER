import Combine
import CoreBluetooth
import CryptoKit
import Foundation

/// Wire-compatible 18-byte SafeHer BLE emergency frame matching Android `BleEmergencyPacketCodec.kt`.
struct BleEmergencyFrame: Equatable, Identifiable {
    var id: String { "\(incidentToken)-\(hopCount)-\(createdAtEpochSec)" }
    let incidentToken: String   // 12-char uppercase hex (6 bytes)
    let isDuress: Bool
    let hopCount: Int           // 0..5
    let createdAtEpochSec: UInt32
    let ttlMinutes: Int         // 5..1275

    var expiresAtEpochSec: UInt64 {
        UInt64(createdAtEpochSec) + UInt64(ttlMinutes) * 60
    }

    func isExpired(at nowEpochSec: UInt64) -> Bool {
        nowEpochSec > expiresAtEpochSec
    }

    func nextHopFrame() -> BleEmergencyFrame? {
        guard hopCount < BleEmergencyPacketCodec.maxHops else { return nil }
        return BleEmergencyFrame(
            incidentToken: incidentToken,
            isDuress: isDuress,
            hopCount: hopCount + 1,
            createdAtEpochSec: createdAtEpochSec,
            ttlMinutes: ttlMinutes
        )
    }
}

enum BleEmergencyPacketCodec {
    static let serviceUUID = CBUUID(string: "FE9A")
    static let frameBytes = 18
    static let maxHops = 5
    static let defaultTtlMinutes = 60
    static let maxFutureSkewSec: UInt64 = 600 // 10 minutes max future clock skew

    private static let magic0: UInt8 = 0x53 // 'S'
    private static let magic1: UInt8 = 0x48 // 'H'
    private static let protocolVersion: UInt8 = 1

    private static var protocolHmacKey: SymmetricKey {
        let digest = SHA256.hash(data: Data("SafeHer.BLE.EmergencyRelay.Auth.v1".utf8))
        return SymmetricKey(data: Data(digest))
    }

    static func deriveIncidentToken(from incidentId: String) -> String {
        let digest = SHA256.hash(data: Data(incidentId.trimmingCharacters(in: .whitespacesAndNewlines).utf8))
        return digest.prefix(6).map { String(format: "%02X", $0) }.joined()
    }

    static func encode(_ frame: BleEmergencyFrame) -> Data? {
        let tokenBytes = hexToSixBytes(frame.incidentToken)
        guard tokenBytes.count == 6 else { return nil }

        let clampedHops = UInt8(max(0, min(maxHops, frame.hopCount)))
        let ttlUnits = UInt8(max(1, min(255, (max(5, min(1275, frame.ttlMinutes)) + 4) / 5)))
        let header: UInt8 = ((protocolVersion & 0x0F) << 4)
            | (frame.isDuress ? 0x08 : 0x00)
            | (clampedHops & 0x07)

        var payload = Data(capacity: frameBytes)
        payload.append(magic0)
        payload.append(magic1)
        payload.append(header)
        payload.append(contentsOf: tokenBytes)

        var tsBigEndian = frame.createdAtEpochSec.bigEndian
        withUnsafeBytes(of: &tsBigEndian) { payload.append(contentsOf: $0) }
        payload.append(ttlUnits)

        let mac = HMAC<SHA256>.authenticationCode(for: payload, using: protocolHmacKey)
        payload.append(contentsOf: Data(mac).prefix(4))
        return payload
    }

    static func decode(_ data: Data, nowEpochSec: UInt64 = UInt64(Date().timeIntervalSince1970)) -> BleEmergencyFrame? {
        guard data.count == frameBytes else { return nil }
        guard data[0] == magic0, data[1] == magic1 else { return nil }

        let header = data[2]
        let version = (header >> 4) & 0x0F
        guard version == protocolVersion else { return nil }

        let body = data.prefix(14)
        let receivedTag = data.suffix(4)
        let expectedMac = Data(HMAC<SHA256>.authenticationCode(for: body, using: protocolHmacKey)).prefix(4)
        guard constantTimeEquals(receivedTag, expectedMac) else { return nil }

        let isDuress = (header & 0x08) != 0
        let hopCount = Int(header & 0x07)
        guard hopCount <= maxHops else { return nil }

        let tokenHex = data[3..<9].map { String(format: "%02X", $0) }.joined()
        let ts: UInt32 = (UInt32(data[9]) << 24)
            | (UInt32(data[10]) << 16)
            | (UInt32(data[11]) << 8)
            | UInt32(data[12])
        let ttlMinutes = max(5, Int(data[13]) * 5)

        guard UInt64(ts) <= nowEpochSec + maxFutureSkewSec else { return nil }
        let frame = BleEmergencyFrame(
            incidentToken: tokenHex,
            isDuress: isDuress,
            hopCount: hopCount,
            createdAtEpochSec: ts,
            ttlMinutes: ttlMinutes
        )
        guard !frame.isExpired(at: nowEpochSec) else { return nil }
        return frame
    }

    private static func hexToSixBytes(_ hex: String) -> [UInt8] {
        let cleaned = hex.uppercased().filter { $0.isHexDigit }
        guard cleaned.count == 12 else { return [] }
        var out: [UInt8] = []
        var idx = cleaned.startIndex
        while idx < cleaned.endIndex {
            let next = cleaned.index(idx, offsetBy: 2)
            if let byte = UInt8(cleaned[idx..<next], radix: 16) {
                out.append(byte)
            }
            idx = next
        }
        return out
    }

    private static func constantTimeEquals(_ lhs: Data, _ rhs: Data) -> Bool {
        guard lhs.count == rhs.count else { return false }
        var diff: UInt8 = 0
        for (a, b) in zip(lhs, rhs) {
            diff |= (a ^ b)
        }
        return diff == 0
    }
}

/// Pure, unit-testable BLE relay decision engine (bounded replay deduplication, expiry, max-hop enforcement).
final class BleRelayEngine {
    static let maxTrackedTokens = 256

    private var seenExpiriesSec: [String: UInt64] = [:]
    private var insertionOrder: [String] = []

    enum ReceiveDecision: Equatable {
        case acceptedForRelay(BleEmergencyFrame, forwardedFrame: BleEmergencyFrame?)
        case ignoredDuplicate
        case rejectedInvalidOrExpired
    }

    func processIncomingData(_ raw: Data, nowEpochSec: UInt64 = UInt64(Date().timeIntervalSince1970)) -> ReceiveDecision {
        pruneExpired(nowEpochSec: nowEpochSec)
        guard let frame = BleEmergencyPacketCodec.decode(raw, nowEpochSec: nowEpochSec) else {
            return .rejectedInvalidOrExpired
        }
        if let expiry = seenExpiriesSec[frame.incidentToken], expiry >= nowEpochSec {
            return .ignoredDuplicate
        }
        if seenExpiriesSec.count >= Self.maxTrackedTokens, let oldest = insertionOrder.first {
            insertionOrder.removeFirst()
            seenExpiriesSec.removeValue(forKey: oldest)
        }
        seenExpiriesSec[frame.incidentToken] = frame.expiresAtEpochSec
        insertionOrder.append(frame.incidentToken)
        return .acceptedForRelay(frame, forwardedFrame: frame.nextHopFrame())
    }

    private func pruneExpired(nowEpochSec: UInt64) {
        let expiredKeys = seenExpiriesSec.compactMap { (key, exp) in exp < nowEpochSec ? key : nil }
        guard !expiredKeys.isEmpty else { return }
        let expiredSet = Set(expiredKeys)
        for key in expiredKeys {
            seenExpiriesSec.removeValue(forKey: key)
        }
        insertionOrder.removeAll { expiredSet.contains($0) }
    }

    func reset() {
        seenExpiriesSec.removeAll()
        insertionOrder.removeAll()
    }
}

/// Foreground-first CoreBluetooth controller for opt-in SafeHer-to-SafeHer emergency relay.
/// Explicitly respects iOS platform limits: iOS strips `CBAdvertisementDataServiceDataKey` in background
/// peripheral mode and throttles background scans, so active advertising requires the app in foreground.
final class CoreBluetoothRelayService: NSObject, ObservableObject {
    @Published private(set) var statusSummary: String = "Standby (opt-in required)"
    @Published private(set) var isScanning: Bool = false
    @Published private(set) var isBroadcasting: Bool = false
    @Published private(set) var detectedFrames: [BleEmergencyFrame] = []
    @Published private(set) var bluetoothStateText: String = "Not initialized"

    var onAcceptedRelayFrame: ((BleEmergencyFrame) -> Void)?

    private let engine = BleRelayEngine()
    private var centralManager: CBCentralManager?
    private var peripheralManager: CBPeripheralManager?
    private var pendingAdvertisement: Data?
    private var relayOptInEnabled: Bool = false

    func setRelayOptIn(_ enabled: Bool) {
        relayOptInEnabled = enabled
        if !enabled {
            stopScanning()
            statusSummary = "Relay opted out"
        } else {
            startScanning()
        }
    }

    func startScanning() {
        relayOptInEnabled = true
        if centralManager == nil {
            centralManager = CBCentralManager(delegate: self, queue: nil)
        } else if centralManager?.state == .poweredOn {
            beginFilteredScan()
        }
        DispatchQueue.main.async {
            self.isScanning = true
            self.statusSummary = "Foreground scanning for 0xFE9A emergency frames"
        }
    }

    func stopScanning() {
        centralManager?.stopScan()
        DispatchQueue.main.async {
            self.isScanning = false
            if !self.isBroadcasting {
                self.statusSummary = "Standby"
            }
        }
    }

    func startEmergencyBroadcast(incidentId: String, isDuress: Bool) {
        let frame = BleEmergencyFrame(
            incidentToken: BleEmergencyPacketCodec.deriveIncidentToken(from: incidentId),
            isDuress: isDuress,
            hopCount: 0,
            createdAtEpochSec: UInt32(Date().timeIntervalSince1970),
            ttlMinutes: BleEmergencyPacketCodec.defaultTtlMinutes
        )
        pendingAdvertisement = BleEmergencyPacketCodec.encode(frame)
        if peripheralManager == nil {
            peripheralManager = CBPeripheralManager(delegate: self, queue: nil)
        } else if peripheralManager?.state == .poweredOn {
            beginAdvertising()
        }
        DispatchQueue.main.async {
            self.isBroadcasting = true
            self.statusSummary = isDuress
                ? "Discreet BLE broadcast active (foreground)"
                : "Emergency BLE broadcast active (foreground)"
        }
    }

    func stopAll() {
        centralManager?.stopScan()
        peripheralManager?.stopAdvertising()
        pendingAdvertisement = nil
        DispatchQueue.main.async {
            self.isScanning = false
            self.isBroadcasting = false
            self.statusSummary = "Standby"
        }
    }

    private func beginFilteredScan() {
        centralManager?.scanForPeripherals(
            withServices: [BleEmergencyPacketCodec.serviceUUID],
            options: [CBCentralManagerScanOptionAllowDuplicatesKey: false]
        )
    }

    private func beginAdvertising() {
        guard let payload = pendingAdvertisement else { return }
        peripheralManager?.stopAdvertising()
        peripheralManager?.startAdvertising([
            CBAdvertisementDataServiceUUIDsKey: [BleEmergencyPacketCodec.serviceUUID],
            CBAdvertisementDataServiceDataKey: [BleEmergencyPacketCodec.serviceUUID: payload]
        ])
    }

    private static func describeState(_ state: CBManagerState) -> String {
        switch state {
        case .poweredOn: return "Powered On"
        case .poweredOff: return "Bluetooth Off"
        case .unauthorized: return "Permission Denied"
        case .unsupported: return "Unsupported on Simulator/Device"
        case .resetting: return "Resetting"
        case .unknown: return "Initializing"
        @unknown default: return "Unknown"
        }
    }
}

extension CoreBluetoothRelayService: CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        let label = Self.describeState(central.state)
        DispatchQueue.main.async {
            self.bluetoothStateText = label
        }
        if central.state == .poweredOn && relayOptInEnabled {
            beginFilteredScan()
        } else {
            DispatchQueue.main.async {
                self.isScanning = false
                if !self.isBroadcasting {
                    self.statusSummary = "Bluetooth: \(label)"
                }
            }
        }
    }

    func centralManager(
        _ central: CBCentralManager,
        didDiscover peripheral: CBPeripheral,
        advertisementData: [String: Any],
        rssi RSSI: NSNumber
    ) {
        guard relayOptInEnabled,
              let serviceData = advertisementData[CBAdvertisementDataServiceDataKey] as? [CBUUID: Data],
              let raw = serviceData[BleEmergencyPacketCodec.serviceUUID] else {
            return
        }
        switch engine.processIncomingData(raw) {
        case .acceptedForRelay(let frame, _):
            DispatchQueue.main.async {
                self.detectedFrames.insert(frame, at: 0)
                if self.detectedFrames.count > 50 {
                    self.detectedFrames.removeLast(self.detectedFrames.count - 50)
                }
                self.onAcceptedRelayFrame?(frame)
            }
        case .ignoredDuplicate, .rejectedInvalidOrExpired:
            break
        }
    }
}

extension CoreBluetoothRelayService: CBPeripheralManagerDelegate {
    func peripheralManagerDidUpdateState(_ peripheral: CBPeripheralManager) {
        let label = Self.describeState(peripheral.state)
        DispatchQueue.main.async {
            self.bluetoothStateText = label
        }
        if peripheral.state == .poweredOn, pendingAdvertisement != nil {
            beginAdvertising()
        }
    }
}
