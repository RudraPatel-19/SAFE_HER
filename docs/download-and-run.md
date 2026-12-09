# Downloading, Installing & Testing SafeHer (Android APK)

This guide explains how testers and developers can obtain, verify, install, and test the **SafeHer Android Debug APK** (`com.aistudio.safeher.vxqrmk`).

> **Platform Scope:** Android APK sideloading applies to Android devices (Android 7.0 / API 24 and newer). iOS apps cannot be distributed as APKs—see [`docs/ios-build.md`](ios-build.md) for Xcode Simulator, physical iPhone, and TestFlight distribution.

---

## 1. Method A — Download from GitHub Actions Artifacts

1. Open the SafeHer repository on GitHub.
2. Click the **Actions** tab and select **Android CI Build & Unit Tests**.
3. Open the most recent successful (green) workflow run on `main`.
4. Scroll to **Artifacts** and download **`SafeHer-Android-Debug-APK`**.
5. Extract the downloaded `.zip` archive to get `app-debug.apk`.
6. Transfer `app-debug.apk` to your Android phone (USB, cloud drive, or `adb install`).

**Limitations to note:**
- GitHub requires you to be logged into a GitHub account to download Actions artifacts.
- Actions artifacts automatically expire after 30 days (configured in `.github/workflows/android-build.yml`).

---

## 2. Method B — Download from GitHub Releases

1. Open the SafeHer repository on GitHub and click **Releases** (right sidebar).
2. Select the latest release tag (e.g., `v1.0.0`).
3. Download the attached APK asset (e.g., `SafeHer-Android-v1.0.0-debug.apk`).
4. Verify its SHA-256 checksum against the release notes before installing:
   ```bash
   sha256sum SafeHer-Android-v1.0.0-debug.apk
   ```
5. Transfer the APK to your Android phone and open it to install.

### Security Note on Sideloading Outside Google Play
- Installing APKs outside the Google Play Store requires enabling **Settings → Apps → Special app access → Install unknown apps** for the browser or file manager you use.
- **Google Play Protect** may display an unrecognized-developer warning for debug-signed APKs. Only proceed if you downloaded the APK directly from this repository's official GitHub Releases or Actions run and verified the SHA-256 hash.
- Disable **Install unknown apps** again after installation if you do not regularly test APKs.

---

## 3. Install & Verify Using ADB (USB Debugging)

Enable **Developer Options → USB Debugging** on your Android phone, connect via USB, and run:

```bash
# Confirm your device is recognized
adb devices

# Install or update SafeHer Debug APK
adb install -r app-debug.apk

# Confirm exact package installation
adb shell pm list packages | grep com.aistudio.safeher.vxqrmk
```

To inspect the APK locally before installing:
```bash
aapt2 dump badging app-debug.apk | head -n 10
apksigner verify --print-certs app-debug.apk
```

Expected package ID: `com.aistudio.safeher.vxqrmk` (`minSdk = 24`, `targetSdk = 36`).

---

## 4. Android Tester Verification Checklist

Mark each item as **Pass / Fail / Blocked** on a real Android device:

| Area | Test Case | Expected Result | Current Verification Status |
|---|---|---|---|
| Launch | Cold launch SafeHer from launcher icon | Opens cleanly with Lavender UI; no crash | **Requires physical device / emulator QA** |
| Auth (Sign Up) | Register a new Email/Password account | Account created in Firebase Auth; verification email sent | **Unit-tested (`AuthRepositoryTest`, `EmailPasswordAuthTest`); live device QA required** |
| Auth (Verify) | Click verification link & tap refresh in app | Email verified claim refreshes; cloud writes unlock | **Requires live Firebase Console + device QA** |
| Auth (Login) | Sign in with verified credentials & test wrong password | Valid login enters app; invalid login shows generic error | **Unit-tested; live device QA required** |
| Profile | Edit profile details and save | Persists to Firestore `users/{uid}` in named DB | **Requires live device QA** |
| Guardians | Add/edit/remove an emergency contact | Persists to `users/{uid}/guardians` | **Requires live device QA** |
| Dual PINs | Configure 4-digit Normal & Duress PINs | Stored hashed in Android Keystore; never written to Firestore | **Unit-tested (`DuressPinAndBleRelayTest`, `SecurityHardeningTest`)** |
| SOS Flow | Trigger SOS countdown, test Cancel, then test full trigger + Normal/Duress PIN | Countdown cancels cleanly; Normal PIN resolves; Duress PIN enters calm neutral screen | **Unit-tested; live GPS + device QA required** |
| Location | Grant & deny Location permissions | GPS coordinates attach when granted; graceful fallback when denied | **Requires physical device QA** |
| Safe Routes | Compare route options and start journey check-in | Routes render, journey logs to `users/{uid}/journeys` | **Requires device QA** |
| Offline Queue | Enable Airplane Mode, trigger SOS, then disable Airplane Mode | SOS queues locally in Room and syncs on reconnect | **Unit-tested (`PerformanceAndResilienceTest`); Airplane Mode device QA required** |
| BLE Relay (`0xFE9A`) | Enable BLE relay across two physical Android phones | 18-byte HMAC-authenticated frame detected and deduplicated | **Packet codec unit-tested; 2-device RF hardware QA required** |
