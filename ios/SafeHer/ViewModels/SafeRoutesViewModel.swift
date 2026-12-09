import CoreLocation
import Foundation
import MapKit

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
    @Published var selectedPlaceFilter: String = "Police Station"

    @Published private(set) var isSearchingRoute: Bool = false
    @Published private(set) var isSearchingPlaces: Bool = false
    @Published var statusMessage: String?
    @Published var errorMessage: String?

    private let mapRoutingService: MapRoutingService
    private let locationService: LocationService
    private let authRepository: AuthRepository
    private let firestoreRepository: FirestoreRepository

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

    var selectedRoute: RouteOption? {
        routes.first { $0.id == selectedRouteId } ?? routes.first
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
