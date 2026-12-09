import CoreLocation
import FirebaseFirestore
import Foundation
import MapKit

enum HeatmapSourceType: String, Equatable {
    case communityUnverified = "COMMUNITY_UNVERIFIED"
    case communityReviewed = "COMMUNITY_REVIEWED"
    case activeEmergency = "ACTIVE_EMERGENCY"
    case safeHaven = "SAFE_HAVEN"
}

struct CrimeHeatPointRecord: Identifiable {
    let id: String
    let coordinate: CLLocationCoordinate2D
    let weight: Double
    let severity: String
    let category: String
    let sourceType: HeatmapSourceType
    let radiusMeters: CLLocationDistance
}

@MainActor
final class SafeRoutesViewModel: ObservableObject {
    @Published var destinationQuery: String = ""
    @Published var selectedRouteType: JourneyRouteType = .balanced
    @Published var checkInMinutes: Int = 10
    @Published private(set) var destinationTitle: String = ""
    @Published private(set) var destinationCoordinate: CLLocationCoordinate2D?
    @Published private(set) var routes: [RouteOption] = []
    @Published var selectedRouteId: UUID?
    @Published private(set) var activeJourney: SafeJourneyRecord?

    @Published private(set) var nearbyPlaces: [NearbySafePlace] = []
    @Published private(set) var mapPolicePlaces: [NearbySafePlace] = []
    @Published private(set) var mapHospitalPlaces: [NearbySafePlace] = []
    @Published private(set) var communityReports: [CommunityReportRecord] = []
    @Published var selectedPlaceFilter: String = "Police Station"
    @Published var showHeatmap: Bool = true
    @Published var heatmapCategoryFilter: String = "ALL"

    @Published private(set) var isSearchingRoute: Bool = false
    @Published private(set) var isSearchingPlaces: Bool = false
    @Published var statusMessage: String?
    @Published var errorMessage: String?

    private let mapRoutingService: MapRoutingService
    private let locationService: LocationService
    private let authRepository: AuthRepository
    private let firestoreRepository: FirestoreRepository
    private var reportsListener: ListenerRegistration?

    init(
        mapRoutingService: MapRoutingService,
        locationService: LocationService,
        authRepository: AuthRepository,
        firestoreRepository: FirestoreRepository
    ) {
        self.mapRoutingService = mapRoutingService
        self.locationService = locationService
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
    }

    deinit {
        reportsListener?.remove()
    }

    func startObservingCommunityReports() {
        guard reportsListener == nil else { return }
        reportsListener = firestoreRepository.observeCommunityReports(limit: 40) { [weak self] reports in
            Task { @MainActor in
                self?.communityReports = reports
            }
        }
    }

    var selectedRoute: RouteOption? {
        routes.first { $0.id == selectedRouteId } ?? routes.first
    }

    /// Real Firestore-backed Safety Heatmap points distinguishing unverified vs reviewed vs safe haven.
    /// Zero fake/static hotspots — returns empty array when 0 real geo-tagged reports exist.
    var crimeHeatmapPoints: [CrimeHeatPointRecord] {
        communityReports.compactMap { report in
            guard report.hasRealCoordinates,
                  report.status != .resolved,
                  !(report.latitude == 0.0 && report.longitude == 0.0) else {
                return nil
            }
            if heatmapCategoryFilter != "ALL" && report.category.rawValue != heatmapCategoryFilter {
                return nil
            }
            let sourceType: HeatmapSourceType = {
                if report.category == .safeHaven { return .safeHaven }
                if report.status == .reviewed { return .communityReviewed }
                return .communityUnverified
            }()
            let baseWeight: Double = {
                if report.category == .safeHaven { return 0.30 }
                switch report.severity {
                case .high: return 0.90
                case .medium: return 0.62
                case .low: return 0.35
                }
            }()
            let catBoost: Double = (report.category == .harassment || report.category == .unsafeLocation) ? 0.08 : 0.0
            let weight = min(1.0, baseWeight + catBoost)
            let radius: CLLocationDistance = {
                if report.category == .safeHaven { return 220 }
                switch report.severity {
                case .high: return 380
                case .medium: return 260
                case .low: return 180
                }
            }()
            return CrimeHeatPointRecord(
                id: "heat_\(report.id)",
                coordinate: CLLocationCoordinate2D(latitude: report.latitude, longitude: report.longitude),
                weight: weight,
                severity: report.severity.rawValue,
                category: report.category.rawValue,
                sourceType: sourceType,
                radiusMeters: radius
            )
        }
    }

    func loadMapSafetyLayers(around centerOverride: CLLocationCoordinate2D? = nil) async {
        // 1. Load genuine geo-tagged Firestore community reports for incident pins + Crime Heatmap
        if let reports = try? await firestoreRepository.fetchCommunityReports(limit: 40) {
            communityReports = reports
        }

        // 2. Determine search anchor (explicit center or real GPS)
        let anchor: CLLocationCoordinate2D?
        if let centerOverride {
            anchor = centerOverride
        } else {
            let current = await locationService.captureCurrentLocation()
            anchor = current.isAvailable
                ? CLLocationCoordinate2D(latitude: current.latitude, longitude: current.longitude)
                : nil
        }

        guard let center = anchor else { return }

        async let policeTask = try? mapRoutingService.searchNearbySafePlaces(
            around: center,
            query: "Police Station",
            categoryLabel: "Police Station"
        )
        async let hospitalTask = try? mapRoutingService.searchNearbySafePlaces(
            around: center,
            query: "Hospital",
            categoryLabel: "Hospital"
        )

        let (police, hospitals) = await (policeTask, hospitalTask)
        if let police { mapPolicePlaces = police }
        if let hospitals { mapHospitalPlaces = hospitals }
    }

    func submitGeoIncidentReport(
        category: CommunityReportCategory,
        severity: CommunityReportSeverity,
        locationLabel: String,
        description: String,
        anonymous: Bool,
        coordinate: CLLocationCoordinate2D
    ) async {
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return
        }
        errorMessage = nil
        statusMessage = nil

        let report = CommunityReportRecord(
            id: "rep_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(14))",
            authorUid: session.uid,
            visibility: "COMMUNITY",
            anonymous: anonymous,
            reporterLabel: anonymous ? "Anonymous" : (session.displayName.isEmpty ? "SafeHer Member" : session.displayName),
            category: category,
            severity: severity,
            locationLabel: locationLabel,
            mapX: 0.5,
            mapY: 0.5,
            latitude: coordinate.latitude,
            longitude: coordinate.longitude,
            hasRealCoordinates: !(coordinate.latitude == 0.0 && coordinate.longitude == 0.0),
            description: description,
            hasEvidencePhoto: false,
            status: .open
        )

        do {
            try await firestoreRepository.submitCommunityReport(
                report,
                isEmailVerified: session.isEmailVerified
            )
            statusMessage = "Geo-tagged safety report published to live map & heatmap."
            if let refreshed = try? await firestoreRepository.fetchCommunityReports(limit: 40) {
                communityReports = refreshed
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func findRoutes() async {
        errorMessage = nil
        statusMessage = nil
        isSearchingRoute = true
        defer { isSearchingRoute = false }

        let current = await locationService.captureCurrentLocation()
        guard current.isAvailable else {
            errorMessage = "Location permission is required to calculate routes from your current position."
            return
        }

        do {
            let origin = CLLocationCoordinate2D(latitude: current.latitude, longitude: current.longitude)
            let result = try await mapRoutingService.calculateRoutes(
                from: origin,
                destinationQuery: destinationQuery,
                transportType: .walking
            )
            destinationTitle = result.destinationTitle
            destinationCoordinate = result.destinationCoordinate
            routes = result.routes
            selectedRouteId = result.routes.first?.id
            await loadMapSafetyLayers(around: result.destinationCoordinate)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func startJourneyLog() async {
        guard let route = selectedRoute else { return }
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return
        }
        errorMessage = nil
        statusMessage = nil

        let journey = SafeJourneyRecord(
            id: "jrn_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(14))",
            originLabel: locationService.latestLocation != nil ? "Current GPS Location" : "Starting Point",
            destinationLabel: destinationTitle.isEmpty ? destinationQuery : destinationTitle,
            routeType: selectedRouteType,
            etaMinutes: route.etaMinutes,
            checkInMinutes: checkInMinutes,
            status: .active,
            sharedWithGuardians: false,
            autoSosEnabled: false,
            missedCheckIns: 0,
            localDistanceMeters: route.distanceMeters
        )

        do {
            try await firestoreRepository.createJourney(
                uid: session.uid,
                journey: journey,
                isEmailVerified: session.isEmailVerified
            )
            activeJourney = journey
            statusMessage = "Journey check-in started (\(route.etaMinutes) min ETA). Tap 'Arrived Safely' when done."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func markJourneyArrived() async {
        guard let journey = activeJourney, let session = authRepository.currentSession else { return }
        do {
            try await firestoreRepository.updateJourneyStatus(
                uid: session.uid,
                journeyId: journey.id,
                status: .completed,
                isEmailVerified: session.isEmailVerified
            )
            activeJourney = nil
            statusMessage = "Journey marked completed."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func loadNearbySafePlaces(category: String? = nil) async {
        let query = category ?? selectedPlaceFilter
        selectedPlaceFilter = query
        isSearchingPlaces = true
        errorMessage = nil
        defer { isSearchingPlaces = false }

        let current = await locationService.captureCurrentLocation()
        guard current.isAvailable else {
            errorMessage = "Enable Location access to find nearby \(query.lowercased())s via Apple Maps."
            nearbyPlaces = []
            return
        }

        do {
            let center = CLLocationCoordinate2D(latitude: current.latitude, longitude: current.longitude)
            nearbyPlaces = try await mapRoutingService.searchNearbySafePlaces(
                around: center,
                query: query,
                categoryLabel: query
            )
        } catch {
            errorMessage = "Could not load nearby \(query.lowercased())s right now."
        }
    }
}
