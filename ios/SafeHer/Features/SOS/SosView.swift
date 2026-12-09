import SwiftUI

struct SosView: View {
    @ObservedObject var viewModel: SosViewModel
    @ObservedObject var offlineSyncCoordinator: OfflineSyncCoordinator
    @ObservedObject var bluetoothRelayService: CoreBluetoothRelayService
    @ObservedObject var authRepository: AuthRepository
    @ObservedObject var networkMonitor: NetworkMonitorService

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: SafeHerTheme.sectionSpacing) {
                    if case .discreetStandby = viewModel.mode {
                        // Neutral, calm UI when Duress PIN was entered. Never displays alert text or duress badges.
                        discreetStandbyContent
                    } else {
                        standardSosContent
                    }

                    offlineAndBleSection
                }
                .padding(16)
            }
            .background(SafeHerTheme.background)
            .navigationTitle("Emergency SOS")
            .sheet(isPresented: $viewModel.isShowingPinSheet) {
                FourDigitPinSheet(
                    title: "Enter 4-Digit Safety PIN",
                    subtitle: "Enter your PIN to verify emergency deactivation.",
                    errorMessage: viewModel.pinErrorMessage,
                    onSubmit: { pin in
                        viewModel.handlePinSubmission(pin)
                    },
                    onCancel: {
                        viewModel.isShowingPinSheet = false
                    }
                )
                .presentationDetents([.medium, .large])
            }
        }
    }

    private var discreetStandbyContent: some View {
        SafeHerCard {
            VStack(spacing: 16) {
                Image(systemName: "checkmark.shield.fill")
                    .font(.system(size: 48))
                    .foregroundStyle(SafeHerTheme.safeGreen)
                Text("Safety Status: Normal")
                    .font(.title3.bold())
                Text("No active alerts displayed. Tap below to manage safety check-in.")
                    .font(.footnote)
                    .foregroundStyle(SafeHerTheme.secondaryText)
                    .multilineTextAlignment(.center)

                SafeHerPrimaryButton(
                    title: "Verify Status with PIN",
                    tint: SafeHerTheme.darkLavender
                ) {
                    viewModel.requestStopWithPin()
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
        }
    }

    private var standardSosContent: some View {
        VStack(spacing: SafeHerTheme.sectionSpacing) {
            if let error = viewModel.errorMessage {
                SafeHerStatusBanner(message: error, tone: .danger)
            }
            if let banner = viewModel.statusBanner {
                SafeHerStatusBanner(message: banner, tone: .info)
            }

            SafeHerCard {
                VStack(spacing: 16) {
                    switch viewModel.mode {
                    case .idle:
                        Text("Emergency SOS")
                            .font(.title3.bold())
                        Text("Starts a 3-second cancelable countdown, captures your current GPS coordinates, and records an emergency alert in SafeHer Cloud (or queues offline).")
                            .font(.footnote)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .multilineTextAlignment(.center)

                        Button {
                            viewModel.beginCountdown(seconds: 3)
                        } label: {
                            VStack(spacing: 6) {
                                Image(systemName: "exclamationmark.triangle.fill")
                                    .font(.system(size: 38))
                                Text("SOS")
                                    .font(.title.bold())
                                Text("Tap to start 3s countdown")
                                    .font(.caption)
                            }
                            .frame(width: 176, height: 176)
                            .foregroundStyle(.white)
                            .background(
                                Circle()
                                    .fill(
                                        RadialGradient(
                                            colors: [SafeHerTheme.emergencyRed, SafeHerTheme.emergencyRedDark],
                                            center: .center,
                                            startRadius: 12,
                                            endRadius: 96
                                        )
                                    )
                            )
                            .shadow(color: SafeHerTheme.emergencyRed.opacity(0.35), radius: 12, y: 6)
                        }
                        .accessibilityLabel("Trigger Emergency SOS with 3-second countdown")

                        Toggle("Broadcast anonymized BLE 0xFE9A frame while app is open", isOn: $viewModel.enableBleOnSos)
                            .font(.footnote)
                            .tint(SafeHerTheme.darkLavender)

                    case .countdown(let seconds):
                        Text("Activating SOS in \(seconds)...")
                            .font(.title2.bold())
                            .foregroundStyle(SafeHerTheme.emergencyRed)
                        Text("Tap cancel immediately if this was accidental.")
                            .font(.footnote)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        SafeHerPrimaryButton(
                            title: "Cancel Countdown",
                            systemImage: "xmark.circle.fill",
                            tint: SafeHerTheme.darkLavender
                        ) {
                            viewModel.cancelCountdown()
                        }

                    case .activeVisible(let incidentId):
                        StatusPill(text: "ACTIVE EMERGENCY", color: SafeHerTheme.emergencyRed)
                        Text(viewModel.deliveryLabel)
                            .font(.headline)
                            .multilineTextAlignment(.center)
                        Text("Incident ID: \(incidentId)")
                            .font(.caption.monospaced())
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        Text(viewModel.lastLocationLabel)
                            .font(.footnote)
                            .foregroundStyle(SafeHerTheme.secondaryText)

                        SafeHerPrimaryButton(
                            title: "Deactivate with 4-Digit PIN",
                            systemImage: "lock.fill",
                            tint: SafeHerTheme.darkLavender
                        ) {
                            viewModel.requestStopWithPin()
                        }

                    case .discreetStandby:
                        EmptyView()
                    }
                }
                .frame(maxWidth: .infinity)
            }

            SafeHerStatusBanner(
                message: "Honest capability notice: SafeHer logs your emergency to Cloud Firestore and optional foreground BLE. It does not automatically dial 911/112 or dispatch police—call local emergency services directly if you can.",
                tone: .warning
            )
        }
    }

    private var offlineAndBleSection: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Label("Offline Queue & BLE Relay", systemImage: "dot.radiowaves.left.and.right")
                        .font(.headline)
                    Spacer()
                    StatusPill(
                        text: networkMonitor.isConnected ? "Online" : "Offline",
                        color: networkMonitor.isConnected ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }

                Text("Bluetooth State: \(bluetoothRelayService.bluetoothStateText) • \(bluetoothRelayService.statusSummary)")
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                Text("iOS platform note: CoreBluetooth Service Data advertising (0xFE9A) operates only while SafeHer is open in the foreground. iOS restricts background peripheral Service Data broadcasts.")
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                HStack(spacing: 10) {
                    Button(bluetoothRelayService.isScanning ? "Stop Relay Scan" : "Opt In & Scan BLE") {
                        bluetoothRelayService.setRelayOptIn(!bluetoothRelayService.isScanning)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(SafeHerTheme.darkLavender)

                    if !offlineSyncCoordinator.queuedItems.isEmpty, let session = authRepository.currentSession {
                        Button("Retry Sync (\(offlineSyncCoordinator.queuedItems.count))") {
                            Task { await offlineSyncCoordinator.syncPendingItems(session: session) }
                        }
                        .buttonStyle(.bordered)
                    }
                }

                if let summary = offlineSyncCoordinator.lastSyncSummary {
                    Text(summary)
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.safeGreen)
                }

                if !bluetoothRelayService.detectedFrames.isEmpty {
                    Divider()
                    Text("Detected Nearby BLE Frames (\(bluetoothRelayService.detectedFrames.count))")
                        .font(.caption.weight(.semibold))
                    ForEach(bluetoothRelayService.detectedFrames.prefix(5)) { frame in
                        HStack {
                            Text("Token \(frame.incidentToken)")
                                .font(.caption.monospaced())
                            Spacer()
                            Text("Hop \(frame.hopCount)/5")
                                .font(.caption2)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                    }
                }
            }
        }
    }
}
