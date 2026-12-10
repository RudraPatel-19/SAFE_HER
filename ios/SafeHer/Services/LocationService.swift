import Combine
import CoreLocation
import Foundation

enum LocationFixState: String, Equatable {
    case current = "CURRENT"
    case lastKnown = "LAST_KNOWN"
    case unavailable = "UNAVAILABLE"
    case permissionDenied = "PERMISSION_DENIED"
    case gpsDisabled = "GPS_DISABLED"
    case timeout = "TIMEOUT"
}

struct CapturedLocation: Equatable {
    let latitude: Double
    let longitude: Double
    let horizontalAccuracy: Double
    let label: String
    let isAvailable: Bool
    let fixState: LocationFixState
    let capturedAt: Date?

    static func unavailable(state: LocationFixState = .unavailable, label: String = "Location unavailable") -> CapturedLocation {
        CapturedLocation(
            latitude: 0.0,
            longitude: 0.0,
            horizontalAccuracy: -1.0,
            label: label,
            isAvailable: false,
            fixState: state,
            capturedAt: nil
        )
    }

    static let unavailable = CapturedLocation(
        latitude: 0.0,
        longitude: 0.0,
        horizontalAccuracy: -1.0,
        label: "Location unavailable",
        isAvailable: false,
        fixState: .unavailable,
        capturedAt: nil
    )
}

@MainActor
final class LocationService: NSObject, ObservableObject {
    @Published private(set) var authorizationStatus: CLAuthorizationStatus
    @Published private(set) var latestLocation: CLLocation?
    @Published private(set) var lastUpdatedAt: Date?
    @Published private(set) var fixState: LocationFixState = .unavailable
    @Published private(set) var reverseGeocodedAddress: String?
    @Published private(set) var lastError: String?
    @Published private(set) var isBackgroundTrackingEnabled: Bool = false

    private let manager: CLLocationManager
    private let geocoder = CLGeocoder()
    private var singleFixContinuations: [CheckedContinuation<CapturedLocation, Never>] = []
    private var lastReverseGeocodedCoordinate: CLLocationCoordinate2D?
    private var lastReverseGeocodeAt: Date?

    override init() {
        let locationManager = CLLocationManager()
        self.manager = locationManager
        self.authorizationStatus = locationManager.authorizationStatus
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 10
        updateInitialFixState()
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

    func requestAlwaysAuthorization() {
        manager.requestAlwaysAuthorization()
    }

    func setBackgroundTrackingEnabled(_ enabled: Bool) {
        isBackgroundTrackingEnabled = enabled
        if enabled && authorizationStatus == .authorizedAlways {
            manager.allowsBackgroundLocationUpdates = true
            manager.pausesLocationUpdatesAutomatically = false
            manager.showsBackgroundLocationIndicator = true
            manager.startUpdatingLocation()
        } else {
            manager.allowsBackgroundLocationUpdates = false
            manager.showsBackgroundLocationIndicator = false
        }
    }

    func startUpdatingLocation() {
        guard CLLocationManager.locationServicesEnabled() else {
            fixState = .gpsDisabled
            lastError = "Location Services are turned off in iOS Settings."
            return
        }
        guard isAuthorized else {
            fixState = authorizationStatus == .denied || authorizationStatus == .restricted ? .permissionDenied : .unavailable
            requestWhenInUseAuthorization()
            return
        }
        manager.startUpdatingLocation()
    }

    func stopUpdatingLocation() {
        setBackgroundTrackingEnabled(false)
        manager.stopUpdatingLocation()
    }

    /// Captures a fresh or recent location fix with explicit state reporting (never fabricates coordinates).
    func captureCurrentLocation() async -> CapturedLocation {
        guard CLLocationManager.locationServicesEnabled() else {
            fixState = .gpsDisabled
            return .unavailable(state: .gpsDisabled, label: "Location Services disabled")
        }
        if !isAuthorized {
            let state: LocationFixState = (authorizationStatus == .denied || authorizationStatus == .restricted)
                ? .permissionDenied : .unavailable
            fixState = state
            return .unavailable(state: state, label: "Location permission required")
        }
        if let recent = latestLocation, abs(recent.timestamp.timeIntervalSinceNow) < 30 {
            fixState = .current
            return mapLocation(recent, state: .current)
        }
        return await withCheckedContinuation { continuation in
            singleFixContinuations.append(continuation)
            manager.requestLocation()
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 8_000_000_000)
                guard let self, !self.singleFixContinuations.isEmpty else { return }
                let fallback: CapturedLocation
                if let cached = self.latestLocation {
                    self.fixState = .lastKnown
                    fallback = self.mapLocation(cached, state: .lastKnown)
                } else {
                    self.fixState = .timeout
                    fallback = .unavailable(state: .timeout, label: "GPS fix timed out")
                }
                let pending = self.singleFixContinuations
                self.singleFixContinuations.removeAll()
                pending.forEach { $0.resume(returning: fallback) }
            }
        }
    }

    func reverseGeocodeIfNeeded(for location: CLLocation) async {
        if let lastCoord = lastReverseGeocodedCoordinate,
           let lastTime = lastReverseGeocodeAt,
           Date().timeIntervalSince(lastTime) < 60,
           CLLocation(latitude: lastCoord.latitude, longitude: lastCoord.longitude).distance(from: location) < 120 {
            return
        }
        lastReverseGeocodedCoordinate = location.coordinate
        lastReverseGeocodeAt = Date()
        do {
            let placemarks = try await geocoder.reverseGeocodeLocation(location)
            if let p = placemarks.first {
                let parts = [p.name, p.subLocality, p.locality, p.administrativeArea]
                    .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .filter { !$0.isEmpty }
                var seen = Set<String>()
                let deduped = parts.filter { seen.insert($0).inserted }
                if !deduped.isEmpty {
                    reverseGeocodedAddress = deduped.prefix(3).joined(separator: ", ")
                }
            }
        } catch {
            // Keep coordinates-only label honestly when reverse geocoding fails offline.
        }
    }

    private func updateInitialFixState() {
        if !CLLocationManager.locationServicesEnabled() {
            fixState = .gpsDisabled
        } else if authorizationStatus == .denied || authorizationStatus == .restricted {
            fixState = .permissionDenied
        } else {
            fixState = .unavailable
        }
    }

    private func mapLocation(_ location: CLLocation, state: LocationFixState) -> CapturedLocation {
        let latStr = String(format: "%.5f", location.coordinate.latitude)
        let lonStr = String(format: "%.5f", location.coordinate.longitude)
        let label = reverseGeocodedAddress?.isEmpty == false
            ? reverseGeocodedAddress!
            : "GPS \(latStr), \(lonStr)"
        return CapturedLocation(
            latitude: location.coordinate.latitude,
            longitude: location.coordinate.longitude,
            horizontalAccuracy: max(-1.0, location.horizontalAccuracy),
            label: label,
            isAvailable: true,
            fixState: state,
            capturedAt: location.timestamp
        )
    }
}

extension LocationService: CLLocationManagerDelegate {
    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor [weak self] in
            guard let self else { return }
            self.authorizationStatus = status
            if !CLLocationManager.locationServicesEnabled() {
                self.fixState = .gpsDisabled
                self.lastError = "Location Services are disabled in iOS Settings."
            } else if status == .denied || status == .restricted {
                self.fixState = .permissionDenied
                self.lastError = "Location access is disabled. SafeHer SOS can still log alerts without GPS coordinates."
            } else {
                self.lastError = nil
                if self.latestLocation == nil {
                    self.fixState = .unavailable
                }
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let newest = locations.last else { return }
        Task { @MainActor [weak self] in
            guard let self else { return }
            self.latestLocation = newest
            self.lastUpdatedAt = newest.timestamp
            self.fixState = .current
            self.lastError = nil
            await self.reverseGeocodeIfNeeded(for: newest)
            if !self.singleFixContinuations.isEmpty {
                let captured = self.mapLocation(newest, state: .current)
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
                let fallback: CapturedLocation
                if let cached = self.latestLocation {
                    self.fixState = .lastKnown
                    fallback = self.mapLocation(cached, state: .lastKnown)
                } else {
                    self.fixState = .unavailable
                    fallback = .unavailable(state: .unavailable, label: "Location unavailable")
                }
                let pending = self.singleFixContinuations
                self.singleFixContinuations.removeAll()
                pending.forEach { $0.resume(returning: fallback) }
            }
        }
    }
}
