# SafeHer — Release Management & Download Portal Operations

This document defines how SafeHer builds, signs, validates, and publishes Android and iOS releases consumed by the automatic device-detecting Download Portal (`docs/download/`).

---

## 1. Architecture Overview

- **Static Download Portal:** `docs/download/index.html`, `docs/download/device-detector.js`, `docs/download/app.js`, `docs/download/styles.css`
- **Android Release Manifest:** `releases/android/latest.json` + `releases/android/release-notes.md`
- **iOS Release Manifest:** `releases/ios/latest.json` + `releases/ios/release-notes.md`
- **Automated Portal Security & Routing Tests:** `scripts/testing/download-portal.test.js`

Hosting `docs/download/` on GitHub Pages (or any static HTTPS host serving the repository root so `../../releases/<platform>/latest.json` resolves) automatically serves the correct platform download without backend infrastructure.

---

## 2. Release Security Rules (Enforced in Code)

`docs/download/device-detector.js` enforces strict release hygiene before enabling any download link:

| Rule | Android (`validateAndroidRelease`) | iOS (`validateIosRelease`) |
|---|---|---|
| Transport security | `https://` only (`http://` and `javascript:` rejected) | `https://` only |
| Debug/unsigned block | Requires `buildType === "release"` and `signed === true`; blocks any URL containing `debug` | Blocks `.ipa` and `.apk` direct file links |
| Integrity verification | Requires a 64-character hex `sha256` checksum matching the published `.apk` | Requires official Apple host (`apps.apple.com` or `testflight.apple.com`) |
| Unreleased honesty | `downloadUrl: null` renders an explicit **Release Pending** state (never a dead/fake link) | `appStoreUrl: null` and `testFlightUrl: null` render **Release Pending** |

---

## 3. Publishing an Android Signed Production Release

1. Update `safeher.versionCode` (strictly incremented integer) and `safeher.versionName` (semver) in `gradle.properties`.
2. Run GitHub Actions → **Android Signed Production Release** (`.github/workflows/android-release.yml`) with:
   - `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS=upload`, `ANDROID_KEY_PASSWORD`, and `GOOGLE_SERVICES_JSON_B64` configured in Repository Secrets.
   - Or locally via `KEYSTORE_PATH=... STORE_PASSWORD=... KEY_PASSWORD=... bash scripts/build/build-release.sh apk`.
3. Compute the SHA-256 checksum of the signed release APK:
   ```bash
   sha256sum SafeHer-v1.0.1-release.apk
   ```
4. Upload `SafeHer-v1.0.1-release.apk` (and `.aab` for Google Play Console) to a GitHub Release tag (e.g., `v1.0.1`).
5. Update `releases/android/latest.json`:
   - `versionName`, `versionCode`, `releaseDate`
   - `distributionChannel`: `"github_release"` or `"google_play"`
   - `downloadUrl`: exact HTTPS GitHub Release asset URL ending in `.apk`
   - `fileSizeLabel`: exact file size (e.g., `"24.8 MB"`)
   - `sha256`: exact 64-character hex SHA-256 digest
   - `releaseNotes`: user-facing changelog array
6. Update `releases/android/release-notes.md` and run `node --test scripts/testing/download-portal.test.js` before committing.

---

## 4. Publishing an iOS Release (macOS / Xcode Required)

1. Increment `CFBundleShortVersionString` and `CFBundleVersion` in `ios/project.yml` and regenerate with `xcodegen generate`.
2. Archive and sign on macOS with your Apple Distribution certificate and provisioning profile, or run `.github/workflows/ios-release.yml` with Apple signing secrets.
3. Upload the archive to **App Store Connect** for **TestFlight** or **App Store** review.
4. Once approved, update `releases/ios/latest.json`:
   - Set `testFlightUrl` to `https://testflight.apple.com/join/<code>` (beta) and/or `appStoreUrl` to `https://apps.apple.com/app/id<appId>` (production).
   - Update `versionName`, `buildNumber`, `releaseDate`, `distributionChannel`, and `releaseNotes`.
5. Update `releases/ios/release-notes.md` and run `node --test scripts/testing/download-portal.test.js`.

---

## 5. Verification Before Every Release Publish

```bash
# 1. Portal device-detection & release manifest security tests
node --test scripts/testing/download-portal.test.js

# 2. Android & shared KMP unit tests
./gradlew :shared:jvmTest :app:testDebugUnitTest

# 3. Firestore security rules emulator tests
firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"
```
