# SafeHer — Native Android Personal Safety Application

## 1. Project Introduction

**SafeHer** is a native Android personal safety application written in **Kotlin** and **Jetpack Compose**, backed by **Firebase Authentication**, **Cloud Firestore**, and **Firebase AI Logic**, with an offline-first architecture powered by **Room**, **Android Keystore**, and **Bluetooth Low Energy (BLE)**.

It is built specifically for Android smartphones (`minSdk 24`, `targetSdk 36`) and does not rely on WebViews or browser-based UIs.

---

## 2. Core Features

- **4-Digit Normal & Duress PIN SOS System**
  - Configure two distinct 4-digit PINs: a **Normal PIN** (cancels active SOS or ends discreet emergency verification normally) and a **Duress PIN** (triggers a discreet background emergency while displaying a neutral, non-alarming UI state).
  - Incorrect PIN attempts display a generic error with progressive rate limiting and lockout—never auto-triggering SOS on typos.
  - All PINs are hashed locally via PBKDF2-HMAC-SHA256 (120,000 iterations + random 16-byte salt) and encrypted with Android Keystore AES-GCM. Plaintext PINs are never uploaded to Firebase.
  - Active Normal and Duress emergency sessions persist locally (encrypted) across navigation and app restarts until verified with the Normal PIN.
- **Native BLE SafeHer-to-SafeHer Emergency Relay Network**
  - During active Normal or Duress SOS, SafeHer advertises a compact 18-byte authenticated BLE Service Data frame (`UUID 0xFE9A`, truncated HMAC-SHA256 tag, unique incident token, timestamp, TTL, hop count—zero personal PII).
  - Nearby SafeHer users who opt in to **Bluetooth LE Emergency Relay** scan with a strict `ScanFilter` on `0xFE9A` (ignoring non-SafeHer Bluetooth devices), receive a native Android notification on verified beacons, and can **Accept & Forward** multi-hop relays (up to 5 hops) with store-and-forward cloud sync (`emergency_relay_logs`).
- **5-Tab Simplified Personal Safety Interface**
  - Calm lavender Material 3 palette (`#B57EDC`, `#DCC6F5`, `#8E5BBE`, `#FFFFFF`, `#F8F6FA`, `#E53935`).
  - Bottom navigation: **Home**, **Safe Routes**, **SOS**, **Safe Places**, **Profile**.
  - Dedicated screens for **Safe Route Navigation**, **Safety Score**, **Live Tracking**, **Emergency Contacts**, **Incident Reporting**, **Offline Emergency Mode**, **Nearby Safe Places**, and **Encrypted Evidence Vault**.
- **Offline-First Sync & Cloud Security**
  - Room database queues offline SOS packets, GPS breadcrumbs, and encrypted evidence metadata; automatically batch-syncs to Cloud Firestore when connectivity returns.
  - Zero-trust Firestore security rules (`firestore.rules`) enforce authenticated owner-only access, strict field allow-lists, and terminal state locking on resolved incidents.

---

## 3. Technology Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.x |
| UI | Jetpack Compose, Material Design 3, Poppins & Inter bundled fonts |
| Architecture | MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`) |
| Local Persistence | Room (SQLite + KSP), DataStore Preferences, Android Keystore (AES-256-GCM) |
| Cloud Backend | Firebase Authentication (Email/Password), Cloud Firestore, Firebase App Check, Firebase AI Logic |
| Proximity & Sensors | Android BLE (`BluetoothLeAdvertiser` / `BluetoothLeScanner`), Wi-Fi Direct (`WifiP2pManager`), Fused Location Provider, Accelerometer |
| Testing | JUnit 4 (JVM unit tests), `@firebase/rules-unit-testing` (`node --test` against Firestore Emulator) |

---

## 4. Project Folder Structure

> Note: Existing Gradle `namespace` (`com.example`) and `applicationId` (`com.aistudio.safeher.vxqrmk`) are intentionally preserved to maintain manifest, resource, signing, and Firebase compatibility while organizing new feature modules cleanly under `features/`.

```text
SafeHer/
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── firebase.json
├── firebase-blueprint.json
├── firestore.rules
├── firestore.test.js
├── docs/
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/
        │   │   ├── MainActivity.kt
        │   │   ├── auth/                # Email/Password Firebase Auth helpers
        │   │   ├── core/                # BLE mesh controller, hardware monitor, crypto, notifications, AI engine
        │   │   ├── data/
        │   │   │   ├── cloud/           # FirestoreModels, SafeHerCloudRepository
        │   │   │   └── local/           # Room DB/DAO/Entities, SecurityPrefsStore, IndiaSafetyDirectory
        │   │   ├── features/
        │   │   │   ├── bluetooth/
        │   │   │   │   ├── relay/       # BleRelayEngine (dedup, expiry, multi-hop, sync queue)
        │   │   │   │   └── security/    # BleEmergencyPacketCodec (18-byte HMAC-SHA256 + AES-GCM)
        │   │   │   └── sos/
        │   │   │       ├── duress/      # PersistedEmergencySession
        │   │   │       └── pin/         # DualPinManager, FourDigitEmergencyPinDialog, DualPinSetupDialog
        │   │   ├── ui/
        │   │   │   ├── components/      # BottomBar, NavigationRail, SafeHerCard, shared controls
        │   │   │   ├── screens/         # Home, SafeRoutes, SOS, SafePlaces, SafetyScore, LiveTracking, OfflineEmergency, Profile, Vault, Guardians, Alerts
        │   │   │   └── theme/           # Color, Theme, Typography
        │   │   └── viewmodel/           # SafeHerViewModel
        │   └── res/                     # Bundled fonts, drawables, strings, Firebase config
        └── test/java/com/example/       # Unit, security, resilience, QA, and Duress/BLE tests
```

---

## 5. Firebase Setup

1. Create a Firebase project and enable:
   - **Authentication → Email/Password**
   - **Cloud Firestore**
   - **App Check** (Play Integrity for release, Debug provider for development)
2. Register your Android app (`com.aistudio.safeher.vxqrmk`) and place `google-services.json` inside `app/` (or use the pre-provisioned config in this workspace).
3. Deploy the Firestore security rules (`firestore.rules`):
   ```bash
   firebase deploy --only firestore:rules
   ```
4. Collections used:
   - `/users/{uid}` (+ subcollections `guardians`, `incidents`, `journeys`, `evidence`, `usage`)
   - `/emergency_events/{incidentId}` — owner-private Normal & Duress SOS event sync (no PIN fields permitted)
   - `/emergency_relay_logs/{relayLogId}` — authenticated BLE relay participation audit logs (no sender PII)
   - `/community_reports/{reportId}` & `/volunteers/{volunteerId}`

---

## 6. Installation in Android Studio

1. Install **Android Studio Ladybug / Meerkat** or newer with **JDK 17** and **Android SDK 36**.
2. Clone or open the repository root in Android Studio.
3. Let Gradle sync dependencies automatically. Do **not** commit `local.properties` or secrets.

---

## 7. Running the Application

1. Connect a physical Android device (API 24+, recommended API 31+ for BLE testing) or launch an Android Emulator.
2. Run from Android Studio (**Run → app**) or via Gradle:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Run JVM unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest --tests "com.example.DuressPinAndBleRelayTest" --tests "com.example.SecurityHardeningTest" --tests "com.example.SafeHerQaSuiteTest"
   ```
4. Run Firestore security rules tests against the local emulator:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```

---

## 8. Bluetooth Permissions Setup

Declared in `AndroidManifest.xml`:
- **Android 12+ (API 31+):** `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`
- **Android 11 and below (API ≤ 30):** `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION`
- **Notifications (Android 13+):** `POST_NOTIFICATIONS` (used to alert opted-in User B devices when a verified nearby SafeHer emergency beacon is detected)

Open **Home → Offline Emergency Mode** (or **Profile → Bluetooth LE Emergency Relay**) to grant runtime permissions and opt in to BLE relay participation.

---

## 9. Testing Normal PIN vs Duress PIN

1. Open **SOS** (or **Profile → Security & Privacy**) and tap **Set Up** on **4-Digit Safety & Duress PIN**.
2. Choose two different strong 4-digit PINs (e.g., Normal PIN `4829`, Duress PIN `7391`, confirm `7391`).
   - Weak PINs (`0000`, `1234`), matching Normal/Duress PINs, and mismatched confirmations are rejected.
3. **Normal PIN flow**: Trigger an SOS, tap **I'm Safe — Enter PIN**, and enter `4829`. SOS deactivates normally and logs the closed incident.
4. **Duress PIN flow**: Tap **Verify PIN** (or **I'm Safe — Enter PIN** during an active SOS) and enter `7391`.
   - The dialog closes cleanly into a calm, neutral standby screen with no red emergency banners.
   - In the background, SafeHer logs a `DURESS` emergency event (`emergency_events` when online, Room queue when offline), starts BLE beacon advertising, and persists the active emergency across app restarts.
   - To end the discreet emergency safely later, open **SOS → Verify PIN** (or **Profile → Security PIN Verification**) and enter the **Normal PIN** (`4829`).
5. **Incorrect PIN flow**: Enter an unrelated 4-digit PIN (e.g., `9513`). SafeHer displays a generic incorrect PIN error without triggering SOS and locks verification after 5 consecutive failures.

---

## 10. Known Limitations

- **Physical Two-Device BLE Radio Testing**: Automated builds in this cloud environment verify packet encoding, HMAC-SHA256 verification, deduplication, expiry, and multi-hop logic via JVM unit tests, but **physical BLE RF transmission between two real Android phones cannot be verified in a headless container** and must be validated on two physical Android devices.
- **BLE Range & Obstacles**: Bluetooth Low Energy advertisements are short-range (typically 10–50 meters outdoors, shorter indoors through concrete walls) and depend on both devices having Bluetooth enabled and nearby SafeHer users opted in.
- **OEM Background Restrictions**: Aggressive battery savers (Xiaomi MIUI, Samsung One UI, Oppo/Vivo ColorOS) can throttle background BLE scanning unless the user exempts SafeHer from battery optimization.
- **Emergency Services Disclaimer**: SafeHer does **not** automatically place calls to 112/911 or dispatch police/ambulance services. Users must explicitly tap **Call 112** when safe to do so.
- **Protocol HMAC Key**: Inter-device BLE frames use a protocol-domain HMAC key to filter non-SafeHer BLE noise and casual spoofing without requiring internet access; it is not a replacement for online per-device PKI against a reverse-engineered binary.
