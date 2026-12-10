import CoreLocation
import MapKit
import SwiftUI

struct SafeRoutesAndPlacesView: View {
    @ObservedObject var viewModel: SafeRoutesViewModel
    @ObservedObject var locationService: LocationService

    @State private var selectedSection: Int = 0
    @State private var cameraPosition: MapCameraPosition = .userLocation(fallback: .automatic)
    @State private var visibleCenter: CLLocationCoordinate2D?
    @State private var showReportSheet: Bool = false
    @State private var reportCategory: CommunityReportCategory = .unsafeLocation
    @State private var reportSeverity: CommunityReportSeverity = .high
    @State private var reportLocationLabel: String = ""
    @State private var reportDescription: String = ""
    @State private var reportAnonymous: Bool = true
    @State private var showTurnSteps: Bool = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if selectedSection == 0 {
                    fullBleedSafetyMapContent
                } else {
                    safePlacesContent
                }
            }
            .background(SafeHerTheme.background)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    Picker("Section", selection: $selectedSection) {
                        Text("Live Map").tag(0)
                        Text("Safe Places").tag(1)
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 220)
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .onAppear {
                if !locationService.isAuthorized {
                    locationService.requestWhenInUseAuthorization()
                }
            }
            .task {
                viewModel.startObservingCommunityReports()
                await viewModel.loadMapSafetyLayers()
            }
            .sheet(isPresented: $showReportSheet) {
                geoIncidentReportSheet
            }
        }
    }

    private var fullBleedSafetyMapContent: some View {
        ZStack {
            // 1. Full-bleed native Apple Map with Police shields, Hospital 'H' markers,
            // Incident warning triangles, Apple MapKit route polyline, and real Firestore Safety Heatmap
            Map(position: $cameraPosition) {
                UserAnnotation()

                // Real Firestore-backed Safety Heatmap overlay distinguishing source types
                if viewModel.showHeatmap {
                    ForEach(viewModel.crimeHeatmapPoints) { point in
                        let pointColor: Color = {
                            switch point.sourceType {
                            case .activeEmergency: return SafeHerTheme.emergencyRed
                            case .communityReviewed: return SafeHerTheme.deepPurple
                            case .communityUnverified: return SafeHerTheme.purpleAccent
                            case .safeHaven: return SafeHerTheme.primaryPurple
                            }
                        }()
                        MapCircle(center: point.coordinate, radius: point.radiusMeters)
                            .foregroundStyle(pointColor.opacity(0.24))
                            .stroke(pointColor.opacity(0.48), lineWidth: 1.5)
                    }
                }

                // Real Apple Maps Hospitals — Blue 'H' circle markers
                ForEach(viewModel.mapHospitalPlaces) { place in
                    Annotation(place.name, coordinate: place.coordinate) {
                        ZStack {
                            Circle()
                                .fill(Color(red: 0.21, green: 0.45, blue: 0.90))
                                .frame(width: 30, height: 30)
                                .overlay(Circle().stroke(Color.white, lineWidth: 2))
                                .shadow(radius: 3)
                            Text("H")
                                .font(.system(size: 14, weight: .heavy))
                                .foregroundStyle(.white)
                        }
                    }
                }

                // Real Apple Maps Police Stations — Purple shield markers
                ForEach(viewModel.mapPolicePlaces) { place in
                    Annotation(place.name, coordinate: place.coordinate) {
                        ZStack {
                            Circle()
                                .fill(Color(red: 0.49, green: 0.23, blue: 0.93))
                                .frame(width: 32, height: 32)
                                .overlay(Circle().stroke(Color.white, lineWidth: 2))
                                .shadow(radius: 3)
                            Image(systemName: "shield.fill")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundStyle(.white)
                        }
                    }
                }

                // Real geo-tagged Firestore Incident Reports — Red warning triangle markers
                ForEach(viewModel.communityReports.filter { $0.hasRealCoordinates && $0.status != .resolved }) { report in
                    Annotation(
                        report.category.displayName,
                        coordinate: CLLocationCoordinate2D(latitude: report.latitude, longitude: report.longitude)
                    ) {
                        ZStack {
                            Circle()
                                .fill(SafeHerTheme.emergencyRed)
                                .frame(width: 32, height: 32)
                                .overlay(Circle().stroke(SafeHerTheme.pureWhite, lineWidth: 2))
                                .shadow(color: SafeHerTheme.cardShadowColor, radius: 3)
                            Image(systemName: "exclamationmark.triangle.fill")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundStyle(SafeHerTheme.pureWhite)
                        }
                    }
                }

                if let destCoord = viewModel.destinationCoordinate {
                    Marker(viewModel.destinationTitle, coordinate: destCoord)
                        .tint(SafeHerTheme.darkLavender)
                }

                if let route = viewModel.selectedRoute {
                    MapPolyline(route.polyline)
                        .stroke(SafeHerTheme.darkLavender, lineWidth: 5)
                }
            }
            .onMapCameraChange(frequency: .onEnd) { context in
                visibleCenter = context.region.center
            }
            .ignoresSafeArea(edges: .bottom)

            // 2. Center crosshair
            Image(systemName: "plus")
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(SafeHerTheme.emergencyRed.opacity(0.85))
                .allowsHitTesting(false)

            // 3. Top floating "Search area..." pill + separate circular search button + Heatmap toggle
            VStack(spacing: 10) {
                HStack(spacing: 10) {
                    TextField("Search area...", text: $viewModel.destinationQuery)
                        .submitLabel(.search)
                        .onSubmit {
                            Task { await viewModel.findRoutes() }
                        }
                        .padding(.horizontal, 18)
                        .frame(height: 50)
                        .background(SafeHerTheme.pureWhite)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                        .shadow(color: SafeHerTheme.purpleShadowColor, radius: 8, y: 3)

                    Button {
                        Task { await viewModel.findRoutes() }
                    } label: {
                        ZStack {
                            Circle()
                                .fill(SafeHerTheme.pureWhite)
                                .frame(width: 50, height: 50)
                                .overlay(Circle().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                                .shadow(color: SafeHerTheme.purpleShadowColor, radius: 8, y: 3)
                            if viewModel.isSearchingRoute {
                                ProgressView()
                                    .tint(SafeHerTheme.primaryPurple)
                            } else {
                                Image(systemName: "magnifyingglass")
                                    .font(.system(size: 18, weight: .semibold))
                                    .foregroundStyle(SafeHerTheme.primaryPurple)
                            }
                        }
                    }
                    .accessibilityLabel("Search area")
                }

                HStack(spacing: 8) {
                    Button {
                        viewModel.showHeatmap.toggle()
                    } label: {
                        Label(
                            viewModel.showHeatmap
                                ? "Heatmap (\(viewModel.crimeHeatmapPoints.count))"
                                : "Heatmap Off",
                            systemImage: "flame.fill"
                        )
                        .font(.caption.weight(.bold))
                        .padding(.horizontal, 12)
                        .padding(.vertical, 7)
                        .background(viewModel.showHeatmap ? SafeHerTheme.emergencyRed : SafeHerTheme.pureWhite.opacity(0.96))
                        .foregroundStyle(viewModel.showHeatmap ? SafeHerTheme.pureWhite : SafeHerTheme.primaryText)
                        .clipShape(Capsule())
                        .shadow(color: SafeHerTheme.purpleShadowColor, radius: 5, y: 2)
                    }

                    Button {
                        Task { await viewModel.loadMapSafetyLayers(around: visibleCenter) }
                    } label: {
                        Label("Scan Area", systemImage: "arrow.clockwise")
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(SafeHerTheme.pureWhite.opacity(0.96))
                            .foregroundStyle(SafeHerTheme.primaryText)
                            .clipShape(Capsule())
                            .shadow(color: SafeHerTheme.purpleShadowColor, radius: 5, y: 2)
                    }

                    Spacer()
                }

                if viewModel.showHeatmap {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 10) {
                            Label("Reviewed", systemImage: "circle.fill")
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.deepPurple)
                            Label("Unverified", systemImage: "circle.fill")
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.purpleAccent)
                            Label("Safe Haven", systemImage: "circle.fill")
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.primaryPurple)
                            Spacer()
                            Text(viewModel.crimeHeatmapPoints.isEmpty ? "0 live records" : "\(viewModel.crimeHeatmapPoints.count) live")
                                .font(.caption2)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach([
                                    ("ALL", "All"),
                                    ("HARASSMENT", "Harassment"),
                                    ("UNSAFE_LOCATION", "Unsafe Area"),
                                    ("POOR_LIGHTING", "Lighting"),
                                    ("SAFE_HAVEN", "Safe Haven")
                                ], id: \.0) { code, title in
                                    Button(title) {
                                        viewModel.heatmapCategoryFilter = code
                                    }
                                    .font(.caption2.weight(.semibold))
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 4)
                                    .background(viewModel.heatmapCategoryFilter == code ? SafeHerTheme.primaryPurple : SafeHerTheme.softLavender)
                                    .foregroundStyle(viewModel.heatmapCategoryFilter == code ? SafeHerTheme.pureWhite : SafeHerTheme.primaryText)
                                    .clipShape(Capsule())
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(SafeHerTheme.pureWhite.opacity(0.96))
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                    .shadow(color: SafeHerTheme.cardShadowColor, radius: 5, y: 2)
                }

                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .danger)
                } else if let status = viewModel.statusMessage {
                    SafeHerStatusBanner(message: status, tone: .success)
                }

                Spacer()

                // Active route panel (when user searched a destination)
                if let route = viewModel.selectedRoute {
                    SafeHerCard {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(viewModel.destinationTitle)
                                        .font(.headline)
                                    Text("\(route.etaMinutes) min • \(route.formattedDistance) • \(route.travelModeLabel)")
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(SafeHerTheme.darkLavender)
                                    Text(route.providerLabel)
                                        .font(.caption2)
                                        .foregroundStyle(SafeHerTheme.secondaryText)
                                }
                                Spacer()
                                if viewModel.activeJourney == nil {
                                    Button("Start") {
                                        Task { await viewModel.startJourneyLog() }
                                    }
                                    .buttonStyle(.borderedProminent)
                                    .tint(SafeHerTheme.darkLavender)
                                } else {
                                    Button("Arrived") {
                                        Task { await viewModel.markJourneyArrived() }
                                    }
                                    .buttonStyle(.borderedProminent)
                                    .tint(SafeHerTheme.safeGreen)
                                }
                            }
                            if !route.steps.isEmpty {
                                Button(showTurnSteps ? "Hide Turn-by-Turn (\(route.steps.count))" : "Turn-by-Turn Directions (\(route.steps.count))") {
                                    showTurnSteps.toggle()
                                }
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.darkLavender)

                                if showTurnSteps {
                                    ScrollView {
                                        VStack(alignment: .leading, spacing: 4) {
                                            ForEach(Array(route.steps.prefix(15).enumerated()), id: \.offset) { _, step in
                                                Text("• \(step)")
                                                    .font(.caption2)
                                                    .foregroundStyle(SafeHerTheme.secondaryText)
                                            }
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)
                                    }
                                    .frame(maxHeight: 110)
                                }
                            }
                        }
                    }
                    .padding(.trailing, 72)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 20)

            // 4. Bottom-right stacked FABs: white red-pin recenter + purple '+' incident report
            VStack {
                Spacer()
                HStack {
                    Spacer()
                    VStack(spacing: 14) {
                        Button {
                            cameraPosition = .userLocation(fallback: .automatic)
                            Task { await viewModel.loadMapSafetyLayers() }
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(SafeHerTheme.pureWhite)
                                    .frame(width: 54, height: 54)
                                    .overlay(Circle().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                                    .shadow(color: SafeHerTheme.purpleShadowColor, radius: 8, y: 4)
                                Image(systemName: "mappin.and.ellipse")
                                    .font(.system(size: 20, weight: .bold))
                                    .foregroundStyle(SafeHerTheme.emergencyRed)
                            }
                        }
                        .accessibilityLabel("Recenter on live GPS")

                        Button {
                            reportLocationLabel = ""
                            reportDescription = ""
                            showReportSheet = true
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(SafeHerTheme.primaryGradient)
                                    .frame(width: 60, height: 60)
                                    .shadow(color: SafeHerTheme.primaryPurple.opacity(0.35), radius: 10, y: 5)
                                Image(systemName: "plus")
                                    .font(.system(size: 26, weight: .bold))
                                    .foregroundStyle(SafeHerTheme.pureWhite)
                            }
                        }
                        .accessibilityLabel("Report safety incident at pin")
                    }
                    .padding(.trailing, 16)
                    .padding(.bottom, 24)
                }
            }
        }
    }

    private var geoIncidentReportSheet: some View {
        NavigationStack {
            Form {
                Section("Pin Coordinates") {
                    if let coord = visibleCenter ?? locationService.latestLocation?.coordinate {
                        Text(String(format: "%.5f, %.5f", coord.latitude, coord.longitude))
                            .font(.caption.monospaced())
                    } else {
                        Text("Waiting for GPS or map center coordinates")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                Section("Incident Details") {
                    Picker("Category", selection: $reportCategory) {
                        ForEach(CommunityReportCategory.allCases) { cat in
                            Text(cat.displayName).tag(cat)
                        }
                    }
                    Picker("Severity", selection: $reportSeverity) {
                        ForEach(CommunityReportSeverity.allCases) { sev in
                            Text(sev.displayName).tag(sev)
                        }
                    }
                    TextField("Landmark or street name", text: $reportLocationLabel)
                    TextField("What happened?", text: $reportDescription, axis: .vertical)
                        .lineLimit(3...6)
                    Toggle("Post anonymously", isOn: $reportAnonymous)
                }
            }
            .navigationTitle("Report Safety Incident")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { showReportSheet = false }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Publish") {
                        let targetCoord = visibleCenter ?? locationService.latestLocation?.coordinate
                        guard let coord = targetCoord else { return }
                        Task {
                            await viewModel.submitGeoIncidentReport(
                                category: reportCategory,
                                severity: reportSeverity,
                                locationLabel: reportLocationLabel.isEmpty ? "Pinned Map Location" : reportLocationLabel,
                                description: reportDescription,
                                anonymous: reportAnonymous,
                                coordinate: coord
                            )
                            showReportSheet = false
                        }
                    }
                    .disabled(reportDescription.trimmingCharacters(in: .whitespacesAndNewlines).count < 3)
                }
            }
        }
    }

    private var safePlacesContent: some View {
        ScrollView {
            VStack(spacing: 14) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(["Police Station", "Hospital", "Fire Station", "Pharmacy", "Urgent Care"], id: \.self) { category in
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
