import SwiftUI

struct AuthView: View {
    @ObservedObject var viewModel: AuthViewModel
    var onContinueOffline: () -> Void = {}

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    VStack(spacing: 8) {
                        Image(systemName: "shield.lefthalf.filled")
                            .font(.system(size: 48))
                            .foregroundStyle(SafeHerTheme.darkLavender)
                        Text(viewModel.isSignUpMode ? "Create SafeHer Account" : "Sign In to SafeHer")
                            .font(.title2.bold())
                        Text("Use your SafeHer Email & Password account shared across Android and iOS.")
                            .font(.footnote)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.top, 12)

                    Picker("Mode", selection: $viewModel.isSignUpMode) {
                        Text("Sign In").tag(false)
                        Text("Create Account").tag(true)
                    }
                    .pickerStyle(.segmented)

                    if let error = viewModel.errorMessage {
                        SafeHerStatusBanner(message: error, tone: .danger)
                    }
                    if let info = viewModel.infoMessage {
                        SafeHerStatusBanner(message: info, tone: .success)
                    }

                    SafeHerCard {
                        VStack(spacing: 14) {
                            if viewModel.isSignUpMode {
                                TextField("Full Name", text: $viewModel.fullName)
                                    .textContentType(.name)
                                    .textInputAutocapitalization(.words)
                                    .padding(12)
                                    .background(SafeHerTheme.background)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                            }

                            TextField("Email Address", text: $viewModel.email)
                                .textContentType(.emailAddress)
                                .keyboardType(.emailAddress)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .padding(12)
                                .background(SafeHerTheme.background)
                                .clipShape(RoundedRectangle(cornerRadius: 10))

                            SecureField("Password", text: $viewModel.password)
                                .textContentType(viewModel.isSignUpMode ? .newPassword : .password)
                                .padding(12)
                                .background(SafeHerTheme.background)
                                .clipShape(RoundedRectangle(cornerRadius: 10))

                            if viewModel.isSignUpMode {
                                SecureField("Confirm Password", text: $viewModel.confirmPassword)
                                    .textContentType(.newPassword)
                                    .padding(12)
                                    .background(SafeHerTheme.background)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))

                                Text("Password must be at least 8 characters and include uppercase, lowercase, and a number.")
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }
                    }

                    SafeHerPrimaryButton(
                        title: viewModel.isSignUpMode ? "Create Account" : "Sign In",
                        isLoading: viewModel.isLoading
                    ) {
                        Task { await viewModel.submit() }
                    }

                    if !viewModel.isSignUpMode {
                        Button("Forgot Password?") {
                            Task { await viewModel.sendPasswordReset() }
                        }
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(SafeHerTheme.darkLavender)
                        .disabled(viewModel.isLoading)
                    }

                    if viewModel.isProviderOrNetworkUnavailable && !viewModel.isLoading {
                        Button {
                            Task { await viewModel.submit() }
                        } label: {
                            Label(
                                viewModel.isSignUpMode ? "Retry Creating Account" : "Retry Online Sign-In",
                                systemImage: "arrow.clockwise"
                            )
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                        }
                        .buttonStyle(.bordered)
                        .tint(SafeHerTheme.darkLavender)
                    }

                    Button {
                        onContinueOffline()
                    } label: {
                        Label(
                            viewModel.isProviderOrNetworkUnavailable
                                ? "Continue in Local Offline Safety Mode"
                                : "Use Offline Safety Mode (No Internet)",
                            systemImage: "lock.shield"
                        )
                        .font(.subheadline.weight(.medium))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                    }
                    .buttonStyle(.bordered)
                    .tint(SafeHerTheme.darkLavender)
                    .disabled(viewModel.isLoading)

                    if viewModel.isProviderOrNetworkUnavailable {
                        Text("Offline Safety Mode stays on-device without a Firebase session. Cloud sync and remote contact delivery remain paused until online sign-in succeeds.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .multilineTextAlignment(.center)
                    }
                }
                .padding(20)
            }
            .background(SafeHerTheme.background)
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

struct EmailVerificationView: View {
    let email: String
    @ObservedObject var viewModel: AuthViewModel

    var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                Spacer()

                Image(systemName: "envelope.badge.shield.half.filled")
                    .font(.system(size: 56))
                    .foregroundStyle(SafeHerTheme.darkLavender)

                Text("Verify Your Email")
                    .font(.title2.bold())

                Text("SafeHer Cloud Firestore rules require a verified email before syncing profiles, guardians, or emergency alerts. We sent a verification link to:")
                    .font(.subheadline)
                    .foregroundStyle(SafeHerTheme.secondaryText)
                    .multilineTextAlignment(.center)

                Text(email)
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(SafeHerTheme.lightLavender.opacity(0.4))
                    .clipShape(Capsule())

                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .danger)
                }
                if let info = viewModel.infoMessage {
                    SafeHerStatusBanner(message: info, tone: .info)
                }

                VStack(spacing: 12) {
                    SafeHerPrimaryButton(
                        title: "I Have Verified — Refresh",
                        systemImage: "checkmark.arrow.trianglehead.counterclockwise",
                        isLoading: viewModel.isLoading
                    ) {
                        Task { await viewModel.refreshVerificationStatus() }
                    }

                    Button("Resend Verification Email") {
                        Task { await viewModel.resendVerificationEmail() }
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(SafeHerTheme.darkLavender)
                    .disabled(viewModel.isLoading)

                    Button("Sign Out", role: .destructive) {
                        viewModel.signOut()
                    }
                    .font(.footnote)
                    .padding(.top, 8)
                }

                Spacer()
            }
            .padding(24)
            .background(SafeHerTheme.background.ignoresSafeArea())
        }
    }
}
