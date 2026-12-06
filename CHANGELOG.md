# Changelog

All notable changes to **SafeHer** are documented in this file. The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Dedicated GitHub repository structure with `docs/` engineering documentation (`INSTALLATION.md`, `DEVELOPMENT.md`, `ARCHITECTURE.md`, `FIREBASE_SETUP.md`, `BUILD_GUIDE.md`, `TROUBLESHOOTING.md`, `FEATURES.md`, `SCREENSHOTS.md`).
- GitHub Actions CI workflow (`.github/workflows/android-build.yml`) running unit tests and building/uploading Debug APKs.
- Helper build scripts under `scripts/` (`build-debug.sh`, `build-release.sh`, `clean-project.sh`).
- Community and governance files: `LICENSE`, `CONTRIBUTING.md`, `SECURITY.md`, `.editorconfig`, issue templates, pull request template, and `app/google-services.json.example`.

### Changed
- Split multi-feature Compose files into single-responsibility screen modules:
  - `ProfileAndVaultScreens.kt` → `ProfileScreen.kt`, `EvidenceVaultScreen.kt`, and `SafetyGuidesScreen.kt`
  - `OnboardingAndAssistantScreens.kt` → `OnboardingScreen.kt` and `AiSafetyAssistantScreen.kt`
- Hardened `.gitignore` to cover build outputs (`*.apk`, `*.aab`, `app/build/`), local IDE state, keystores, and secret credentials.

## [1.0.0] - 2026-12-06

### Added
- **Authentication & Security Hardening**:
  - Email/Password authentication via Firebase Auth with mandatory email verification gate.
  - PBKDF2-HMAC-SHA256 6-digit Safety PIN hashing (`CredentialHasher`), per-account exponential lockout (`AuthBruteForceProtector`), Android Keystore field encryption (`KeystoreFieldEncryptor`), and input/media/deep-link validators (`SecurityInputValidator`, `MediaUploadValidator`, `DeepLinkValidator`).
  - Zero-trust `firestore.rules` enforcing owner-only user subcollections and server-side AI rate limiting (30 requests/day, 5s cooldown).
- **Core Safety Features**:
  - SOS Command center with one-tap / hold trigger, countdown, shake detection, voice distress keyword cue, silent mode, 112 dialer intent, and pre-filled guardian SMS intent.
  - Offline-first SOS queue (Room database) with Bluetooth LE / Wi-Fi Direct mesh packet protocol (`OfflineSosMeshProtocol`, `OfflineMeshController`) and automatic cloud sync when online.
  - Safe Route Navigator with FusedLocationProvider GPS integration, offline cached India/Gandhinagar safety directory (`IndiaSafetyDirectory`), route comparison (Safest / Balanced / Fastest), and journey check-in timer.
  - AES-256-GCM Encrypted Evidence Vault (`EvidenceVaultCrypto`) supporting audio capture and photo/video locking with SHA-256 integrity digests.
  - 24x7 AI Safety Assistant powered by Firebase AI Logic (`Firebase.ai`) with Firebase App Check, `DependencyCircuitBreaker`, and offline fallback safety guidance.
  - Trusted Guardians directory (up to 5 emergency contacts), Community Safety Reports, Nearby Verified Volunteers view, and multilingual UI (English, Hindi, Gujarati).
- **UI/UX & Theming**:
  - Material 3 light, dark, and high-contrast themes using Cobalt (`#2563EB`), Electric Violet (`#7C3AED`), Emerald (`#22C55E`), Amber (`#F59E0B`), and Emergency Crimson (`#DC2626`) with bundled Poppins and Inter typography.

### Removed
- Removed Google Sign-In and Phone SMS OTP authentication flows to standardize on Email/Password authentication with email verification.
