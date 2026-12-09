# SafeHer Android APK Distribution & Release Guide

Do **not** commit generated `.apk` binaries, keystores, or signing passwords into Git. Distribute installable APKs via **GitHub Actions Artifacts** or **GitHub Releases**.

---

## Latest Local Verified Debug Build Metadata

| Field | Verified Value |
|---|---|
| Build Variant | **Debug** (testing only — NOT a production release) |
| Local Output Path | `app/build/outputs/apk/debug/app-debug.apk` (or `android/app/build/outputs/apk/debug/app-debug.apk` after reorganizing) |
| Application ID | `com.aistudio.safeher.vxqrmk` |
| Version | `1.0` (`versionCode = 1`) |
| Min / Target / Compile SDK | API `24` (Android 7.0) / API `36` / API `36` (`minorApiLevel = 1`) |
| Verified File Size | `31,430,968` bytes (~30.0 MB) |
| Verified SHA-256 | `da4329a316fe6b6270980fab7e1def4f511b957ab6b7d19ced4b497a0d4c2938` |
| Signing Certificate | Debug keystore (`CN=Android Debug, O=Android, C=US`) |
| GitHub Release Asset Name | `SafeHer-Android-v1.0.0-debug.apk` *(generated automatically when tag `v1.0.0` is pushed)* |

---

## Direct Download Methods

### Method A — GitHub Actions Artifact (`SafeHer-Android-Debug-APK`)
1. Open the repository on GitHub → **Actions** → **Android CI Build & Unit Tests**.
2. Click the latest green workflow run.
3. Under **Artifacts**, download **`SafeHer-Android-Debug-APK`** and unzip `app-debug.apk`.
4. *(Note: Downloading GitHub Actions artifacts requires being signed into GitHub, and artifacts expire after 30 days.)*

### Method B — GitHub Releases (`SafeHer-Android-v1.0.0-debug.apk`)
1. Push a version tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) or manually run **Actions → Android Debug APK GitHub Release**.
2. Open the repository's **Releases** page and download `SafeHer-Android-v1.0.0-debug.apk`.
3. Verify the SHA-256 checksum published in the release notes before installing.

---

## Debug APK vs Release APK

| Attribute | Debug APK (`:app:assembleDebug`) | Release APK (`:app:assembleRelease`) |
|---|---|---|
| Intended Use | Development, QA, and tester installs | Production / public distribution |
| Signing | Debug keystore (`debug.keystore`) | Private upload/release keystore injected via secure CI secrets (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) |
| Security Rules | Never describe as a production release | Never commit `.jks`/`.keystore` or passwords to Git |

See [`docs/download-and-run.md`](../docs/download-and-run.md) for ADB install commands and the full tester verification checklist.
