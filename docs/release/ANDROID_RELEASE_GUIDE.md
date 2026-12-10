# SafeHer — Android Release & Google Play Publishing Guide

## 1. Prerequisites

- OpenJDK 21 (Temurin) and Android SDK 36 (`minSdk 24`, `targetSdk 36`).
- Real `app/google-services.json` from your Firebase project (`<FIREBASE_PROJECT_ID>`, never commit to Git).
- **Email/Password** enabled in *Firebase Console → Authentication → Sign-in method*.
- Permanent external Android upload keystore (`.jks`, key alias `upload`) stored securely outside Git.
- Active Google Play Developer account with Google Play App Signing enabled.

---

## 2. Generate Permanent Upload Keystore (One-Time Setup)

Run once on a secure workstation and back up the `.jks` file and passwords in a password manager (losing this key blocks future Play updates until Play key reset):

```bash
keytool -genkeypair -v \
  -keystore safeher-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

To configure GitHub Actions (`Android Signed Production Release`), base64-encode the keystore and add these **GitHub Repository Secrets** (*Settings → Secrets and variables → Actions*):

| GitHub Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Output of `base64 -w 0 safeher-upload-key.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password (`STORE_PASSWORD`) |
| `ANDROID_KEY_ALIAS` | `upload` (must match `app/build.gradle.kts`) |
| `ANDROID_KEY_PASSWORD` | Key password (`KEY_PASSWORD`) |
| `GOOGLE_SERVICES_JSON_B64` | Output of `base64 -w 0 app/google-services.json` |

---

## 3. Version Increment Policy

Baseline values live in `gradle.properties`:
```properties
safeher.versionCode=1
safeher.versionName=1.0.0
```
- Increment `safeher.versionCode` strictly (`1 → 2 → 3 ...`) for every internal, beta, or production Play upload.
- Follow semantic versioning (`MAJOR.MINOR.PATCH`) for `safeher.versionName`.

---

## 4. Build Signed Release AAB & APK

### Option A: Automated via GitHub Actions (Recommended)
1. Open **GitHub → Actions → Android Signed Production Release → Run workflow**.
2. Enter `version_name` (e.g., `1.0.1`) and strictly higher `version_code` (e.g., `2`).
3. Leave `publish_release = false` first to validate the signed build and download the workflow artifacts (`SafeHer-v1.0.1-release.aab` and `.apk`).
4. Verify SHA-256 checksums and install the signed APK on a physical Android phone for smoke testing before uploading the AAB to Google Play.

### Option B: Local Signed Build
```bash
KEYSTORE_PATH=/secure/path/safeher-upload-key.jks \
STORE_PASSWORD="<keystore-password>" \
KEY_PASSWORD="<key-password>" \
./gradlew :app:bundleRelease :app:assembleRelease \
  -Psafeher.versionCode=2 \
  -Psafeher.versionName=1.0.1
```

Outputs:
- Play Store bundle: `app/build/outputs/bundle/release/app-release.aab`
- Direct-install signed APK: `app/build/outputs/apk/release/app-release.apk`

Verify signatures before upload:
```bash
jarsigner -verify -strict app/build/outputs/bundle/release/app-release.aab
apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
```

---

## 5. Google Play Console Submission Checklist

1. **Create App:** Package ID `com.aistudio.safeher.vxqrmk` (or your final registered ID), App Name `SafeHer`.
2. **Play App Signing:** Opt in to Google Play App Signing and upload your AAB.
3. **Store Listing Assets:**
   - App icon: 512×512 PNG (32-bit, no alpha).
   - Feature graphic: 1024×500 PNG/JPEG.
   - Phone screenshots: at least 4–8 portrait screenshots (Splash/Login, Home Dashboard, SOS Command, Safe Routes/Offline Maps, Guardians, Dual PIN Setup).
   - Short description (≤ 80 chars) & full description avoiding unverified safety guarantees (clearly state SOS requires cellular/internet for cloud sync and does not replace official 112/911 dispatch).
4. **App Content Declarations:**
   - **Privacy Policy URL:** Public HTTPS URL (draft in `STORE_PRIVACY_DISCLOSURES.md`).
   - **Data Safety Form:** Declare email, name, optional phone, location, user-submitted safety reports, and encrypted local media; mark Account Deletion supported in-app + web request path.
   - **Foreground Service Declaration:** Justify `location` and `connectedDevice` foreground service types for active user-triggered Emergency SOS tracking and BLE relay; record a short screen video demonstrating explicit user activation and persistent notification.
   - **App Access (Review Credentials):** Provide a test Email/Password demo account so Google Play reviewers can test authenticated screens without creating a real emergency.
   - **Content Rating & Target Audience:** Complete IARC questionnaire; declare not targeted at children under 13.
5. **Release Tracks (Mandatory Progression):**
   - **Internal Testing** (up to 100 testers, fast review) → verify physical device checklist.
   - **Closed Testing** (required for new personal Play accounts: ≥ 12–20 opted-in testers for 14 continuous days per current Play rules).
   - **Production Staged Rollout:** Start at `10%` → monitor 48–72 hours → `25%` → `50%` → `100%`.

---

## 6. Firebase App Check (Release)

Before enabling Firebase App Check enforcement on Firestore or Auth:
1. Register your Play App Signing SHA-256 certificate fingerprint in Firebase Console → Project Settings → Android App.
2. Verify `R.string.recaptcha_site_key` (or migrate to Play Integrity provider) matches your Firebase App Check configuration.
3. Monitor App Check metrics in Firebase Console in **Unenforced** mode before flipping to **Enforced**.
