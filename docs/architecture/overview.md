# SafeHer — Architecture & KMP Migration Overview

SafeHer is a mobile-only personal safety repository supporting **Android** (Kotlin + Jetpack Compose) and **iOS** (Swift + SwiftUI), backed by a single shared **Firebase** project and a staged **Kotlin Multiplatform (`:shared`)** core module.

## 1. Module & Platform Architecture

| Module / Directory | Technology | Responsibility |
|---|---|---|
| `:shared` (`shared/`) | Kotlin Multiplatform (`commonMain`, `jvmMain`, `iosMain`, `commonTest`) | Platform-independent domain rules, Firebase schema constants & allowlist normalizers, auth/PIN/guardian/community validation, emergency workflow/BLE `0xFE9A` protocol constants, Web Mercator offline map tile math & catalog. Compiled on Linux/JVM for Android `:app` and configured to export `SafeHerShared.xcframework` on macOS for iOS. |
| `:app` (`app/`) | Kotlin + Jetpack Compose (M3), MVVM, Room v3, WorkManager, DataStore, Firebase Android SDK | Android application (`com.aistudio.safeher.vxqrmk`, `minSdk 24`, `targetSdk 36`). Consumes `:shared`, handles Android permissions, FusedLocation GPS, foreground emergency service, Android Keystore AES-GCM, OkHttp offline raster tile downloads, and Android BLE `0xFE9A`. |
| `ios/` | Swift 5.9 + SwiftUI (`iOS 17.0+`), MVVM, Swift Concurrency, XcodeGen, Firebase Apple SDK | Native iOS application (`SafeHer.xcodeproj` generated from `ios/project.yml`). Uses CoreLocation, MapKit (`MKLocalSearch` + `MKDirections`), CoreBluetooth (`0xFE9A`), Keychain PBKDF2 PIN storage, and `.completeFileProtection` offline JSON queueing against the same Firestore schema. |
| Root Firebase & `firebase/` | Firestore Rules (`firestore.rules`), `firebase.json`, `firebase-blueprint.json`, `firebase/firestore/firestore.indexes.json`, `firebase/storage/storage.rules`, `firebase/functions/` | Zero-trust database rules, named Firestore database config, composite indexes, storage rules, Cloud Functions, and emulator security test suite (`scripts/testing/firestore.test.js`). |

> **Module Path Note:** `:app` stays at `app/` (rather than `androidApp/`) and `firebase.json` / `firestore.rules` remain at root in AI Studio so Gradle builds, APK outputs (`app/build/outputs/apk/debug/app-debug.apk`), and Firebase rule deployment work out of the box. For a standalone GitHub clone that moves Android under `android/` and Firebase config into `firebase/`, `scripts/deployment/reorganize-for-github.sh` is provided.

## 2. Staged KMP Migration Status

| Layer | Status | Current Home |
|---|---|---|
| Firebase schema constants & allowlist normalizers (`triggerType`, `deliveryStatus`, `category`) | **Migrated to `:shared` & consumed by `:app`** | `shared/src/commonMain/kotlin/com/safeher/shared/firebase/` |
| Offline map tile math, bounding box planner, storage estimator & Indian city catalog | **Migrated to `:shared` & consumed by `:app`** | `shared/src/commonMain/kotlin/com/safeher/shared/tracking/` |
| Auth, PIN, guardian, community & emergency validation/state rules | **Migrated to `:shared` & unit-tested** | `shared/src/commonMain/kotlin/com/safeher/shared/` |
| Platform clock & locale-safe helpers (`expect`/`actual`) | **Implemented (`jvmMain` + `iosMain`)** | `shared/src/jvmMain/` & `shared/src/iosMain/` |
| Native Android persistence, UI & hardware (Room v3, WorkManager, Keystore, BLE, FGS, Compose) | **Kept native in `:app`** | `app/src/main/java/com/example/` |
| Native iOS persistence, UI & hardware (SwiftUI, Keychain, CoreLocation, MapKit, CoreBluetooth) | **Kept native in `ios/`** | `ios/SafeHer/` |

## 3. Feature Parity Matrix (Honest Status)

| Feature | Android (`:app` + `:shared`) | iOS (`ios/`) |
|---|---|---|
| Email/Password Auth & Profile Auto-Creation | Implemented & JVM/rules tested (live Console toggle + device test pending) | Implemented (macOS Xcode compile/test pending) |
| 4-Digit Normal & Duress PIN (PBKDF2 local only) | Implemented & JVM tested (Keystore AES-GCM) | Implemented (Keychain; Xcode build pending) |
| Emergency SOS (3s countdown, 4-stage delivery status, offline queue) | Implemented & JVM/rules tested | Implemented (Xcode build pending) |
| Trusted Emergency Contacts (max 5, duplicate guard) | Implemented & JVM/rules tested | Implemented (Xcode build pending) |
| Offline Maps (OkHttp tile downloader, Pause/Resume/Cancel/Delete, local viewer) | Implemented & JVM tested (live download/device test pending) | Not implemented (uses online Apple MapKit) |
| Safe Routes, Safety Score & Nearby Safe Places | Implemented & JVM tested | Implemented via Apple MapKit (Xcode build pending) |
| Community Safety Reports & Public Volunteers | Implemented & JVM/rules tested (with offline Room queue) | Implemented (Xcode build pending) |
| Local AES-256-GCM Evidence Vault | Implemented & JVM tested | Android-only |
| BLE Emergency Relay (`0xFE9A`, 18-byte HMAC frame, max 5 hops) | Protocol JVM tested; 2-device RF test pending | CoreBluetooth implemented; Xcode & 2-iPhone RF test pending |
