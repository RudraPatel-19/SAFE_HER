import SwiftUI

/// Dedicated Emergency Contacts management screen matching Android's TrustedGuardiansScreen.
/// Supports listing, adding, editing, deleting, priority ordering, verification status display,
/// and live-share preference toggles backed by Cloud Firestore `users/{uid}/guardians`.
struct EmergencyContactsView: View {
    @ObservedObject var viewModel: ProfileAndGuardiansViewModel

    @State private var isShowingAddSheet: Bool = false
    @State private var editingGuardian: GuardianRecord?
    @State private var deletingGuardian: GuardianRecord?

    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .danger)
                }
                if let status = viewModel.statusMessage {
                    SafeHerStatusBanner(message: status, tone: .success)
                }

                SafeHerCard {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Label("Trusted Emergency Contacts", systemImage: "person.2.shield.fill")
                                .font(.headline)
                                .foregroundStyle(SafeHerTheme.darkLavender)
                            Spacer()
                            StatusPill(
                                text: "\(viewModel.guardians.count) Saved",
                                color: viewModel.guardians.isEmpty ? SafeHerTheme.warningAmber : SafeHerTheme.safeGreen
                            )
                        }
                        Text("Contacts added here are stored under your private SafeHer account and used for SOS push dispatch (when linked by email) and live location sharing.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                    }
                }

                if viewModel.isLoading && viewModel.guardians.isEmpty {
                    ProgressView("Loading emergency contacts...")
                        .padding(.top, 24)
                } else if viewModel.guardians.isEmpty {
                    SafeHerCard {
                        VStack(spacing: 12) {
                            Image(systemName: "person.badge.plus")
                                .font(.system(size: 38))
                                .foregroundStyle(SafeHerTheme.darkLavender)
                            Text("No Emergency Contacts Yet")
                                .font(.headline)
                                .foregroundStyle(SafeHerTheme.primaryText)
                            Text("Add at least one trusted family member or friend so SafeHer can alert them during an SOS emergency.")
                                .font(.footnote)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                                .multilineTextAlignment(.center)
                            SafeHerPrimaryButton(
                                title: "Add First Emergency Contact",
                                systemImage: "plus.circle.fill"
                            ) {
                                isShowingAddSheet = true
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                    }
                } else {
                    ForEach(viewModel.guardians) { guardian in
                        guardianCard(guardian)
                    }
                }
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Emergency Contacts")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    isShowingAddSheet = true
                } label: {
                    Label("Add Contact", systemImage: "plus.circle.fill")
                }
                .tint(SafeHerTheme.darkLavender)
            }
        }
        .task {
            await viewModel.loadAll()
        }
        .refreshable {
            await viewModel.loadAll()
        }
        .sheet(isPresented: $isShowingAddSheet) {
            EmergencyContactEditorSheet(existing: nil, viewModel: viewModel) {
                isShowingAddSheet = false
            }
        }
        .sheet(item: $editingGuardian) { guardian in
            EmergencyContactEditorSheet(existing: guardian, viewModel: viewModel) {
                editingGuardian = nil
            }
        }
        .alert("Remove Emergency Contact?", isPresented: Binding(
            get: { deletingGuardian != nil },
            set: { if !$0 { deletingGuardian = nil } }
        )) {
            Button("Cancel", role: .cancel) { deletingGuardian = nil }
            Button("Remove", role: .destructive) {
                if let target = deletingGuardian {
                    deletingGuardian = nil
                    Task { await viewModel.deleteGuardian(id: target.id) }
                }
            }
        } message: {
            Text("Remove \(deletingGuardian?.name ?? "this contact") from your SafeHer emergency contacts?")
        }
    }

    private func guardianCard(_ guardian: GuardianRecord) -> some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 8) {
                            Text(guardian.name)
                                .font(.headline)
                                .foregroundStyle(SafeHerTheme.primaryText)
                            StatusPill(
                                text: "Priority \(guardian.priority)",
                                color: SafeHerTheme.darkLavender
                            )
                        }
                        Text("\(guardian.relation) • \(guardian.phone)")
                            .font(.subheadline)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        if !guardian.email.isEmpty {
                            Text(guardian.email)
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }
                    Spacer()
                }

                HStack(spacing: 8) {
                    StatusPill(
                        text: guardian.verified ? "Verified Account" : guardian.inviteStatus.rawValue,
                        color: guardian.verified ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                    if guardian.liveShareEnabled {
                        StatusPill(text: "Live Share Ready", color: SafeHerTheme.infoBlue)
                    }
                }

                Divider()

                HStack(spacing: 12) {
                    if let telURL = URL(string: "tel://\(guardian.phone.filter { $0.isNumber || $0 == "+" })"),
                       !guardian.phone.isEmpty {
                        Link(destination: telURL) {
                            Label("Call", systemImage: "phone.fill")
                                .font(.caption.weight(.semibold))
                        }
                        .buttonStyle(.bordered)
                        .tint(SafeHerTheme.safeGreen)
                    }

                    Button {
                        editingGuardian = guardian
                    } label: {
                        Label("Edit", systemImage: "pencil")
                            .font(.caption.weight(.semibold))
                    }
                    .buttonStyle(.bordered)
                    .tint(SafeHerTheme.darkLavender)

                    Spacer()

                    Button(role: .destructive) {
                        deletingGuardian = guardian
                    } label: {
                        Label("Delete", systemImage: "trash")
                            .font(.caption.weight(.semibold))
                    }
                    .buttonStyle(.bordered)
                }
            }
        }
    }
}

struct EmergencyContactEditorSheet: View {
    let existing: GuardianRecord?
    @ObservedObject var viewModel: ProfileAndGuardiansViewModel
    let onDismiss: () -> Void

    @State private var name: String
    @State private var phone: String
    @State private var email: String
    @State private var relation: String
    @State private var priority: Int
    @State private var liveSharePreference: Bool

    init(
        existing: GuardianRecord?,
        viewModel: ProfileAndGuardiansViewModel,
        onDismiss: @escaping () -> Void
    ) {
        self.existing = existing
        self.viewModel = viewModel
        self.onDismiss = onDismiss
        _name = State(initialValue: existing?.name ?? "")
        _phone = State(initialValue: existing?.phone ?? "")
        _email = State(initialValue: existing?.email ?? "")
        _relation = State(initialValue: existing?.relation ?? "Family")
        _priority = State(initialValue: existing?.priority ?? 1)
        _liveSharePreference = State(initialValue: existing?.liveShareEnabled ?? false)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Contact Details") {
                    TextField("Full Name", text: $name)
                        .textContentType(.name)
                    TextField("Phone Number", text: $phone)
                        .keyboardType(.phonePad)
                        .textContentType(.telephoneNumber)
                    TextField("SafeHer Email (optional, for push & live share)", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    TextField("Relationship (e.g., Mother, Sister, Friend)", text: $relation)
                    Stepper("Priority Rank: \(priority)", value: $priority, in: 1...10)
                }

                Section("Live Location Sharing Preference") {
                    Toggle("Include in Live Location Shares", isOn: $liveSharePreference)
                        .tint(SafeHerTheme.darkLavender)
                    Text("When enabled, this contact's email is automatically included when you start a time-bounded Live Location Share.")
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }

                Section {
                    SafeHerPrimaryButton(
                        title: existing == nil ? "Save Emergency Contact" : "Update Emergency Contact",
                        isLoading: viewModel.isLoading
                    ) {
                        Task {
                            let ok = await viewModel.saveGuardian(
                                existingId: existing?.id,
                                name: name,
                                phone: phone,
                                email: email,
                                relation: relation,
                                priority: priority,
                                liveSharePreference: liveSharePreference
                            )
                            if ok { onDismiss() }
                        }
                    }
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle(existing == nil ? "Add Emergency Contact" : "Edit Contact")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: onDismiss)
                }
            }
        }
    }
}
