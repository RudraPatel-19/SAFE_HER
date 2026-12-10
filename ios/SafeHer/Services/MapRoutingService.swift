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
    let travelModeLabel: String
    let providerLabel: String
    let steps: [String]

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

/// Native MapKit search and routing service with TTL caching, retries, turn-by-turn steps,
/// and explicit travel-mode reporting (never fabricates routes or places).
final class MapRoutingService {
    private struct TimedCacheEntry<T> {
        let value: T
        let expiresAt: Date
    }

    private var nearbyCache: [String: TimedCacheEntry<[NearbySafePlace]>] = [:]
    private let cacheLock = NSLock()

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

        let searchResponse = try await withRetry {
            try await MKLocalSearch(request: searchRequest).start()
        }
        guard let targetItem = searchResponse.mapItems.first else {
            throw MapRoutingError.destinationNotFound
        }

        let primaryResult = try? await requestDirections(
            from: originCoordinate,
            to: targetItem,
            transportType: transportType,
            modeLabel: transportType == .walking ? "Walking" : "Driving"
        )

        let resolvedRoutes: [RouteOption]
        if let primaryResult, !primaryResult.isEmpty {
            resolvedRoutes = primaryResult
        } else if transportType == .walking {
            // Explicit driving fallback when walking directions are unavailable for long distances
            let fallback = try await requestDirections(
                from: originCoordinate,
                to: targetItem,
                transportType: .automobile,
                modeLabel: "Driving (fallback)"
            )
            guard !fallback.isEmpty else { throw MapRoutingError.noRouteAvailable }
            resolvedRoutes = fallback
        } else {
            throw MapRoutingError.noRouteAvailable
        }

        return (
            destinationTitle: targetItem.name ?? trimmed,
            destinationCoordinate: targetItem.placemark.coordinate,
            routes: resolvedRoutes
        )
    }

    func calculateRoutes(
        from originCoordinate: CLLocationCoordinate2D,
        toCoordinate: CLLocationCoordinate2D,
        title: String,
        transportType: MKDirectionsTransportType = .walking
    ) async throws -> (destinationTitle: String, destinationCoordinate: CLLocationCoordinate2D, routes: [RouteOption]) {
        let targetItem = MKMapItem(placemark: MKPlacemark(coordinate: toCoordinate))
        targetItem.name = title

        let primaryResult = try? await requestDirections(
            from: originCoordinate,
            to: targetItem,
            transportType: transportType,
            modeLabel: transportType == .walking ? "Walking" : "Driving"
        )

        let resolvedRoutes: [RouteOption]
        if let primaryResult, !primaryResult.isEmpty {
            resolvedRoutes = primaryResult
        } else if transportType == .walking {
            let fallback = try await requestDirections(
                from: originCoordinate,
                to: targetItem,
                transportType: .automobile,
                modeLabel: "Driving (fallback)"
            )
            guard !fallback.isEmpty else { throw MapRoutingError.noRouteAvailable }
            resolvedRoutes = fallback
        } else {
            throw MapRoutingError.noRouteAvailable
        }

        return (
            destinationTitle: title,
            destinationCoordinate: toCoordinate,
            routes: resolvedRoutes
        )
    }

    private func requestDirections(
        from originCoordinate: CLLocationCoordinate2D,
        to targetItem: MKMapItem,
        transportType: MKDirectionsTransportType,
        modeLabel: String
    ) async throws -> [RouteOption] {
        let directionsRequest = MKDirections.Request()
        directionsRequest.source = MKMapItem(placemark: MKPlacemark(coordinate: originCoordinate))
        directionsRequest.destination = targetItem
        directionsRequest.transportType = transportType
        directionsRequest.requestsAlternateRoutes = true

        let response = try await withRetry {
            try await MKDirections(request: directionsRequest).calculate()
        }
        return response.routes.enumerated().map { index, route in
            let turnSteps = route.steps
                .map { step -> String in
                    let instruction = step.instructions.trimmingCharacters(in: .whitespacesAndNewlines)
                    if instruction.isEmpty { return "" }
                    if step.distance >= 10 {
                        return "\(instruction) (\(Int(step.distance)) m)"
                    }
                    return instruction
                }
                .filter { !$0.isEmpty }

            return RouteOption(
                name: route.name.isEmpty ? "Route \(index + 1)" : route.name,
                expectedTravelTimeSeconds: route.expectedTravelTime,
                distanceMeters: route.distance,
                polyline: route.polyline,
                routeTypeHint: index == 0 ? .balanced : .mainRoad,
                travelModeLabel: modeLabel,
                providerLabel: "Apple MapKit Directions",
                steps: turnSteps
            )
        }
    }

    func searchNearbySafePlaces(
        around center: CLLocationCoordinate2D,
        query: String,
        categoryLabel: String
    ) async throws -> [NearbySafePlace] {
        let cacheKey = String(format: "%@:%.2f:%.2f", query.lowercased(), center.latitude, center.longitude)
        if let cached = cachedPlaces(for: cacheKey) {
            return cached
        }

        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = query
        request.region = MKCoordinateRegion(
            center: center,
            latitudinalMeters: 8_000,
            longitudinalMeters: 8_000
        )
        let response = try await withRetry {
            try await MKLocalSearch(request: request).start()
        }
        let originLocation = CLLocation(latitude: center.latitude, longitude: center.longitude)

        let items = response.mapItems.prefix(12).map { item in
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

        storePlaces(items, for: cacheKey, ttlSeconds: 180)
        return items
    }

    private func cachedPlaces(for key: String) -> [NearbySafePlace]? {
        cacheLock.lock()
        defer { cacheLock.unlock() }
        guard let entry = nearbyCache[key], entry.expiresAt > Date() else {
            nearbyCache.removeValue(forKey: key)
            return nil
        }
        return entry.value
    }

    private func storePlaces(_ value: [NearbySafePlace], for key: String, ttlSeconds: TimeInterval) {
        cacheLock.lock()
        defer { cacheLock.unlock() }
        nearbyCache[key] = TimedCacheEntry(value: value, expiresAt: Date().addingTimeInterval(ttlSeconds))
    }

    private func withRetry<T>(maxAttempts: Int = 2, operation: () async throws -> T) async throws -> T {
        var lastError: Error?
        for attempt in 1...maxAttempts {
            do {
                return try await operation()
            } catch {
                lastError = error
                if attempt < maxAttempts {
                    try? await Task.sleep(nanoseconds: UInt64(attempt) * 400_000_000)
                }
            }
        }
        throw lastError ?? MapRoutingError.noRouteAvailable
    }
}
