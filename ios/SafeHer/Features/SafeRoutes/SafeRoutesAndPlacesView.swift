import CoreLocation
import MapKit
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

private enum MapMarkerSelection {
    case place(NearbySafePlace, isHospital: Bool)
    case incident(CommunityReportRecord)
    case cluster(MapClusterNode)
}

struct SafeRoutesAndPlacesView: View {
    @Environment(\.openURL) private var openURL
    @ObservedObject var viewModel: SafeRoutesViewModel
    @ObservedObject var locationService: LocationService

    @State private var selectedSection: Int = 0
    @State private var cameraPosition: MapCameraPosition = .userLocation(fallback: .automatic)
    @State private var visibleRegion: MKCoordinateRegion?
    @State private var visibleCenter: CLLocationCoordinate2D?
    @State private var showFilterPanel: Bool = false
    @State private var selectedMarker: MapMarkerSelection?
    @State private var showReportSheet: Bool = false
    @State private var reportCategory: CommunityReportCategory = .unsafeLocation
    @State private var reportSeverity: CommunityReportSeverity = .high
    @State private var reportLocationLabel: String = ""
    @State private var reportDescription: String = ""
    @State private var reportAnonymous: Bool = true
    @State private var showTurnSteps: Bool = false

    private let hospitalBlue = Color(red: 0.18, green: 0.44, blue: 0.93)
    private let policePurple = SafeHerTheme.vividPurple
    private let safeHavenEmerald = Color(red: 0.06, green: 0.73, blue: 0.51)
    private let unverifiedOrange = Color(red: 0.92, green: 0.35, blue: 0.05)
    private let reviewedPurple = SafeHerTheme.deepPurple

    private var currentSpan: MKCoordinateSpan {
        visibleRegion?.span ?? MKCoordinateSpan(latitudeDelta: 0.04, longitudeDelta: 0.04)
    }

    private var visibleHeatCount: Int {
        viewModel.visibleHeatmapCount(in: visibleRegion)
    }

    private var clusteredMarkers: [MapClusterNode] {
        viewModel.clusteredAnnotations(for: currentSpan)
    }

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
            // 1. Full-bleed native Apple Map with clustered category markers, heatmap, and walking route polyline
            Map(position: $cameraPosition) {
                UserAnnotation()

                // Real Firestore-backed Safety Heatmap overlay distinguishing source types
                if viewModel.showHeatmap {
                    ForEach(viewModel.crimeHeatmapPoints) { point in
                        let pointColor: Color = {
                            switch point.sourceType {
                            case .activeEmergency: return SafeHerTheme.emergencyRed
                            case .communityReviewed: return reviewedPurple
                            case .communityUnverified: return unverifiedOrange
                            case .safeHaven: return safeHavenEmerald
                            }
                        }()
                        MapCircle(center: point.coordinate, radius: point.radiusMeters)
                            .foregroundStyle(pointColor.opacity(0.24))
                            .stroke(pointColor.opacity(0.48), lineWidth: 1.5)
                    }
                }

                // Clustered & Individual Category Markers
                ForEach(clusteredMarkers) { node in
                    Annotation("", coordinate: node.coordinate) {
                        Button {
                            handleClusterTap(node)
                        } label: {
                            markerBadgeView(for: node)
                        }
                        .buttonStyle(.plain)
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
            .mapControls {
                MapCompass()
            }
            .onMapCameraChange(frequency: .onEnd) { context in
                visibleRegion = context.region
                visibleCenter = context.region.center
            }
            .ignoresSafeArea(edges: .bottom)

            // 2. Center crosshair for geo-tagged reporting
            Image(systemName: "plus")
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(SafeHerTheme.emergencyRed.opacity(0.85))
                .allowsHitTesting(false)

            // 3. Top floating Search bar + Horizontal Filters + Collapsible Legend + Empty State
            VStack(spacing: 8) {
                HStack(spacing: 8) {
                    HStack(spacing: 6) {
                        TextField("Search area...", text: $viewModel.destinationQuery)
                            .submitLabel(.search)
                            .onSubmit {
                                if viewModel.destinationQuery.trimmingCharacters(in: .whitespacesAndNewlines).count >= 2 {
                                    Task { await viewModel.findRoutes() }
                                }
                            }
                        if !viewModel.destinationQuery.isEmpty {
                            Button {
                                viewModel.destinationQuery = ""
                                viewModel.errorMessage = nil
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .font(.system(size: 16))
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                            }
                            .accessibilityLabel("Clear search")
                        }
                    }
                    .padding(.horizontal, 16)
                    .frame(height: 46)
                    .background(SafeHerTheme.pureWhite)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                    .shadow(color: SafeHerTheme.purpleShadowColor, radius: 8, y: 3)

                    Button {
                        if viewModel.destinationQuery.trimmingCharacters(in: .whitespacesAndNewlines).count >= 2 {
                            Task { await viewModel.findRoutes() }
                        } else {
                            Task { await viewModel.loadMapSafetyLayers(around: visibleCenter) }
                        }
                    } label: {
                        ZStack {
                            Circle()
                                .fill(SafeHerTheme.pureWhite)
                                .frame(width: 46, height: 46)
                                .overlay(Circle().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                                .shadow(color: SafeHerTheme.purpleShadowColor, radius: 6, y: 2)
                            if viewModel.isSearchingRoute || viewModel.isRefreshingMapPlaces {
                                ProgressView()
                                    .tint(SafeHerTheme.primaryPurple)
                            } else {
                                Image(systemName: "magnifyingglass")
                                    .font(.system(size: 17, weight: .semibold))
                                    .foregroundStyle(SafeHerTheme.primaryPurple)
                            }
                        }
                    }
                    .accessibilityLabel("Search area")

                    let filterActive = showFilterPanel || !viewModel.showHeatmap || viewModel.heatmapCategoryFilter != "ALL"
                    Button {
                        withAnimation(.easeInOut(duration: 0.2)) {
                            showFilterPanel.toggle()
                        }
                    } label: {
                        ZStack {
                            Circle()
                                .fill(showFilterPanel ? SafeHerTheme.primaryPurple : SafeHerTheme.pureWhite)
                                .frame(width: 46, height: 46)
                                .overlay(Circle().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                                .shadow(color: SafeHerTheme.purpleShadowColor, radius: 6, y: 2)
                            Image(systemName: "slider.horizontal.3")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundStyle(
                                    showFilterPanel
                                        ? SafeHerTheme.pureWhite
                                        : (filterActive ? SafeHerTheme.emergencyRed : SafeHerTheme.primaryText)
                                )
                        }
                    }
                    .accessibilityLabel("Toggle safety legend")
                }

                // Horizontally scrollable category filter chips + Heatmap toggle
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(MapPrimaryFilter.allCases) { filter in
                            let selected = viewModel.activeMapFilter == filter
                            Button {
                                viewModel.activeMapFilter = filter
                                if filter != .all && filter != .incidents {
                                    viewModel.heatmapCategoryFilter = "ALL"
                                }
                            } label: {
                                Text(filter.label)
                                    .font(.caption.weight(.semibold))
                                    .lineLimit(1)
                                    .fixedSize(horizontal: true, vertical: false)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(selected ? SafeHerTheme.primaryPurple : SafeHerTheme.pureWhite.opacity(0.96))
                                    .foregroundStyle(selected ? SafeHerTheme.pureWhite : SafeHerTheme.primaryText)
                                    .clipShape(Capsule())
                                    .shadow(color: SafeHerTheme.purpleShadowColor, radius: 4, y: 2)
                            }
                        }

                        Button {
                            viewModel.showHeatmap.toggle()
                        } label: {
                            Label(
                                viewModel.showHeatmap
                                    ? "Heatmap (\(visibleHeatCount))"
                                    : "Heatmap Off",
                                systemImage: "flame.fill"
                            )
                            .font(.caption.weight(.bold))
                            .lineLimit(1)
                            .fixedSize(horizontal: true, vertical: false)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(viewModel.showHeatmap ? SafeHerTheme.emergencyRed : SafeHerTheme.pureWhite.opacity(0.96))
                            .foregroundStyle(viewModel.showHeatmap ? SafeHerTheme.pureWhite : SafeHerTheme.primaryText)
                            .clipShape(Capsule())
                            .shadow(color: SafeHerTheme.purpleShadowColor, radius: 4, y: 2)
                        }
                    }
                }

                // Separate compact Incident-Type Filter Strip
                if viewModel.activeMapFilter == .all || viewModel.activeMapFilter == .incidents {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach([
                                ("ALL", "All Types"),
                                ("HARASSMENT", "Harassment"),
                                ("UNSAFE_LOCATION", "Unsafe Area"),
                                ("POOR_LIGHTING", "Lighting"),
                                ("SAFE_HAVEN", "Safe Haven")
                            ], id: \.0) { code, title in
                                let selected = viewModel.heatmapCategoryFilter == code
                                Button {
                                    viewModel.heatmapCategoryFilter = code
                                } label: {
                                    Text(title)
                                        .font(.caption2.weight(.semibold))
                                        .lineLimit(1)
                                        .fixedSize(horizontal: true, vertical: false)
                                        .padding(.horizontal, 11)
                                        .padding(.vertical, 6)
                                        .background(selected ? SafeHerTheme.primaryPurple : SafeHerTheme.pureWhite.opacity(0.94))
                                        .foregroundStyle(selected ? SafeHerTheme.pureWhite : SafeHerTheme.primaryText)
                                        .clipShape(Capsule())
                                        .overlay(
                                            Capsule().stroke(
                                                selected ? SafeHerTheme.primaryPurple : SafeHerTheme.lightLavenderBorder,
                                                lineWidth: 1
                                            )
                                        )
                                }
                            }
                        }
                    }
                }

                if showFilterPanel {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text("Safety Markers & Heatmap Legend")
                                .font(.caption.weight(.bold))
                                .foregroundStyle(SafeHerTheme.primaryText)
                            Spacer()
                            Text(viewModel.showHeatmap ? "\(visibleHeatCount) visible in area" : "Heatmap hidden")
                                .font(.caption2)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }

                        HStack(spacing: 10) {
                            legendItem(color: SafeHerTheme.emergencyRed, label: "Active SOS")
                            legendItem(color: reviewedPurple, label: "Reviewed")
                            legendItem(color: unverifiedOrange, label: "Unverified")
                            legendItem(color: safeHavenEmerald, label: "Safe Haven")
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(SafeHerTheme.pureWhite.opacity(0.96))
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                    .shadow(color: SafeHerTheme.cardShadowColor, radius: 5, y: 2)
                }

                if viewModel.showHeatmap && (viewModel.crimeHeatmapPoints.isEmpty || visibleHeatCount == 0) {
                    HStack {
                        Text("No incident data available in this area.")
                            .font(.caption.weight(.medium))
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(SafeHerTheme.pureWhite.opacity(0.94))
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                            .shadow(color: SafeHerTheme.cardShadowColor, radius: 3, y: 1)
                        Spacer()
                    }
                }

                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .danger)
                } else if let status = viewModel.statusMessage {
                    SafeHerStatusBanner(message: status, tone: .success)
                }

                Spacer()

                if let placesErr = viewModel.placesErrorMessage, selectedMarker == nil, viewModel.selectedRoute == nil {
                    SafeHerCard {
                        HStack(spacing: 8) {
                            Text(placesErr)
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.emergencyRed)
                            Spacer()
                            Button("Retry") {
                                Task { await viewModel.loadMapSafetyLayers(around: visibleCenter) }
                            }
                            .font(.caption.weight(.bold))
                            .foregroundStyle(SafeHerTheme.primaryPurple)
                            Button {
                                viewModel.placesErrorMessage = nil
                            } label: {
                                Image(systemName: "xmark")
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                            }
                        }
                    }
                    .padding(.trailing, 66)
                }

                if (!locationService.isAuthorized || locationService.fixState == .gpsDisabled),
                   selectedMarker == nil,
                   viewModel.selectedRoute == nil {
                    SafeHerCard {
                        HStack(spacing: 10) {
                            Image(systemName: "location.slash.fill")
                                .font(.title3)
                                .foregroundStyle(SafeHerTheme.emergencyRed)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(locationService.fixState == .gpsDisabled ? "Device GPS Is Turned Off" : "Location Permission Required")
                                    .font(.subheadline.weight(.bold))
                                    .foregroundStyle(SafeHerTheme.primaryText)
                                Text("Enable location access to center on your live GPS and find nearby hospitals & police stations.")
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                            }
                            Spacer()
                            Button(locationService.authorizationStatus == .notDetermined ? "Allow" : "Settings") {
                                handleLocationRecoveryAction()
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(SafeHerTheme.primaryPurple)
                        }
                    }
                    .padding(.trailing, 66)
                }

                // Selected Marker or Cluster Bottom Info Card
                if let selection = selectedMarker {
                    selectedMarkerCard(selection)
                }

                // Active route panel (when user searched or tapped Safe Route)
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
                    .padding(.trailing, 66)
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 10)
            .padding(.bottom, 18)

            // 4. Bottom-right controls: Zoom +/-, Refresh, Recenter GPS, '+' Report FAB
            VStack {
                Spacer()
                HStack(alignment: .bottom) {
                    Spacer()
                    VStack(spacing: 10) {
                        // Zoom +/- Pill
                        VStack(spacing: 0) {
                            Button {
                                adjustZoom(factor: 0.55)
                            } label: {
                                Image(systemName: "plus")
                                    .font(.system(size: 16, weight: .bold))
                                    .foregroundStyle(SafeHerTheme.primaryText)
                                    .frame(width: 44, height: 42)
                            }
                            Divider().frame(width: 24)
                            Button {
                                adjustZoom(factor: 1.8)
                            } label: {
                                Image(systemName: "minus")
                                    .font(.system(size: 16, weight: .bold))
                                    .foregroundStyle(SafeHerTheme.primaryText)
                                    .frame(width: 44, height: 42)
                            }
                        }
                        .background(SafeHerTheme.pureWhite)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                        .shadow(color: SafeHerTheme.purpleShadowColor, radius: 6, y: 3)

                        // Refresh nearby places
                        Button {
                            Task { await viewModel.loadMapSafetyLayers(around: visibleCenter) }
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(SafeHerTheme.pureWhite)
                                    .frame(width: 48, height: 48)
                                    .overlay(Circle().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                                    .shadow(color: SafeHerTheme.purpleShadowColor, radius: 6, y: 3)
                                if viewModel.isRefreshingMapPlaces {
                                    ProgressView()
                                        .tint(SafeHerTheme.primaryPurple)
                                } else {
                                    Image(systemName: "arrow.clockwise")
                                        .font(.system(size: 17, weight: .semibold))
                                        .foregroundStyle(SafeHerTheme.primaryPurple)
                                }
                            }
                        }
                        .accessibilityLabel("Refresh nearby places")

                        // Recenter on live GPS
                        Button {
                            if !locationService.isAuthorized || locationService.fixState == .gpsDisabled {
                                handleLocationRecoveryAction()
                            } else {
                                cameraPosition = .userLocation(fallback: .automatic)
                                Task { await viewModel.loadMapSafetyLayers() }
                            }
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(SafeHerTheme.pureWhite)
                                    .frame(width: 48, height: 48)
                                    .overlay(Circle().stroke(SafeHerTheme.lightLavenderBorder, lineWidth: 1))
                                    .shadow(color: SafeHerTheme.purpleShadowColor, radius: 7, y: 3)
                                Image(systemName: locationService.isAuthorized ? "location.fill" : "location.slash")
                                    .font(.system(size: 18, weight: .bold))
                                    .foregroundStyle(SafeHerTheme.emergencyRed)
                            }
                        }
                        .accessibilityLabel("Recenter on live GPS")

                        // Add Incident Report FAB
                        Button {
                            reportLocationLabel = ""
                            reportDescription = ""
                            showReportSheet = true
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(SafeHerTheme.primaryGradient)
                                    .frame(width: 56, height: 56)
                                    .shadow(color: SafeHerTheme.primaryPurple.opacity(0.35), radius: 10, y: 5)
                                Image(systemName: "mappin.and.ellipse")
                                    .font(.system(size: 23, weight: .bold))
                                    .foregroundStyle(SafeHerTheme.pureWhite)
                            }
                        }
                        .accessibilityLabel("Report safety incident at pin")
                    }
                    .padding(.trailing, 14)
                    .padding(.bottom, (selectedMarker != nil || viewModel.selectedRoute != nil) ? 186 : 20)
                }
            }
        }
    }

    @ViewBuilder
    private func markerBadgeView(for node: MapClusterNode) -> some View {
        if node.isCluster {
            ZStack {
                Circle()
                    .fill(SafeHerTheme.primaryPurple)
                    .frame(width: 36, height: 36)
                    .overlay(Circle().stroke(SafeHerTheme.pureWhite, lineWidth: 2.5))
                    .shadow(radius: 3)
                Text(node.count > 99 ? "99+" : "\(node.count)")
                    .font(.system(size: 13, weight: .heavy))
                    .foregroundStyle(SafeHerTheme.pureWhite)
            }
        } else if let single = node.items.first {
            switch single {
            case .hospital:
                ZStack {
                    Circle()
                        .fill(hospitalBlue)
                        .frame(width: 30, height: 30)
                        .overlay(Circle().stroke(Color.white, lineWidth: 2))
                        .shadow(radius: 3)
                    Image(systemName: "cross.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(.white)
                }
            case .police:
                ZStack {
                    Circle()
                        .fill(policePurple)
                        .frame(width: 30, height: 30)
                        .overlay(Circle().stroke(Color.white, lineWidth: 2))
                        .shadow(radius: 3)
                    Image(systemName: "shield.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(.white)
                }
            case .report(let rep):
                let fill: Color = {
                    if rep.category == .safeHaven { return safeHavenEmerald }
                    if rep.status == .reviewed { return reviewedPurple }
                    return unverifiedOrange
                }()
                let iconName: String = {
                    if rep.category == .safeHaven { return "checkmark.shield.fill" }
                    if rep.category == .poorLighting { return "lightbulb.fill" }
                    return "exclamationmark.triangle.fill"
                }()
                ZStack {
                    Circle()
                        .fill(fill)
                        .frame(width: 32, height: 32)
                        .overlay(Circle().stroke(SafeHerTheme.pureWhite, lineWidth: 2))
                        .shadow(color: SafeHerTheme.cardShadowColor, radius: 3)
                    Image(systemName: iconName)
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(SafeHerTheme.pureWhite)
                }
            }
        }
    }

    @ViewBuilder
    private func selectedMarkerCard(_ selection: MapMarkerSelection) -> some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 8) {
                switch selection {
                case .place(let place, let isHospital):
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(place.name)
                                .font(.headline)
                            Text("\(isHospital ? "Hospital" : "Police Station") • \(place.formattedDistance)")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.primaryPurple)
                            Text(place.address)
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                        Spacer()
                        Button { selectedMarker = nil } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }
                    HStack(spacing: 8) {
                        Button("Safe Route") {
                            Task {
                                await viewModel.findRoute(to: place.coordinate, title: place.name)
                                selectedMarker = nil
                            }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(SafeHerTheme.primaryPurple)

                        if let phone = place.phoneNumber,
                           let cleaned = phone.addingPercentEncoding(withAllowedCharacters: .urlHostAllowed),
                           let url = URL(string: "tel://\(cleaned)") {
                            Link("Call", destination: url)
                                .buttonStyle(.bordered)
                        }
                    }

                case .incident(let rep):
                    let isSafeHaven = rep.category == .safeHaven
                    let statusLabel = isSafeHaven ? "Safe Haven" : (rep.status == .reviewed ? "Reviewed" : "Unverified")
                    let accent = isSafeHaven ? safeHavenEmerald : (rep.status == .reviewed ? reviewedPurple : unverifiedOrange)

                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(rep.locationLabel.isEmpty ? rep.category.displayName : rep.locationLabel)
                                .font(.headline)
                            Text("\(rep.category.displayName) • \(rep.severity.displayName) • \(SafeRoutesViewModel.formatReportDate(rep.createdAt))")
                                .font(.caption)
                                .foregroundStyle(accent)
                        }
                        Spacer()
                        StatusPill(text: statusLabel, color: accent)
                        Button { selectedMarker = nil } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }
                    Text(rep.description.isEmpty ? "Community safety update logged in this area." : rep.description)
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.primaryText)
                    Text(String(format: "Approx. %.4f, %.4f • Submitted anonymously", rep.latitude, rep.longitude))
                        .font(.caption2)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                    Button("Safe Route") {
                        Task {
                            await viewModel.findRoute(
                                to: CLLocationCoordinate2D(latitude: rep.latitude, longitude: rep.longitude),
                                title: rep.locationLabel.isEmpty ? rep.category.displayName : rep.locationLabel
                            )
                            selectedMarker = nil
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(SafeHerTheme.primaryPurple)

                case .cluster(let node):
                    HStack {
                        Text("\(node.count) Nearby Markers")
                            .font(.headline)
                        Spacer()
                        Button { selectedMarker = nil } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }
                    ScrollView {
                        VStack(spacing: 6) {
                            ForEach(node.items) { item in
                                Button {
                                    switch item {
                                    case .hospital(let p): selectedMarker = .place(p, isHospital: true)
                                    case .police(let p): selectedMarker = .place(p, isHospital: false)
                                    case .report(let r): selectedMarker = .incident(r)
                                    }
                                } label: {
                                    HStack {
                                        Text(clusterItemLabel(item))
                                            .font(.caption.weight(.medium))
                                            .foregroundStyle(SafeHerTheme.primaryText)
                                            .lineLimit(1)
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .font(.caption2)
                                            .foregroundStyle(SafeHerTheme.secondaryText)
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 8)
                                    .background(SafeHerTheme.softLavender)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                                }
                            }
                        }
                    }
                    .frame(maxHeight: 160)
                }
            }
        }
        .padding(.trailing, 66)
    }

    private func handleClusterTap(_ node: MapClusterNode) {
        if node.isCluster {
            let distinct = node.items.contains {
                let dLat = abs($0.coordinate.latitude - node.coordinate.latitude)
                let dLng = abs($0.coordinate.longitude - node.coordinate.longitude)
                return dLat > 0.0002 || dLng > 0.0002
            }
            if distinct && currentSpan.latitudeDelta > 0.006 {
                let zoomed = MKCoordinateRegion(
                    center: node.coordinate,
                    span: MKCoordinateSpan(
                        latitudeDelta: max(0.003, currentSpan.latitudeDelta * 0.4),
                        longitudeDelta: max(0.003, currentSpan.longitudeDelta * 0.4)
                    )
                )
                cameraPosition = .region(zoomed)
            } else {
                selectedMarker = .cluster(node)
            }
        } else if let single = node.items.first {
            switch single {
            case .hospital(let p): selectedMarker = .place(p, isHospital: true)
            case .police(let p): selectedMarker = .place(p, isHospital: false)
            case .report(let r): selectedMarker = .incident(r)
            }
        }
    }

    private func adjustZoom(factor: Double) {
        let center = visibleCenter ?? locationService.latestLocation?.coordinate ?? CLLocationCoordinate2D(latitude: 20.5937, longitude: 78.9629)
        let nextLatDelta = min(60.0, max(0.002, currentSpan.latitudeDelta * factor))
        let nextLngDelta = min(60.0, max(0.002, currentSpan.longitudeDelta * factor))
        cameraPosition = .region(
            MKCoordinateRegion(
                center: center,
                span: MKCoordinateSpan(latitudeDelta: nextLatDelta, longitudeDelta: nextLngDelta)
            )
        )
    }

    private func handleLocationRecoveryAction() {
        if locationService.authorizationStatus == .notDetermined {
            locationService.requestWhenInUseAuthorization()
            return
        }
        #if canImport(UIKit)
        if let settingsUrl = URL(string: UIApplication.openSettingsURLString) {
            openURL(settingsUrl)
        }
        #endif
    }

    private func clusterItemLabel(_ item: MapMarkerPayload) -> String {
        switch item {
        case .hospital(let p): return "\(p.name) (Hospital)"
        case .police(let p): return "\(p.name) (Police)"
        case .report(let r): return "\(r.category.displayName) • \(r.locationLabel)"
        }
    }

    private func legendItem(color: Color, label: String) -> some View {
        HStack(spacing: 4) {
            Circle()
                .fill(color)
                .frame(width: 8, height: 8)
            Text(label)
                .font(.caption2.weight(.semibold))
                .foregroundStyle(SafeHerTheme.primaryText)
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
