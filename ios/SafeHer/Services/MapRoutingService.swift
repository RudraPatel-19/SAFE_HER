import CoreLocation
import Foundation
import MapKit

struct RouteOption: Identifiable {
    let id = UUID()
    let name: String
    let expectedTravelTimeSeconds: TimeInterval
    let distanceMeters: CLLocationDistance
    let polyline: MKPolyline
    let routeTypeHint: JourneyRouteType

    var etaMinutes: Int {
        max(1, Int(ceil(expectedTravelTimeSeconds / 60.0)))
    }

    var formattedDistance: String {
        if distanceMeters >= 1000 {
            return String(format: "%.1f km", distanceMeters / 1000.0)
        }
        return "\(Int(distanceMeters)) m"
    }
}

struct NearbySafePlace: Identifiable {
    let id = UUID()
    let name: String
    let category: String
    let address: String
    let phoneNumber: String?
    let coordinate: CLLocationCoordinate2D
    let distanceMeters: CLLocationDistance?

    var formattedDistance: String {
        guard let distanceMeters else { return "Distance unavailable" }
        if distanceMeters >= 1000 {
            return String(format: "%.1f km away", distanceMeters / 1000.0)
        }
        return "\(Int(distanceMeters)) m away"
    }
}

enum MapRoutingError: LocalizedError {
    case emptyDestination
    case destinationNotFound
    case noRouteAvailable

    var errorDescription: String? {
        switch self {
        case .emptyDestination:
            return "Enter a destination to calculate routes."
        case .destinationNotFound:
            return "No matching destination was found on Apple Maps."
        case .noRouteAvailable:
            return "No walking or driving route could be calculated right now."
        }
    }
}

/// Native MapKit search and routing service.
/// Uses Apple Maps directions & POI search directly without fabricating synthetic AI safety scores.
final class MapRoutingService {
    func calculateRoutes(
        from originCoordinate: CLLocationCoordinate2D,
        destinationQuery: String,
        transportType: MKDirectionsTransportType = .walking
    ) async throws -> (destinationTitle: String, destinationCoordinate: CLLocationCoordinate2D, routes: [RouteOption]) {
        let trimmed = destinationQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw MapRoutingError.emptyDestination }

        let searchRequest = MKLocalSearch.Request()
        searchRequest.naturalLanguageQuery = trimmed
        searchRequest.region = MKCoordinateRegion(
            center: originCoordinate,
            latitudinalMeters: 25_000,
            longitudinalMeters: 25_000
        )

        let searchResponse = try await MKLocalSearch(request: searchRequest).start()
        guard let targetItem = searchResponse.mapItems.first else {
            throw MapRoutingError.destinationNotFound
        }

        let directionsRequest = MKDirections.Request()
        directionsRequest.source = MKMapItem(placemark: MKPlacemark(coordinate: originCoordinate))
        directionsRequest.destination = targetItem
        directionsRequest.transportType = transportType
        directionsRequest.requestsAlternateRoutes = true

        let response = try await MKDirections(request: directionsRequest).calculate()
        guard !response.routes.isEmpty else {
            throw MapRoutingError.noRouteAvailable
        }

        let mapped = response.routes.enumerated().map { index, route in
            RouteOption(
                name: route.name.isEmpty ? "Route \(index + 1)" : route.name,
                expectedTravelTimeSeconds: route.expectedTravelTime,
                distanceMeters: route.distance,
                polyline: route.polyline,
                routeTypeHint: index == 0 ? .balanced : .mainRoad
            )
        }

        return (
            destinationTitle: targetItem.name ?? trimmed,
            destinationCoordinate: targetItem.placemark.coordinate,
            routes: mapped
        )
    }

    func searchNearbySafePlaces(
        around center: CLLocationCoordinate2D,
        query: String,
        categoryLabel: String
    ) async throws -> [NearbySafePlace] {
        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = query
        request.region = MKCoordinateRegion(
            center: center,
            latitudinalMeters: 8_000,
            longitudinalMeters: 8_000
        )
        let response = try await MKLocalSearch(request: request).start()
        let originLocation = CLLocation(latitude: center.latitude, longitude: center.longitude)

        return response.mapItems.prefix(10).map { item in
            let coord = item.placemark.coordinate
            let targetLocation = CLLocation(latitude: coord.latitude, longitude: coord.longitude)
            let distance = originLocation.distance(from: targetLocation)
            let addressParts = [
                item.placemark.thoroughfare,
                item.placemark.locality,
                item.placemark.administrativeArea
            ].compactMap { $0 }

            return NearbySafePlace(
                name: item.name ?? categoryLabel,
                category: categoryLabel,
                address: addressParts.isEmpty ? "Address unavailable" : addressParts.joined(separator: ", "),
                phoneNumber: item.phoneNumber,
                coordinate: coord,
                distanceMeters: distance
            )
        }
        .sorted { ($0.distanceMeters ?? .greatestFiniteMagnitude) < ($1.distanceMeters ?? .greatestFiniteMagnitude) }
    }
}
