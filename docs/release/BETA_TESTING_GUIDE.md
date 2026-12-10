# SafeHer — Beta Testing & Distribution Guide

## 1. Pre-Beta Blocker (Complete First!)

Before inviting any beta tester to sign up or log in:
1. Open [Firebase Console](https://console.firebase.google.com/) → your SafeHer project (`<FIREBASE_PROJECT_ID>`).
2. Go to **Authentication → Sign-in method**.
3. Click **Email/Password** → toggle **Enable** → click **Save**.
4. Deploy current security rules: `firebase deploy --only firestore:rules,firestore:indexes`.

Without Step 1–3, testers will receive the `PROVIDER_DISABLED` error and can only exercise **Local Offline Safety Mode**.

---

## 2. Distributing Android Beta Builds

### Track A — Immediate Internal Debug APK (Technical Testers)
1. Push to `main` (or trigger **GitHub → Actions → Android Build & Debug APK**).
2. Ensure GitHub Secret `GOOGLE_SERVICES_JSON_B64` is configured so the CI APK points to the real Firebase project (not the placeholder template).
3. Download **`SafeHer-Android-Debug-APK`** from workflow artifacts, unzip `app-debug.apk`, and install on Android 7.0+ (`adb install -r app-debug.apk` or device file manager with "Install unknown apps" enabled).

### Track B — Google Play Internal Testing (Recommended for External/Non-Technical Testers)
1. Run **GitHub → Actions → Android Signed Production Release** to generate `SafeHer-v<version>-release.aab`.
2. Upload the signed AAB to **Google Play Console → Testing → Internal testing**.
3. Add tester Google emails and share the Play Console opt-in link.

---

## 3. Distributing iOS Beta Builds (TestFlight — Requires macOS)

1. Build and archive `SafeHer` in Xcode on macOS with your real `GoogleService-Info.plist` and Apple Developer Team.
2. Upload the archive to **App Store Connect → TestFlight**.
3. Add internal testers (instant) or external testers (after Apple Beta App Review).

---

## 4. Physical Device Beta QA Checklist (Must Complete Before Store Launch)

Every beta cycle should verify these 10 real-device scenarios and record **Pass / Fail / Device Model / OS Version**:

1. **Cold Start & No Blue Screen:** Force-stop app → launch cold → verify SafeHer lavender-white splash appears cleanly and transitions to Onboarding/Login/Home with zero blue/blank freeze.
2. **Email/Password Auth Lifecycle:** Register new user → confirm Firestore `users/{uid}` created → sign out → test wrong password → test duplicate email → test Forgot Password → sign back in → kill & reopen app (session persists).
3. **Local Offline Safety Mode & Recovery:** Turn on Airplane Mode → tap **Continue in Local Offline Safety Mode** → verify clear offline banner is shown → disable Airplane Mode → tap **Sign In** on banner and verify online login succeeds.
4. **4-Digit Normal & Duress PINs:** Configure Normal PIN (e.g., `2580`) and distinct Duress PIN (e.g., `4791`) → trigger SOS → verify Normal PIN cancels visibly → trigger SOS again → enter Duress PIN → confirm UI exits neutrally while discreet emergency recording remains active.
5. **Emergency SOS Countdown & 112 Dialer:** Test 3-second cancelable countdown (cancel before 0s → no incident recorded), full trigger → confirm honest status labels (never falsely claiming contacts confirmed receipt), and `SOS 112` dialer intent opens pre-filled `112`.
6. **Emergency Contacts (Guardians):** Add, edit, toggle live-share, and delete up to 5 contacts; confirm persistence across restart.
7. **GPS, Live Tracking & Safe Routes:** Grant foreground location → confirm real coordinates load → start/check-in/complete Safe Journey.
8. **Offline Maps (Android):** Search city → download tile pack → Pause → Resume → Cancel another pack → enable Airplane Mode → verify downloaded map tiles render offline → Delete pack and confirm storage frees up.
9. **Airplane-Mode Offline Queue & Auto-Sync:** Trigger SOS & submit community report while offline → disable Airplane Mode → confirm `SafeHerOfflineSyncWorker` (Android) / `OfflineSyncCoordinator` (iOS) syncs once with zero duplicates.
10. **BLE Offline Relay (`0xFE9A`, 2 Physical Phones):** Opt into BLE relay on Phone A & Phone B → turn off Wi-Fi/Cellular on Phone A → trigger SOS → confirm Phone B detects anonymized `0xFE9A` frame without displaying Phone A's PII, and verify Account Deletion removes user data cleanly on a disposable test account.

---

## 5. Beta Bug Report Template

```markdown
- Platform & Version: Android / iOS | App v1.0.0 (code 1)
- Device & OS: e.g., Pixel 8 (Android 15) / iPhone 15 (iOS 18.2)
- Network State: Online (Wi-Fi/5G) / Offline (Airplane Mode)
- Auth State: Signed In (Firebase) / Local Offline Safety Mode
- Steps to Reproduce:
  1. ...
  2. ...
- Expected vs. Actual Behavior:
- Screenshot / Video attached: Yes / No
```
