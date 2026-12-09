import Combine
import CoreLocation
import Foundation

struct CapturedLocation: Equatable {
    let latitude: Double
    let longitude: Double
    let horizontalAccuracy: Double
    let label: String
    let isAvailable: Bool

    static let unavailable = CapturedLocation(
        latitude: 0.0,
        longitude: 0.0,
        horizontalAccuracy: -1.0,
        label: "Location unavailable",
        isAvailable: false
    )
}

@MainActor
final class LocationService: NSObject, ObservableObject {
    @Published private(set) var authorizationStatus: CLAuthorizationStatus
    @Published private(set) var latestLocation: CLLocation?
    @Published private(set) var lastError: String?

    private let manager: CLLocationManager
    private var singleFixContinuations: [CheckedContinuation<CapturedLocation, Never>] = []

    override init() {
        let locationManager = CLLocationManager()
        self.manager = locationManager
        self.authorizationStatus = locationManager.authorizationStatus
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 10
    }

    var isAuthorized: Bool {
        authorizationStatus == .authorizedWhenInUse || authorizationStatus == .authorizedAlways
    }

    var permissionSummary: String {
        switch authorizationStatus {
        case .authorizedAlways: return "Always Allowed"
        case .authorizedWhenInUse: return "Allowed While Using App"
        case .denied: return "Denied (enable in iOS Settings)"
        case .restricted: return "Restricted"
        case .notDetermined: return "Not Requested"
        @unknown default: return "Unknown"
        }
    }

    func requestWhenInUseAuthorization() {
        manager.requestWhenInUseAuthorization()
    }

    func startUpdatingLocation() {
        guard isAuthorized else {
            requestWhenInUseAuthorization()
            return
        }
        manager.startUpdatingLocation()
    }

    func stopUpdatingLocation() {
        manager.stopUpdatingLocation()
    }

    /// Captures a fresh or recent location fix without hanging if permissions are denied.
    func captureCurrentLocation() async -> CapturedLocation {
        if !isAuthorized {
            return .unavailable
        }
        if let recent = latestLocation, abs(recent.timestamp.timeIntervalSinceNow) < 30 {
            return Self.mapLocation(recent)
        }
        return await withCheckedContinuation { continuation in
            singleFixContinuations.append(continuation)
            manager.requestLocation()
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 5_000_000_000)
                guard let self, !self.singleFixContinuations.isEmpty else { return }
                let fallback = self.latestLocation.map(Self.mapLocation) ?? .unavailable
                let pending = self.singleFixContinuations
                self.singleFixContinuations.removeAll()
                pending.forEach { $0.resume(returning: fallback) }
            }
        }
    }

    private static func mapLocation(_ location: CLLocation) -> CapturedLocation {
        let latStr = String(format: "%.5f", location.coordinate.latitude)
        let lonStr = String(format: "%.5f", location.coordinate.longitude)
        return CapturedLocation(
            latitude: location.coordinate.latitude,
            longitude: location.coordinate.longitude,
            horizontalAccuracy: max(-1.0, location.horizontalAccuracy),
            label: "GPS \(latStr), \(lonStr)",
            isAvailable: true
        )
    }
}

extension LocationService: CLLocationManagerDelegate {
    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor [weak self] in
            self?.authorizationStatus = status
            if status == .denied || status == .restricted {
                self?.lastError = "Location access is disabled. SafeHer SOS can still log alerts without GPS coordinates."
            } else {
                self?.lastError = nil
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let newest = locations.last else { return }
        Task { @MainActor [weak self] in
            guard let self else { return }
            self.latestLocation = newest
            self.lastError = nil
            if !self.singleFixContinuations.isEmpty {
                let captured = Self.mapLocation(newest)
                let pending = self.singleFixContinuations
                self.singleFixContinuations.removeAll()
                pending.forEach { $0.resume(returning: captured) }
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor [weak self] in
            guard let self else { return }
            self.lastError = "Unable to determine current location."
            if !self.singleFixContinuations.isEmpty {
                let fallback = self.latestLocation.map(Self.mapLocation) ?? .unavailable
                let pending = self.singleFixContinuations
                self.singleFixContinuations.removeAll()
                pending.forEach { $0.resume(returning: fallback) }
            }
        }
    }
}
