import SwiftUI

struct CommunityReportsView: View {
    @ObservedObject var viewModel: CommunityReportsViewModel
    @State private var isShowingSubmitSheet: Bool = false
    @State private var selectedTab: Int = 0
    @State private var selectedCategoryFilter: CommunityReportCategory? = nil
    @State private var showMyReportsOnly: Bool = false
    @State private var flaggingReport: CommunityReportRecord?

    private var filteredReports: [CommunityReportRecord] {
        viewModel.reports.filter { report in
            let matchesCat = selectedCategoryFilter == nil || report.category == selectedCategoryFilter
            let matchesOwner = !showMyReportsOnly || report.authorUid == viewModel.currentUserUid
            return matchesCat && matchesOwner
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("View", selection: $selectedTab) {
                    Text("Reports").tag(0)
                    Text("Volunteers").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)

                ScrollView {
                    VStack(spacing: 14) {
                        if let error = viewModel.errorMessage {
                            SafeHerStatusBanner(message: error, tone: .danger)
                        }
                        if let status = viewModel.statusMessage {
                            SafeHerStatusBanner(message: status, tone: .success)
                        }

                        if selectedTab == 0 {
                            reportsList
                        } else {
                            volunteersList
                        }
                    }
                    .padding(16)
                }
            }
            .background(SafeHerTheme.background)
            .navigationTitle("Community")
            .toolbar {
                if selectedTab == 0 {
                    ToolbarItem(placement: .primaryAction) {
                        Button {
                            isShowingSubmitSheet = true
                        } label: {
                            Label("Report", systemImage: "plus.circle.fill")
                        }
                    }
                }
            }
            .sheet(isPresented: $isShowingSubmitSheet) {
                SubmitCommunityReportSheet(viewModel: viewModel) {
                    isShowingSubmitSheet = false
                }
            }
            .sheet(item: $flaggingReport) { report in
                FlagReportSheet(report: report, viewModel: viewModel) {
                    flaggingReport = nil
                }
            }
            .task {
                await viewModel.loadCommunityData()
            }
            .refreshable {
                await viewModel.loadCommunityData()
            }
        }
    }

    private var reportsList: some View {
        VStack(spacing: 12) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    filterChip(title: "All", isSelected: selectedCategoryFilter == nil && !showMyReportsOnly) {
                        selectedCategoryFilter = nil
                        showMyReportsOnly = false
                    }
                    filterChip(title: "My Reports", isSelected: showMyReportsOnly) {
                        showMyReportsOnly.toggle()
                    }
                    ForEach(CommunityReportCategory.allCases) { category in
                        filterChip(title: category.displayName, isSelected: selectedCategoryFilter == category) {
                            selectedCategoryFilter = (selectedCategoryFilter == category) ? nil : category
                        }
                    }
                }
            }

            if viewModel.isLoading && viewModel.reports.isEmpty {
                ProgressView("Loading community reports...")
                    .padding(.top, 24)
            } else if filteredReports.isEmpty {
                SafeHerCard {
                    VStack(spacing: 8) {
                        Text(viewModel.reports.isEmpty ? "No community reports yet" : "No matching reports")
                            .font(.headline)
                        Text("Tap + to share a safety observation or safe haven with nearby SafeHer members.")
                            .font(.footnote)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                }
            } else {
                ForEach(filteredReports) { report in
                    let isOwner = !viewModel.currentUserUid.isEmpty && report.authorUid == viewModel.currentUserUid
                    SafeHerCard {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                StatusPill(text: report.category.displayName, color: SafeHerTheme.darkLavender)
                                StatusPill(
                                    text: report.severity.displayName,
                                    color: severityColor(report.severity)
                                )
                                Spacer()
                                Text(report.status.rawValue)
                                    .font(.caption2.weight(.semibold))
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                            }
                            Text(report.locationLabel)
                                .font(.headline)
                                .foregroundStyle(SafeHerTheme.primaryText)
                            Text(report.description)
                                .font(.subheadline)
                                .foregroundStyle(SafeHerTheme.primaryText)
                            Text("Reported by \(report.anonymous ? "Anonymous" : report.reporterLabel)")
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.secondaryText)

                            Divider()

                            HStack(spacing: 10) {
                                Button {
                                    Task { await viewModel.confirmReport(reportId: report.id) }
                                } label: {
                                    Label("Confirm", systemImage: "hand.thumbsup")
                                        .font(.caption.weight(.semibold))
                                }
                                .buttonStyle(.bordered)
                                .tint(SafeHerTheme.darkLavender)

                                if !isOwner {
                                    Button {
                                        flaggingReport = report
                                    } label: {
                                        Label("Flag", systemImage: "flag")
                                            .font(.caption.weight(.semibold))
                                    }
                                    .buttonStyle(.bordered)
                                    .tint(SafeHerTheme.warningAmber)
                                } else {
                                    if report.status != .resolved {
                                        Button("Resolve") {
                                            Task { await viewModel.resolveOwnReport(reportId: report.id) }
                                        }
                                        .font(.caption.weight(.semibold))
                                        .buttonStyle(.bordered)
                                        .tint(SafeHerTheme.safeGreen)
                                    }
                                    Button(role: .destructive) {
                                        Task { await viewModel.deleteOwnReport(reportId: report.id) }
                                    } label: {
                                        Image(systemName: "trash")
                                            .font(.caption)
                                    }
                                    .buttonStyle(.bordered)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private func filterChip(title: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.caption.weight(.semibold))
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(isSelected ? SafeHerTheme.darkLavender : SafeHerTheme.surface)
                .foregroundStyle(isSelected ? Color.white : SafeHerTheme.primaryText)
                .clipShape(Capsule())
                .overlay(
                    Capsule().stroke(isSelected ? SafeHerTheme.darkLavender : SafeHerTheme.outline, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
    }

    private var volunteersList: some View {
        Group {
            if viewModel.volunteers.isEmpty {
                SafeHerCard {
                    Text("No public volunteers listed yet.")
                        .font(.footnote)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }
            } else {
                ForEach(viewModel.volunteers) { volunteer in
                    SafeHerCard {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(volunteer.displayName)
                                    .font(.headline)
                                Spacer()
                                StatusPill(
                                    text: volunteer.available ? "Available" : "Offline",
                                    color: volunteer.available ? SafeHerTheme.safeGreen : SafeHerTheme.secondaryText
                                )
                            }
                            Text("\(volunteer.areaLabel) • Radius \(volunteer.radiusKm) km")
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                            Text("Skills: \(volunteer.skills) (\(volunteer.verificationStatus))")
                                .font(.caption2)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }
                }
            }
        }
    }

    private func severityColor(_ severity: CommunityReportSeverity) -> Color {
        switch severity {
        case .high: return SafeHerTheme.emergencyRed
        case .medium: return SafeHerTheme.warningAmber
        case .low: return SafeHerTheme.safeGreen
        }
    }
}

private struct SubmitCommunityReportSheet: View {
    @ObservedObject var viewModel: CommunityReportsViewModel
    let onDismiss: () -> Void

    @State private var category: CommunityReportCategory = .poorLighting
    @State private var severity: CommunityReportSeverity = .medium
    @State private var locationLabel: String = ""
    @State private var descriptionText: String = ""
    @State private var anonymous: Bool = true

    var body: some View {
        NavigationStack {
            Form {
                Section("Classification") {
                    Picker("Category", selection: $category) {
                        ForEach(CommunityReportCategory.allCases) { item in
                            Text(item.displayName).tag(item)
                        }
                    }
                    Picker("Severity", selection: $severity) {
                        ForEach(CommunityReportSeverity.allCases) { item in
                            Text(item.displayName).tag(item)
                        }
                    }
                }

                Section("Details") {
                    TextField("Location or landmark", text: $locationLabel)
                    TextField("Describe what happened or what to watch for", text: $descriptionText, axis: .vertical)
                        .lineLimit(3...6)
                    Toggle("Submit anonymously", isOn: $anonymous)
                        .tint(SafeHerTheme.darkLavender)
                }

                Section {
                    SafeHerPrimaryButton(
                        title: "Submit Safety Report",
                        isLoading: viewModel.isLoading
                    ) {
                        Task {
                            let ok = await viewModel.submitReport(
                                category: category,
                                severity: severity,
                                locationLabel: locationLabel,
                                description: descriptionText,
                                anonymous: anonymous
                            )
                            if ok { onDismiss() }
                        }
                    }
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle("New Community Report")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onDismiss)
                }
            }
        }
    }
}

private struct FlagReportSheet: View {
    let report: CommunityReportRecord
    @ObservedObject var viewModel: CommunityReportsViewModel
    let onDismiss: () -> Void

    @State private var selectedReason: String = "INACCURATE"
    @State private var details: String = ""

    private let reasons = ["INACCURATE", "SPAM", "ABUSIVE", "DUPLICATE", "RESOLVED_ON_SITE"]

    var body: some View {
        NavigationStack {
            Form {
                Section("Report Being Flagged") {
                    Text(report.locationLabel)
                        .font(.subheadline.weight(.semibold))
                    Text(report.description)
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }

                Section("Reason") {
                    Picker("Reason", selection: $selectedReason) {
                        ForEach(reasons, id: \.self) { reason in
                            Text(reason.replacingOccurrences(of: "_", with: " ").capitalized).tag(reason)
                        }
                    }
                    TextField("Additional details (optional)", text: $details, axis: .vertical)
                        .lineLimit(2...4)
                }

                Section {
                    SafeHerPrimaryButton(title: "Submit Flag", tint: SafeHerTheme.warningAmber) {
                        Task {
                            let ok = await viewModel.flagReport(
                                reportId: report.id,
                                reason: selectedReason,
                                details: details
                            )
                            if ok { onDismiss() }
                        }
                    }
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle("Flag Report")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onDismiss)
                }
            }
        }
    }
}
