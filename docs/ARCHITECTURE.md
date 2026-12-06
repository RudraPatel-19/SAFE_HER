# Architecture Guide

SafeHer follows an **MVVM + Offline-First Repository** architecture written in 100% Kotlin with Jetpack Compose (Material 3).

## High-Level System Diagram

```mermaid
flowchart LR
    subgraph Presentation["Presentation Layer (Jetpack Compose M3)"]
        Screens["ui/screens/\n(13 focused screen modules)"]
        Components["ui/components/\n(SafeHerComponents.kt)"]
        Theme["ui/theme/\n(Color, Type, Theme)"]
    end

    subgraph State["State & Coordination"]
        VM["viewmodel/SafeHerViewModel.kt\n(StateFlow + Coroutines)"]
        Overlay["viewmodel/OptimisticStateOverlay.kt"]
    end

    subgraph DomainCore["Core Security, AI & Hardware Services (core/)"]
        Crypto["CredentialHasher (PBKDF2)\nEvidenceVaultCrypto (AES-256-GCM)\nKeystoreFieldEncryptor"]
        Sec["SecurityInputValidator\nMediaUploadValidator\nDeepLinkValidator\nAuthBruteForceProtector"]
        Mesh["OfflineSosMeshProtocol\nOfflineMeshController\nTransportCompression"]
        AI["AiSafetyEngine\nAppCheckHelper\nDependencyCircuitBreaker"]
        HW["SafetyHardwareMonitor\nVoiceAndTtsAssistant\nSafeHerSecurityLogger"]
    end

    subgraph Data["Dual Offline + Cloud Data Layer"]
        Room["data/local/\nSafeHerDatabase (Room)\nSafeHerDao & OfflineEntities"]
        Prefs["data/local/SecurityPrefsStore\n(DataStore Preferences)"]
        Dir["data/local/IndiaSafetyDirectory\n(Cached Safe Zones & Helplines)"]
        Cloud["data/cloud/\nSafeHerCloudRepository\nFirestoreErrorHandler"]
        Auth["auth/EmailPasswordAuthHelper"]
    end

    Screens --> VM
    Components --> Screens
    Theme --> Screens
    VM --> Overlay
    VM --> Crypto
    VM --> Sec
    VM --> Mesh
    VM --> AI
    VM --> HW
    VM --> Room
    VM --> Prefs
    VM --> Dir
    VM --> Cloud
    VM --> Auth
```

## Repository Structure

```text
SafeHer/
├── README.md
├── LICENSE
├── CONTRIBUTING.md
├── CHANGELOG.md
├── SECURITY.md
├── .editorconfig
├── .gitignore
├── .env.example
├── firebase.json                     # Firebase project & emulator config
├── firestore.rules                   # Zero-trust Firestore security rules
├── firebase-blueprint.json           # Firestore schema blueprint
├── firestore.test.js                 # Local Firestore rules test suite
├── build.gradle.kts                  # Root Gradle plugin declarations
├── settings.gradle.kts               # Module & repository configuration
├── gradle.properties                 # Gradle JVM & AndroidX flags
├── gradlew                           # POSIX Gradle wrapper (9.3.1)
├── gradle/
│   ├── libs.versions.toml            # Version catalog (AGP 9.1.1, Kotlin 2.4.21, etc.)
│   └── wrapper/
├── .github/
│   ├── ISSUE_TEMPLATE/
│   ├── PULL_REQUEST_TEMPLATE.md
│   └── workflows/android-build.yml   # GitHub Actions CI
├── docs/                             # Engineering & operational documentation
├── scripts/                          # Helper build & clean scripts
├── screenshots/                      # Real emulator/device screenshots (user-added)
└── app/
    ├── build.gradle.kts              # App dependencies, SDK 36, signingConfigs
    ├── google-services.json.example  # Sanitized Firebase template
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/                  # Strings, colors, drawables, Poppins/Inter fonts
        │   └── java/com/example/
        │       ├── MainActivity.kt
        │       ├── auth/             # EmailPasswordAuthHelper.kt
        │       ├── core/             # 17 security, crypto, AI, mesh, sensor & logging modules
        │       ├── data/
        │       │   ├── cloud/        # Firestore models, repository, error handler
        │       │   └── local/        # Room DB/DAO/entities, DataStore prefs, offline directory
        │       ├── ui/
        │       │   ├── components/   # Reusable M3 cards, buttons, badges, inputs
        │       │   ├── screens/      # 13 focused Compose screens
        │       │   └── theme/        # Color palette, Typography, Light/Dark/High-Contrast themes
        │       └── viewmodel/        # SafeHerViewModel + OptimisticStateOverlay
        └── test/java/com/example/    # Unit & QA test suites
```

## Package & Identifier Decision

- **`namespace = "com.example"`** and **`applicationId = "com.aistudio.safeher.vxqrmk"`** are intentionally preserved across the reorganization. Renaming them without a coordinated migration breaks `google-services.json` Android client bindings, generated `R` imports, and signing continuity for existing installs.
- Inside `com.example`, code is strictly separated by architectural responsibility (`auth/`, `core/`, `data/local/`, `data/cloud/`, `viewmodel/`, `ui/theme/`, `ui/components/`, `ui/screens/`).

## Offline-First Data & Sync Flow

1. **Writes hit local storage first**: SOS incidents, encrypted evidence metadata, and journey checkpoints are persisted immediately to Room (`SafeHerDatabase`) or DataStore (`SecurityPrefsStore`) with `syncedToCloud = false`.
2. **Optimistic UI updates**: `OptimisticStateOverlay` ensures UI actions reflect instantly while background coroutines process persistence.
3. **Zero-signal relay**: When offline during SOS, `OfflineSosMeshProtocol` encodes compact compressed SOS frames (`TransportCompression`) and dispatches them via `OfflineMeshController` (BLE / Wi-Fi Direct).
4. **Opportunistic Cloud Sync**: When connectivity is restored and an authenticated, email-verified Firebase user is present, `SafeHerCloudRepository` syncs pending records to the named Firestore database (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`).
5. **AI Resilience**: `AiSafetyEngine` wraps Firebase AI Logic calls in `DependencyCircuitBreaker`. When offline or if the backend circuit opens, it seamlessly falls back to local safety guidance so users are never stranded.

## Navigation Model

`MainActivity.kt` hosts a state-driven Compose root shell with:
- Pre-auth gates: `SplashScreen` → `SafeHerOnboardingScreen` → `AuthAndPinScreens` → `OtpVerificationScreen` (email verification) / PIN lock.
- Authenticated shell: 5 bottom navigation tabs (`Home`, `Map`, `SOS`, `Community`, `Profile`) plus modal/secondary sub-screens (`TrustedGuardiansScreen`, `EvidenceVaultScreen`, `SafetyGuidesScreen`, `AiSafetyAssistantScreen`) that all register `BackHandler` to return cleanly to the parent view.
