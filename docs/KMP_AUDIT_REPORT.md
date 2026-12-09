# SafeHer — Pre-Migration Codebase Audit Report

## 1. Executive Summary

This audit inspects the existing **SafeHer** Android codebase prior to introducing a **Kotlin Multiplatform (KMP)** shared architecture supporting both Android and iOS from one shared Kotlin codebase.

- **Current Language**: Kotlin (Android app module `:app`)
- **UI Framework**: 100% Jetpack Compose + Material Design 3 (zero XML layout screens; XML used only for manifest, vector drawables, fonts, and string resources)
- **Build System**: Gradle Kotlin DSL, AGP `9.1.1`, Kotlin `2.4.21`, KSP `2.3.14`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`
- **Firebase Project**: Pre-provisioned Cloud Firestore (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`), Firebase Auth (Email/Password + Email Verification), Firebase App Check, Firebase AI Logic (`Firebase.ai`)

---

## 2. Architecture & Component Inventory

| Area | Current Implementation | Multiplatform Portability |
|---|---|---|
| **Entry Point & Navigation** | `MainActivity.kt`, 5-tab navigation (`Home`, `Safe Routes`, `SOS`, `Safe Places`, `Profile`), dedicated sub-screens | Navigation routes/tab enums/tokens move to `shared/commonMain`; Activity entry stays in Android `:app`; SwiftUI/UIViewController entry lives in `iosApp/` |
| **Authentication** | `EmailPasswordAuthHelper.kt`, `AuthAndPinScreens.kt`, Email/Password + verification + offline safety mode (no Google Sign-In) | Auth state, validation, and repository interface move to `shared/commonMain`; Firebase Android SDK stays in Android adapter; Firebase Apple SDK wired in `platform/ios/` |
| **4-Digit Dual PIN & Duress SOS** | `DualPinManager.kt`, `PersistedEmergencySession.kt`, `FourDigitPinDialog.kt`, `AuthBruteForceProtector.kt`, `CredentialHasher.kt` | **High portability** — validation, lockout state machine, session serialization, and Normal/Duress decision engine move to `shared/commonMain`; cryptographic primitives (`PBKDF2-HMAC-SHA256`) bridged via `PlatformCryptoProvider` |
| **BLE Emergency Relay** | `BleEmergencyPacketCodec.kt` (18-byte `0xFE9A` wire frame), `BleRelayEngine.kt` (dedup, expiry, max 5 hops), `OfflineMeshController.kt` | **Protocol & relay engine 100% shareable** in `shared/commonMain`; Android BLE (`BluetoothLeScanner`/`Advertiser`) isolated in `platform/android/`; iOS CoreBluetooth (`CBCentralManager`/`CBPeripheralManager`) implemented in `platform/ios/` |
| **Local Storage & Security** | Room (`SafeHerDatabase`, `SafeHerDao`, `OfflineEntities`), DataStore (`SecurityPrefsStore`), `KeystoreFieldEncryptor`, `EvidenceVaultCrypto` | Android-specific (`androidx.room`, `androidx.datastore`, `AndroidKeyStore`). Abstracted behind `PlatformSecureStorage` in `shared/commonMain`; iOS uses Keychain Services (`kSecClassGenericPassword`) |
| **Location & Sensors** | `SafetyHardwareMonitor.kt` (FusedLocationProvider, Accelerometer shake, MediaRecorder, BatteryManager, ConnectivityManager) | Android-specific. Abstracted behind `PlatformLocationProvider` in `shared/commonMain`; iOS uses CoreLocation (`CLLocationManager`) |
| **Notifications** | `SafeHerNotificationHelper.kt` (`NotificationCompat`, `NotificationChannel`, API 33 `POST_NOTIFICATIONS`) | Android-specific. Abstracted behind `PlatformNotificationDispatcher`; iOS uses `UNUserNotificationCenter` |
| **Cloud Persistence** | `FirestoreModels.kt`, `SafeHerCloudRepository.kt`, `firestore.rules`, `firebase-blueprint.json` | Domain models & repository interfaces move to `shared/commonMain`; Android uses official Firebase Android SDK; iOS uses official Firebase Apple SDK against the **exact same Firestore collections** |

---

## 3. Android-Only Dependencies Identified

The following dependencies in `app/build.gradle.kts` are Android-only and MUST NOT be imported in `shared/src/commonMain`:

- `com.google.android.gms:play-services-location`
- `androidx.activity:activity-compose`, `androidx.core:core-ktx`, `androidx.lifecycle:*`
- `androidx.room:*`, `androidx.datastore:datastore-preferences`
- `io.coil-kt:coil-compose`
- `com.google.firebase:firebase-bom` (`firebase-auth`, `firebase-firestore`, `firebase-ai`, `firebase-appcheck-*`)
- `android.bluetooth.*`, `android.security.keystore.*`, `android.net.wifi.p2p.*`, `android.hardware.SensorManager`, `android.media.MediaRecorder`
- `java.nio.ByteBuffer`, `javax.crypto.*`, `java.security.*` (replaced in `commonMain` by pure-Kotlin bit manipulation + `PlatformCryptoProvider` `expect`/`actual` or injected interface)

---

## 4. Environment Constraints & Architectural Decisions

1. **Preserving `:app` as the Android Application Module**:
   - The AI Studio Android build toolchain (`compile_applet`) and Streaming Emulator require the Android application module to remain at `:app` with unchanged signing configurations and APK output paths.
   - To keep Android building and running cleanly without breaking existing tooling, `:app` remains the Android app entry point while `shared/`, `platform/android/`, `platform/ios/`, `iosApp/`, and `docs/` establish the clean KMP workspace structure.
2. **Linux Build Host vs. macOS/Xcode Requirement**:
   - This execution environment runs Linux with no macOS host, no Xcode toolchain, no CocoaPods, and no Kotlin/Native iOS SDK downloaded.
   - Therefore, `:shared` registers `jvm()` unconditionally (compiled and tested on Linux + consumed directly by `:app`) and enables `iosArm64()` / `iosSimulatorArm64()` / `iosX64()` XCFramework targets automatically on macOS (or via `-Psafeher.enableIosTargets=true`).
   - All iOS Swift code (`iosApp/` and `platform/ios/`) and `iosMain` Kotlin code are authored for Xcode + Apple SDKs, and are explicitly documented as **requiring macOS + Xcode verification** (never falsely claimed as iOS-tested on Linux).
3. **Compose Multiplatform Plugin in Offline Container**:
   - `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21` is pre-cached locally, whereas `org.jetbrains.compose` (Compose Multiplatform + Skiko native binaries) is not pre-cached in this offline container.
   - Rather than breaking the build with unresolvable remote plugins, `shared/commonMain` exports the complete shared business logic, state machines, protocols, validation, and **SafeHer Lavender Design Tokens** (`#B57EDC`, `#DCC6F5`, `#8E5BBE`, `#FFFFFF`, `#F8F6FA`, `#E53935`), consumed by Android Jetpack Compose (`:app`) and mirrored natively in `iosApp` SwiftUI, with ready-to-enable Compose Multiplatform migration instructions in `docs/KMP_MIGRATION_GUIDE.md`.
