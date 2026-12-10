# Internal Deployment Procedures

> **Visibility Warning:** Never place signing passwords, keystore base64 strings, `.p8` keys, or service-account JSONs in repository docs or workflow logs.

## Required CI/CD GitHub Secrets (Store in Repository Settings Only)

- **Android Release:** `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`upload`), `ANDROID_KEY_PASSWORD`, `GOOGLE_SERVICES_JSON_B64`
- **iOS Release:** `GOOGLE_SERVICE_INFO_PLIST_B64`, `APPLE_DEVELOPMENT_TEAM`

## Release Checklist

1. Confirm `security-scan.yml`, `android-build.yml`, and `ios-build.yml` are green on `main`.
2. Bump `safeher.versionCode` / `safeher.versionName` (Android) and `MARKETING_VERSION` / `CURRENT_PROJECT_VERSION` (iOS).
3. Dispatch **Android Signed Production Release** (`android-release.yml`) with verified R8 minification (`isMinifyEnabled = true`) and signature checks (`apksigner` + `jarsigner`).
4. Dispatch **iOS Release Archive & Validation** (`ios-release.yml`) on macOS (`SafeHerRelease.entitlements` with `aps-environment = production`).
5. Update `releases/android/latest.json` and `releases/ios/latest.json` with verified HTTPS URLs and SHA-256 checksums, then run `node --test scripts/testing/download-portal.test.js`.
