# Feature Inventory

This document catalogs every SafeHer feature by actual implementation status so maintainers and reviewers have an honest picture of what works today versus what remains planned.

---

## Implemented Features

### 1. Authentication, Account Security & PIN Protection
- **Email/Password Registration & Sign-In** (`auth/EmailPasswordAuthHelper.kt`, `ui/screens/AuthAndPinScreens.kt`): Firebase Auth with client-side & schema-checked validation, mandatory email verification gate (`ui/screens/OtpVerificationScreen.kt`), password reset email, and account deletion workflow.
- **Brute-Force Protection** (`core/AuthBruteForceProtector.kt`): Tracks repeated failures per account with exponential delay and temporary lockout while returning generic failure feedback.
- **6-Digit Safety PIN** (`core/CredentialHasher.kt`, `data/local/SecurityPrefsStore.kt`): Salted PBKDF2-HMAC-SHA256 hashing with constant-time comparison to lock the Evidence Vault and verify SOS cancellation.
- **Biometric App Lock Toggle**: Configurable in Profile security preferences.

### 2. SOS Command Center & Offline Mesh Relay
- **One-Tap / Hold SOS Trigger** (`ui/screens/SosCommandScreen.kt`): Configurable countdown, silent SOS mode, shake-to-SOS accelerometer monitor (`core/SafetyHardwareMonitor.kt`), and distress voice cue trigger (`core/VoiceAndTtsAssistant.kt`).
- **Emergency Actions**: Direct `112` dialer launch and pre-filled SMS composition to Trusted Guardians with current GPS coordinates.
- **Offline Store-and-Forward & Mesh Protocol** (`core/OfflineSosMeshProtocol.kt`, `core/OfflineMeshController.kt`, `core/TransportCompression.kt`, `data/local/SafeHerDatabase.kt`): Stores SOS packets in Room when offline, compresses and frames payloads for Bluetooth LE / Wi-Fi Direct relay, and syncs to Firestore once back online.

### 3. Safe Route Navigator & Journey Monitoring
- **GPS & Offline Directory** (`ui/screens/SafeMapNavigatorScreen.kt`, `data/local/IndiaSafetyDirectory.kt`): FusedLocationProvider GPS integration paired with a custom offline-first Compose vector map canvas showing Police Stations, Women's Help Desks, Hospitals, Pharmacies, and 24x7 Safe Zones.
- **Route Comparison & Check-In Timer**: Compares Safest, Balanced, and Fastest route options with safety scores (0–100), live journey check-in timer, deviation/long-stop alert preferences, and Home/Work quick destinations.

### 4. AES-256-GCM Encrypted Evidence Vault
- **Encrypted Capture & Import** (`ui/screens/EvidenceVaultScreen.kt`, `core/EvidenceVaultCrypto.kt`, `core/MediaUploadValidator.kt`): Records local audio and locks user-selected photos/videos via Android's zero-permission Photo Picker after magic-byte and size validation.
- **Integrity & Export**: Generates SHA-256 checksums, binds capture timestamps and GPS metadata, syncs metadata records to Firestore, and supports authorized local export/sharing.

### 5. 24x7 AI Safety Assistant
- **Gemini Safety Guidance** (`ui/screens/AiSafetyAssistantScreen.kt`, `core/AiSafetyEngine.kt`): Powered by Firebase AI Logic (`Firebase.ai`), guarded by Firebase App Check (`core/AppCheckHelper.kt`), `core/DependencyCircuitBreaker.kt`, and Firestore daily/cooldown quota rules.
- **Offline Fallback & Voice Readout**: Seamlessly falls back to structured offline safety guides when offline or throttled, with Text-to-Speech (TTS) audio readout.

### 6. Trusted Guardians, Community Safety & Helplines
- **Trusted Guardians** (`ui/screens/TrustedGuardiansScreen.kt`): Up to 5 prioritized emergency contacts synced between Room and Firestore with one-tap call/SMS.
- **Community Safety Feed & Volunteers** (`ui/screens/AlertsCommunityScreen.kt`): Authenticated hazard reporting and nearby verified volunteer listing backed by Firestore.
- **Safety Guides & Legal Rights** (`ui/screens/SafetyGuidesScreen.kt`): Offline Indian emergency helpline directory (`112`, `181`, `1091`, etc.) and Zero FIR / legal rights guides.

### 7. Localization, Accessibility & Theming
- **Languages**: English, Hindi (`हिन्दी`), and Gujarati (`ગુજરાતી`).
- **Themes**: Material 3 Light, Dark, and High-Contrast themes (`ui/theme/Theme.kt`, `Color.kt`, `Type.kt`) with bundled Poppins and Inter fonts.
- **Onboarding Tour** (`ui/screens/OnboardingScreen.kt`): 3-step interactive onboarding with language switcher, direct 112 button, and replay option in Profile → Help & Support.

---

## Partially Implemented Features

- **Background SOS Monitoring**: Accelerometer shake detection and location monitoring operate while the app is active. A persistent Android Foreground Service with sticky notification for screen-off background monitoring is not yet implemented.
- **Release Minification (R8)**: `isMinifyEnabled` is currently `false` in `app/build.gradle.kts` and should be enabled with verified ProGuard rules before Play Store publication.

---

## Planned / Not Yet Integrated

- **Firebase Storage**: Encrypted media binaries are stored strictly on-device; cloud upload of encrypted blobs is not yet integrated (only metadata and SHA-256 digests sync to Firestore).
- **Firebase Cloud Messaging (FCM)**: Push notifications for remote guardian alerts are not integrated; updates rely on local UI state and Firestore snapshot listeners.
- **Google Maps SDK**: Live vector map tiles and turn-by-turn road routing APIs are not integrated; navigation currently uses an offline-first Compose map canvas and cached safe-place directory.
- **Automated SMS Sending Without User Confirmation**: Uses standard `ACTION_SENDTO` SMS intents for Google Play policy compliance instead of background `SEND_SMS` permission.
