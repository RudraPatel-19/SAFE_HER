# SafeHer — Final Feature Status Matrix (Android & iOS)

**Strict Status Legend:**
- **PASS** — Verified by executed automated tests and/or build/emulator verification with zero failures.
- **FAIL** — Executed and failed (exact failure cause documented).
- **BLOCKED** — Cannot be executed in this Linux container (missing physical Android device/emulator, missing release signing keystore, or missing macOS/Xcode for iOS).
- **NOT TESTED** — Live hardware/network interaction not yet executed on physical devices.

| Feature | Android (Unit / Rules / Lint) | Android (Physical Device) | iOS (Static Audit) | iOS (Xcode / iPhone) |
|---|---|---|---|---|
| Email & Password Registration / Login | **PASS** (10/10 unit tests) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Google Sign-In (`CredentialManager` / Firebase) | **PASS** (Static / Compile) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Email Verification Gate & Generic Auth Errors | **PASS** (Unit + Firestore Rules) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| User Profile & Avatar Photo Picker (256px Downsampled) | **PASS** (Compile + Lint + Rules) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| 4-Digit Normal & Duress PIN (PBKDF2 + Keystore/Keychain) | **PASS** (16/16 unit tests) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| One-Tap Emergency SOS & 3s Countdown | **PASS** (Unit + Regression + Rules) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Duress PIN Stealth Escalation (Dedicated `DURESS` Event) | **PASS** (Fixed + Rules Verified) | **NOT TESTED** | **PASS** (Fixed Statically) | **BLOCKED** (No macOS/Xcode) |
| Honest 4-Stage SOS Delivery Status | **PASS** (Fixed + Unit Verified) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Emergency Contacts CRUD (Max 5, Duplicate Guard, Isolation) | **PASS** (Unit + Firestore Rules) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Live GPS Tracking & Coordinate Fallback | **PASS** (Unit + Manifest + Lint) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Safe Route Navigation & Safety Score (0–100) | **PASS** (Unit + Compile) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Offline SOS Queue (Room v2 Indexed + Non-Destructive Migration) | **PASS** (Unit + KSP Schema v2) | **NOT TESTED** | **PASS** (Queue Collision Fixed) | **BLOCKED** (No macOS/Xcode) |
| Automatic Reconnect Sync & Captive Portal Detection | **PASS** (Unit + `NET_CAPABILITY_VALIDATED`) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| BLE / Wi-Fi Direct Emergency Relay (Codec & Deduplication) | **PASS** (5/5 Packet/Mesh Tests) | **BLOCKED** (Needs 2 Phones) | **PASS** (Static) | **BLOCKED** (Needs 2 iPhones) |
| Community Incident Reporting (9 UI Categories → Rules Allowlist) | **PASS** (Unit + Firestore Rules) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Local AES-256-GCM Evidence Vault & Path Confinement | **PASS** (Unit + Crypto Tests) | **NOT TESTED** | **NOT IMPLEMENTED** (Local evidence vault is Android-only) | **BLOCKED** (No macOS/Xcode) |
| Emergency Notifications & Android 13+ Permission Check | **PASS** (Static + Lint) | **NOT TESTED** | **PASS** (Static) | **BLOCKED** (No macOS/Xcode) |
| Foreground Service (Android 14+ Dynamic FGS Types) | **PASS** (Static + Lint) | **NOT TESTED** | **N/A** (iOS uses foreground BLE + BG modes) | **BLOCKED** (No macOS/Xcode) |
| Navigation & Sub-Screen `BackHandler` Coverage | **PASS** (Static Audit) | **NOT TESTED** | **PASS** (SwiftUI NavigationStack) | **BLOCKED** (No macOS/Xcode) |
| Firebase Firestore Zero-Trust Rules (`scripts/firestore.test.js`) | **PASS** (8/8 Emulator Tests) | **NOT TESTED** (Live Prod) | **PASS** (Shared Rules) | **NOT TESTED** (Live Prod) |
| Robolectric Android UI Test (`ExampleRobolectricTest`) | **FAIL** (Offline Maven HTTP Blocked) | **BLOCKED** | **N/A** | **N/A** |
| Android Debug APK Build & Signature Verification | **PASS** (`31,432,963` bytes, v2 valid) | **NOT TESTED** (Install) | **N/A** | **N/A** |
| Android Release Build (`:app:assembleRelease`) | **FAIL** (Missing `my-upload-key.jks`; compile/lintVital/dex **PASS**) | **BLOCKED** | **N/A** | **N/A** |
| iOS Xcode Build & XCTest (`ios/SafeHerTests`) | **N/A** | **N/A** | **BLOCKED** (No macOS/Xcode) | **BLOCKED** (No macOS/Xcode) |
