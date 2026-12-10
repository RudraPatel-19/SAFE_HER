import AuthenticationServices
import SwiftUI

struct AuthView: View {
    @ObservedObject var viewModel: AuthViewModel
    var onContinueOffline: () -> Void = {}
    @State private var isShowingForgotPassword: Bool = false
    @State private var isPasswordVisible: Bool = false
    @State private var isConfirmPasswordVisible: Bool = false
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.openURL) private var openURL

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    // Top bar matching Google AI Studio reference: SafeHer shield-heart + wordmark | SOS 112 pill
                    HStack {
                        HStack(spacing: 8) {
                            Image("SafeHerShieldHeart")
                                .resizable()
                                .scaledToFit()
                                .frame(width: 32, height: 32)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                                .accessibilityLabel("SafeHer Logo")
                            Text("SafeHer")
                                .font(.title3.weight(.bold))
                                .foregroundStyle(SafeHerTheme.primaryPurple)
                        }

                        Spacer()

                        Button {
                            if let url = URL(string: "tel://112") {
                                openURL(url)
                            }
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "phone.fill")
                                    .font(.system(size: 12, weight: .bold))
                                Text("SOS 112")
                                    .font(.caption.weight(.bold))
                            }
                            .foregroundStyle(SafeHerTheme.emergencyRed)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(SafeHerTheme.emergencyRedSoft)
                            .clipShape(Capsule())
                            .overlay(
                                Capsule()
                                    .stroke(SafeHerTheme.emergencyRed.opacity(0.25), lineWidth: 1)
                            )
                        }
                        .accessibilityLabel("Emergency Dial 112")
                        .accessibilityIdentifier("login_emergency_112_button")
                    }
                    .frame(maxWidth: 520)

                    // SafeHer Purple-Lavender Hero Banner (exact shared illustration asset)
                    Image("SafeHerLoginHero")
                        .resizable()
                        .scaledToFit()
                        .frame(maxWidth: 520)
                        .background(SafeHerTheme.pureWhite)
                        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 22, style: .continuous)
                                .stroke(SafeHerTheme.primaryBorder, lineWidth: 1)
                        )
                        .accessibilityLabel("SafeHer — Your Safety. Your Journey. Always Protected.")

                    VStack(spacing: 6) {
                        Text(viewModel.isSignUpMode ? "Create your account" : "Welcome back")
                            .font(.system(size: 28, weight: .bold))
                            .foregroundStyle(SafeHerTheme.primaryText)
                            .multilineTextAlignment(.center)

                        Text(
                            viewModel.isSignUpMode
                                ? "Set up your protected SafeHer profile with end-to-end encryption."
                                : "Sign in to access live journeys, guardians, and encrypted safety tools."
                        )
                        .font(.subheadline)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: 380)
                    }
                    .padding(.top, 2)

                    if let error = viewModel.errorMessage {
                        SafeHerStatusBanner(message: error, tone: .danger)
                            .frame(maxWidth: 520)
                    }
                    if let info = viewModel.infoMessage {
                        SafeHerStatusBanner(message: info, tone: .success)
                            .frame(maxWidth: 520)
                    }

                    // Elevated White Form Card matching Google AI Studio reference
                    SafeHerCard {
                        VStack(spacing: 14) {
                            // Official Sign in with Apple button following Apple Human Interface Guidelines
                            ZStack {
                                SignInWithAppleButton(.continue) { request in
                                    viewModel.prepareAppleSignInRequest(request)
                                } onCompletion: { result in
                                    Task { await viewModel.handleAppleSignInCompletion(result) }
                                }
                                .signInWithAppleButtonStyle(colorScheme == .dark ? .white : .black)
                                .frame(height: 52)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .disabled(viewModel.isLoading)
                                .opacity(viewModel.isLoading ? 0.6 : 1.0)
                                .accessibilityIdentifier("continue_with_apple_button")

                                if viewModel.isLoading {
                                    ProgressView()
                                        .tint(colorScheme == .dark ? .black : .white)
                                }
                            }

                            HStack(spacing: 10) {
                                Rectangle()
                                    .fill(SafeHerTheme.primaryBorder)
                                    .frame(height: 1)
                                Text("or continue with email")
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                                    .fixedSize()
                                Rectangle()
                                    .fill(SafeHerTheme.primaryBorder)
                                    .frame(height: 1)
                            }
                            .padding(.vertical, 2)

                            // Custom Segmented Pill Switcher matching Android Screenshot 1
                            HStack(spacing: 4) {
                                authModeTabButton(title: "Sign In", isSelected: !viewModel.isSignUpMode) {
                                    withAnimation(.easeInOut(duration: 0.18)) {
                                        viewModel.isSignUpMode = false
                                    }
                                }
                                authModeTabButton(title: "Create Account", isSelected: viewModel.isSignUpMode) {
                                    withAnimation(.easeInOut(duration: 0.18)) {
                                        viewModel.isSignUpMode = true
                                    }
                                }
                            }
                            .padding(4)
                            .background(SafeHerTheme.surfaceLavender)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .disabled(viewModel.isLoading)

                            if viewModel.isSignUpMode {
                                authIconTextField(
                                    icon: "person",
                                    placeholder: "Full name",
                                    text: $viewModel.fullName,
                                    contentType: .name,
                                    capitalization: .words
                                )
                            }

                            authIconTextField(
                                icon: "envelope",
                                placeholder: "Email address",
                                text: $viewModel.email,
                                keyboardType: .emailAddress,
                                contentType: .emailAddress,
                                capitalization: .never,
                                disableAutocorrection: true
                            )

                            authPasswordField(
                                placeholder: viewModel.isSignUpMode ? "Create password" : "Password",
                                text: $viewModel.password,
                                isVisible: $isPasswordVisible,
                                contentType: viewModel.isSignUpMode ? .newPassword : .password
                            )

                            if viewModel.isSignUpMode {
                                Text("Minimum 8 characters with letters and numbers.")
                                    .font(.caption)
                                    .foregroundStyle(SafeHerTheme.secondaryText)
                                    .frame(maxWidth: .infinity, alignment: .leading)

                                authPasswordField(
                                    placeholder: "Confirm password",
                                    text: $viewModel.confirmPassword,
                                    isVisible: $isConfirmPasswordVisible,
                                    contentType: .newPassword
                                )
                            }

                            if !viewModel.isSignUpMode {
                                HStack {
                                    Spacer()
                                    Button("Forgot password?") {
                                        isShowingForgotPassword = true
                                    }
                                    .font(.footnote.weight(.semibold))
                                    .foregroundStyle(SafeHerTheme.primaryPurple)
                                    .disabled(viewModel.isLoading)
                                }
                            }

                            SafeHerPrimaryButton(
                                title: viewModel.isSignUpMode ? "Create Account" : "Sign In",
                                systemImage: "arrow.right",
                                isLoading: viewModel.isLoading
                            ) {
                                Task { await viewModel.submit() }
                            }
                        }
                    }
                    .frame(maxWidth: 520)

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
                        .tint(SafeHerTheme.primaryPurple)
                        .frame(maxWidth: 520)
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
                    .tint(SafeHerTheme.primaryPurple)
                    .disabled(viewModel.isLoading)
                    .frame(maxWidth: 520)

                    if viewModel.isProviderOrNetworkUnavailable {
                        Text("Offline Safety Mode stays on-device without a Firebase session. Cloud sync and remote contact delivery remain paused until online sign-in succeeds.")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.secondaryText)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: 460)
                    }

                    HStack(spacing: 12) {
                        NavigationLink("Terms & Conditions") {
                            TermsAndConditionsView()
                        }
                        Text("•")
                            .foregroundStyle(SafeHerTheme.secondaryText)
                        NavigationLink("Privacy Policy") {
                            PrivacyPolicyView()
                        }
                    }
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(SafeHerTheme.primaryPurple)
                    .padding(.top, 4)
                    .padding(.bottom, 12)
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 14)
            }
            .background(SafeHerTheme.background.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .sheet(isPresented: $isShowingForgotPassword) {
                ForgotPasswordSheet(viewModel: viewModel) {
                    isShowingForgotPassword = false
                }
            }
        }
    }

    private func authModeTabButton(
        title: String,
        isSelected: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(isSelected ? .semibold : .medium))
                .foregroundStyle(isSelected ? SafeHerTheme.primaryPurple : SafeHerTheme.secondaryText)
                .frame(maxWidth: .infinity)
                .frame(height: 40)
                .background(isSelected ? SafeHerTheme.pureWhite : Color.clear)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(isSelected ? SafeHerTheme.primaryBorder : Color.clear, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
    }

    private func authIconTextField(
        icon: String,
        placeholder: String,
        text: Binding<String>,
        keyboardType: UIKeyboardType = .default,
        contentType: UITextContentType? = nil,
        capitalization: TextInputAutocapitalization = .sentences,
        disableAutocorrection: Bool = false
    ) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(SafeHerTheme.primaryPurple)
                .frame(width: 22)
            TextField(placeholder, text: text)
                .keyboardType(keyboardType)
                .textContentType(contentType)
                .textInputAutocapitalization(capitalization)
                .autocorrectionDisabled(disableAutocorrection)
                .foregroundStyle(SafeHerTheme.primaryText)
        }
        .padding(.horizontal, 14)
        .frame(height: 50)
        .background(SafeHerTheme.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(SafeHerTheme.primaryBorder, lineWidth: 1)
        )
    }

    private func authPasswordField(
        placeholder: String,
        text: Binding<String>,
        isVisible: Binding<Bool>,
        contentType: UITextContentType
    ) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "lock")
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(SafeHerTheme.primaryPurple)
                .frame(width: 22)
            Group {
                if isVisible.wrappedValue {
                    TextField(placeholder, text: text)
                        .textContentType(contentType)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled(true)
                } else {
                    SecureField(placeholder, text: text)
                        .textContentType(contentType)
                }
            }
            .foregroundStyle(SafeHerTheme.primaryText)

            Button {
                isVisible.wrappedValue.toggle()
            } label: {
                Image(systemName: isVisible.wrappedValue ? "eye.slash" : "eye")
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(SafeHerTheme.secondaryText)
                    .frame(width: 32, height: 32)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(isVisible.wrappedValue ? "Hide password" : "Show password")
        }
        .padding(.horizontal, 14)
        .frame(height: 50)
        .background(SafeHerTheme.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(SafeHerTheme.primaryBorder, lineWidth: 1)
        )
    }
}

struct ForgotPasswordSheet: View {
    @ObservedObject var viewModel: AuthViewModel
    let onDismiss: () -> Void

    var body: some View {
        NavigationStack {
            VStack(spacing: 18) {
                Image(systemName: "key.radiowaves.forward.fill")
                    .font(.system(size: 44))
                    .foregroundStyle(SafeHerTheme.darkLavender)
                    .padding(.top, 12)

                Text("Reset Your Password")
                    .font(.title3.bold())
                    .foregroundStyle(SafeHerTheme.primaryText)

                Text("Enter the email address associated with your SafeHer account. We will send a Firebase password reset link.")
                    .font(.footnote)
                    .foregroundStyle(SafeHerTheme.secondaryText)
                    .multilineTextAlignment(.center)

                if let error = viewModel.errorMessage {
                    SafeHerStatusBanner(message: error, tone: .danger)
                }
                if let info = viewModel.infoMessage {
                    SafeHerStatusBanner(message: info, tone: .success)
                }

                SafeHerCard {
                    TextField("Email Address", text: $viewModel.email)
                        .textContentType(.emailAddress)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .padding(12)
                        .background(SafeHerTheme.background)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }

                SafeHerPrimaryButton(
                    title: "Send Reset Link",
                    systemImage: "envelope.fill",
                    isLoading: viewModel.isLoading
                ) {
                    Task { await viewModel.sendPasswordReset() }
                }

                Spacer()
            }
            .padding(20)
            .background(SafeHerTheme.background)
            .navigationTitle("Forgot Password")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close", action: onDismiss)
                }
            }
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
