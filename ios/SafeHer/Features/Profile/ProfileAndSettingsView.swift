import SwiftUI

struct ProfileAndSettingsView: View {
    @ObservedObject var profileViewModel: ProfileAndGuardiansViewModel
    @ObservedObject var authViewModel: AuthViewModel
    @ObservedObject var locationService: LocationService
    @ObservedObject var notificationService: NotificationService

    @State private var fullName: String = ""
    @State private var phone: String = ""
    @State private var bloodGroup: String = ""
    @State private var medicalNotes: String = ""
    @State private var language: SupportedLanguage = .en
    @State private var silentSosDefault: Bool = false

    @State private var normalPin: String = ""
    @State private var duressPin: String = ""

    @State private var isShowingAddGuardian: Bool = false
    @State private var editingGuardian: GuardianRecord?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: SafeHerTheme.sectionSpacing) {
                    if let error = profileViewModel.errorMessage {
                        SafeHerStatusBanner(message: error, tone: .danger)
                    }
                    if let status = profileViewModel.statusMessage {
                        SafeHerStatusBanner(message: status, tone: .success)
                    }

                    profileSection
                    guardiansSection
                    dualPinSection
                    permissionsAndAccountSection
                }
                .padding(16)
            }
            .background(SafeHerTheme.background)
            .navigationTitle("Profile & Settings")
            .task {
                await profileViewModel.loadAll()
                syncLocalFields()
                await notificationService.refreshStatus()
            }
            .onChange(of: profileViewModel.profile) { _, _ in
                syncLocalFields()
            }
            .sheet(isPresented: $isShowingAddGuardian) {
                GuardianEditorSheet(existing: nil, viewModel: profileViewModel) {
                    isShowingAddGuardian = false
                }
            }
            .sheet(item: $editingGuardian) { guardian in
                GuardianEditorSheet(existing: guardian, viewModel: profileViewModel) {
                    editingGuardian = nil
                }
            }
        }
    }

    private var profileSection: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                Text("Personal Safety Profile")
                    .font(.headline)

                TextField("Full Name", text: $fullName)
                    .textFieldStyle(.roundedBorder)
                TextField("Phone Number", text: $phone)
                    .keyboardType(.phonePad)
                    .textFieldStyle(.roundedBorder)
                TextField("Blood Group (e.g., O+)", text: $bloodGroup)
                    .textFieldStyle(.roundedBorder)
                TextField("Medical Notes (optional)", text: $medicalNotes, axis: .vertical)
                    .lineLimit(2...4)
                    .textFieldStyle(.roundedBorder)

                Picker("Language", selection: $language) {
                    ForEach(SupportedLanguage.allCases) { item in
                        Text(item.displayName).tag(item)
                    }
                }
                .pickerStyle(.segmented)

                Toggle("Prefer Silent SOS Default", isOn: $silentSosDefault)
                    .font(.subheadline)
                    .tint(SafeHerTheme.darkLavender)

                SafeHerPrimaryButton(
                    title: "Save Profile",
                    isLoading: profileViewModel.isLoading
                ) {
                    guard var updated = profileViewModel.profile else { return }
                    updated.fullName = fullName
                    updated.phone = phone
                    updated.bloodGroup = bloodGroup
                    updated.medicalNotes = medicalNotes
                    updated.language = language
                    updated.silentSosDefault = silentSosDefault
                    Task { await profileViewModel.saveProfile(updated) }
                }
            }
        }
    }

    private var guardiansSection: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("Emergency Contacts")
                        .font(.headline)
                    Spacer()
                    Button {
                        isShowingAddGuardian = true
                    } label: {
                        Label("Add", systemImage: "plus.circle.fill")
                            .font(.subheadline.weight(.semibold))
                    }
                    .tint(SafeHerTheme.darkLavender)
                }

                Text("Contacts saved here are stored under your private SafeHer account. Live-share toggles store your preference only and do not grant another account direct Firestore read access.")
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                if profileViewModel.guardians.isEmpty {
                    Text("No emergency contacts saved yet.")
                        .font(.footnote)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                } else {
                    ForEach(profileViewModel.guardians) { guardian in
                        HStack(alignment: .top) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text("\(guardian.name) (Priority \(guardian.priority))")
                                    .font(.subheadline.weight(.semibold))
                                Text("\(guardian.relation) • \(guardian.phone)")
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                                Text(guardian.verified ? "Verified SafeHer Account" : "Saved Contact (\(guardian.inviteStatus.rawValue))")
                                    .font(.caption2)
                                    .foregroundStyle(guardian.verified ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber)
                            }
                            Spacer()
                            Button("Edit") {
                                editingGuardian = guardian
                            }
                            .font(.caption.weight(.semibold))
                            .tint(SafeHerTheme.darkLavender)

                            Button(role: .destructive) {
                                Task { await profileViewModel.deleteGuardian(id: guardian.id) }
                            } label: {
                                Image(systemName: "trash")
                                    .font(.caption)
                            }
                            .padding(.leading, 6)
                        }
                        if guardian.id != profileViewModel.guardians.last?.id {
                            Divider()
                        }
                    }
                }
            }
        }
    }

    private var dualPinSection: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("4-Digit Normal & Duress PINs")
                        .font(.headline)
                    Spacer()
                    StatusPill(
                        text: profileViewModel.hasPinsConfigured ? "Configured" : "Not Set",
                        color: profileViewModel.hasPinsConfigured ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }

                Text("Stored exclusively on this iPhone using PBKDF2-HMAC-SHA256 in iOS Keychain. Plaintext PINs and hashes are never uploaded to Firebase.")
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                SecureField("Normal 4-digit PIN (safely resolves SOS)", text: $normalPin)
                    .keyboardType(.numberPad)
                    .textFieldStyle(.roundedBorder)

                SecureField("Duress 4-digit PIN (discreet standby while alert stays active)", text: $duressPin)
                    .keyboardType(.numberPad)
                    .textFieldStyle(.roundedBorder)

                SafeHerPrimaryButton(
                    title: profileViewModel.hasPinsConfigured ? "Update PINs in Keychain" : "Save PINs to Keychain",
                    systemImage: "key.fill"
                ) {
                    let saved = profileViewModel.saveDualPins(normalPin: normalPin, duressPin: duressPin)
                    if saved {
                        normalPin = ""
                        duressPin = ""
                    }
                }
            }
        }
    }

    private var permissionsAndAccountSection: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                Text("Permissions & Account")
                    .font(.headline)

                HStack {
                    Text("Location")
                        .font(.subheadline)
                    Spacer()
                    Text(locationService.permissionSummary)
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }

                HStack {
                    Text("Notifications")
                        .font(.subheadline)
                    Spacer()
                    Button("Enable") {
                        Task { _ = await notificationService.requestPermission() }
                    }
                    .font(.caption.weight(.semibold))
                    .tint(SafeHerTheme.darkLavender)
                }

                Divider()

                Button(role: .destructive) {
                    authViewModel.signOut()
                } label: {
                    Label("Sign Out", systemImage: "rectangle.portrait.and.arrow.right")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
            }
        }
    }

    private func syncLocalFields() {
        guard let p = profileViewModel.profile else { return }
        fullName = p.fullName
        phone = p.phone
        bloodGroup = p.bloodGroup
        medicalNotes = p.medicalNotes
        language = p.language
        silentSosDefault = p.silentSosDefault
    }
}

private struct GuardianEditorSheet: View {
    let existing: GuardianRecord?
    @ObservedObject var viewModel: ProfileAndGuardiansViewModel
    let onDismiss: () -> Void

    @State private var name: String
    @State private var phone: String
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
        _relation = State(initialValue: existing?.relation ?? "Family")
        _priority = State(initialValue: existing?.priority ?? 1)
        _liveSharePreference = State(initialValue: existing?.liveShareEnabled ?? false)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Contact Details") {
                    TextField("Name", text: $name)
                    TextField("Phone Number", text: $phone)
                        .keyboardType(.phonePad)
                    TextField("Relationship (e.g., Mother, Sister, Friend)", text: $relation)
                    Stepper("Priority: \(priority)", value: $priority, in: 1...10)
                }

                Section("Preferences") {
                    Toggle("Live-Share Preference Flag", isOn: $liveSharePreference)
                        .tint(SafeHerTheme.darkLavender)
                    Text("Stored as a preference on your contact entry. Does not automatically grant external Firestore access.")
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }

                Section {
                    SafeHerPrimaryButton(
                        title: existing == nil ? "Save Contact" : "Update Contact",
                        isLoading: viewModel.isLoading
                    ) {
                        Task {
                            let ok = await viewModel.saveGuardian(
                                existingId: existing?.id,
                                name: name,
                                phone: phone,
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
