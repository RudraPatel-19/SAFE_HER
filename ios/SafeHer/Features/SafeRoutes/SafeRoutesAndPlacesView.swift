import MapKit
import SwiftUI

struct SafeRoutesAndPlacesView: View {
    @ObservedObject var viewModel: SafeRoutesViewModel
    @ObservedObject var locationService: LocationService

    @State private var selectedSection: Int = 0
    @State private var cameraPosition: MapCameraPosition = .userLocation(fallback: .automatic)

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("Section", selection: $selectedSection) {
                    Text("Routes").tag(0)
                    Text("Safe Places").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)

                if selectedSection == 0 {
                    routesContent
                } else {
                    safePlacesContent
                }
            }
            .background(SafeHerTheme.background)
            .navigationTitle(selectedSection == 0 ? "Safe Routes" : "Nearby Safe Places")
            .onAppear {
                if !locationService.isAuthorized {
                    locationService.requestWhenInUseAuthorization()
                }
            }
        }
    }

    private var routesContent: some View {
        ScrollView {
            VStack(spacing: 14) {
                Map(position: $cameraPosition) {
                    UserAnnotation()
                    if let destCoord = viewModel.destinationCoordinate {
                        Marker(viewModel.destinationTitle, coordinate: destCoord)
                            .tint(SafeHerTheme.darkLavender)
                    }
                    if let route = viewModel.selectedRoute {
                        MapPolyline(route.polyline)
                            .stroke(SafeHerTheme.darkLavender, lineWidth: 5)
                    }
                }
                .mapControls {
                    MapUserLocationButton()
                    MapCompass()
                }
                .frame(height: 240)
                .clipShape(RoundedRectangle(cornerRadius: SafeHerTheme.cornerRadius, style: .continuous))

                SafeHerStatusBanner(
                    message: "Apple Maps walking directions with real ETA and distance. SafeHer iOS does not fabricate synthetic AI safety scores.",
                    tone: .info
                )

                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .danger)
                }
                if let status = viewModel.statusMessage {
                    SafeHerStatusBanner(message: status, tone: .success)
                }

                SafeHerCard {
                    VStack(spacing: 12) {
                        TextField("Enter destination address or landmark", text: $viewModel.destinationQuery)
                            .textFieldStyle(.roundedBorder)

                        Picker("Preferred Route Label", selection: $viewModel.selectedRouteType) {
                            ForEach(JourneyRouteType.allCases) { type in
                                Text(type.displayName).tag(type)
                            }
                        }
                        .pickerStyle(.menu)
                        .frame(maxWidth: .infinity, alignment: .leading)

                        SafeHerPrimaryButton(
                            title: "Find Apple Maps Routes",
                            systemImage: "magnifyingglass",
                            isLoading: viewModel.isSearchingRoute
                        ) {
                            Task { await viewModel.findRoutes() }
                        }
                    }
                }

                if !viewModel.routes.isEmpty {
                    SafeHerCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Available Routes")
                                .font(.headline)
                            ForEach(viewModel.routes) { route in
                                Button {
                                    viewModel.selectedRouteId = route.id
                                } label: {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(route.name)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(SafeHerTheme.primaryText)
                                            Text("\(route.etaMinutes) min • \(route.formattedDistance)")
                                                .font(.caption)
                                                .foregroundStyle(SafeHerTheme.secondaryText)
                                        }
                                        Spacer()
                                        if viewModel.selectedRoute?.id == route.id {
                                            Image(systemName: "checkmark.circle.fill")
                                                .foregroundStyle(SafeHerTheme.darkLavender)
                                        }
                                    }
                                    .padding(10)
                                    .background(SafeHerTheme.background)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                                }
                                .buttonStyle(.plain)
                            }

                            if viewModel.activeJourney == nil {
                                SafeHerPrimaryButton(
                                    title: "Start Check-In Journey",
                                    systemImage: "figure.walk"
                                ) {
                                    Task { await viewModel.startJourneyLog() }
                                }
                            } else {
                                SafeHerPrimaryButton(
                                    title: "Mark Arrived Safely",
                                    systemImage: "checkmark.seal.fill",
                                    tint: SafeHerTheme.safeGreen
                                ) {
                                    Task { await viewModel.markJourneyArrived() }
                                }
                            }
                        }
                    }
                }
            }
            .padding(16)
        }
    }

    private var safePlacesContent: some View {
        ScrollView {
            VStack(spacing: 14) {
                HStack(spacing: 8) {
                    ForEach(["Police Station", "Hospital", "Pharmacy"], id: \.self) { category in
                        Button(category) {
                            Task { await viewModel.loadNearbySafePlaces(category: category) }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(
                            viewModel.selectedPlaceFilter == category
                                ? SafeHerTheme.darkLavender
                                : SafeHerTheme.lightLavender
                        )
                        .foregroundStyle(viewModel.selectedPlaceFilter == category ? .white : SafeHerTheme.primaryText)
                    }
                }

                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .warning)
                }

                if viewModel.isSearchingPlaces {
                    ProgressView("Searching Apple Maps nearby...")
                        .padding(.top, 24)
                } else if viewModel.nearbyPlaces.isEmpty {
                    SafeHerCard {
                        VStack(spacing: 10) {
                            Text("No nearby \(viewModel.selectedPlaceFilter.lowercased())s loaded yet.")
                                .font(.subheadline)
                            Button("Search Nearby Now") {
                                Task { await viewModel.loadNearbySafePlaces() }
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(SafeHerTheme.darkLavender)
                        }
                        .frame(maxWidth: .infinity)
                    }
                } else {
                    ForEach(viewModel.nearbyPlaces) { place in
                        SafeHerCard {
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(place.name)
                                        .font(.headline)
                                    Spacer()
                                    StatusPill(text: place.formattedDistance, color: SafeHerTheme.darkLavender)
                                }
                                Text(place.address)
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                                HStack(spacing: 12) {
                                    Button("Open in Maps") {
                                        let item = MKMapItem(placemark: MKPlacemark(coordinate: place.coordinate))
                                        item.name = place.name
                                        item.openInMaps(launchOptions: [
                                            MKLaunchOptionsDirectionsModeKey: MKLaunchOptionsDirectionsModeWalking
                                        ])
                                    }
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(SafeHerTheme.darkLavender)

                                    if let phone = place.phoneNumber,
                                       let cleaned = phone.addingPercentEncoding(withAllowedCharacters: .urlHostAllowed),
                                       let url = URL(string: "tel://\(cleaned)") {
                                        Link("Call", destination: url)
                                            .font(.caption.weight(.semibold))
                                            .foregroundStyle(SafeHerTheme.safeGreen)
                                    }
                                }
                                .padding(.top, 4)
                            }
                        }
                    }
                }
            }
            .padding(16)
        }
        .task {
            if viewModel.nearbyPlaces.isEmpty {
                await viewModel.loadNearbySafePlaces()
            }
        }
    }
}
