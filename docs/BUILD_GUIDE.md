# Build & Release Guide

## Build Configuration Summary

| Setting | Value (`app/build.gradle.kts`) |
|---|---|
| `applicationId` | `com.aistudio.safeher.vxqrmk` |
| `namespace` | `com.example` |
| `compileSdk` | `36` (minorApiLevel `1`) |
| `targetSdk` | `36` |
| `minSdk` | `24` (Android 7.0) |
| `versionCode` / `versionName` | `1` / `"1.0"` |
| `Gradle` / `AGP` / `Kotlin` | `9.3.1` / `9.1.1` / `2.4.21` |
| `compileOptions` | Java 11 bytecode (build runtime requires JDK 17+) |

---

## 1. Debug APK Build

### Using Helper Script (Recommended)
```bash
chmod +x scripts/build-debug.sh
./scripts/build-debug.sh
```
The script automatically creates a local `debug.keystore` if missing and runs `:app:assembleDebug`.

### Using Gradle Directly
```bash
./gradlew :app:assembleDebug
```

**Output Artifact**:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Install on Connected Emulator or Device
```bash
./gradlew :app:installDebug
```

---

## 2. Signed Release APK / App Bundle (AAB)

Release signing in `app/build.gradle.kts` reads credentials exclusively from environment variables so secrets are never stored in the repository:

| Environment Variable | Purpose |
|---|---|
| `KEYSTORE_PATH` | Absolute path to your `.jks` upload keystore (defaults to `${rootDir}/my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for key alias `upload` |

### Generate a Release Upload Keystore (First Time Only)
Store the resulting `.jks` file **outside** the repository:
```bash
keytool -genkeypair -v \
  -keystore ~/keys/safeher-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```

### Build Signed Release APK or AAB
```bash
export KEYSTORE_PATH=~/keys/safeher-upload.jks
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"

# Signed Release APK
./scripts/build-release.sh apk
# Output: app/build/outputs/apk/release/app-release.apk

# Signed Release Android App Bundle (for Google Play)
./scripts/build-release.sh aab
# Output: app/build/outputs/bundle/release/app-release.aab
```

### Production Hardening Checklist Before Play Store Release
1. Enable R8 code shrinking and resource shrinking in `app/build.gradle.kts` (`isMinifyEnabled = true`, `isShrinkResources = true`) and verify `app/proguard-rules.pro` keeps Firestore data classes and Room entities.
2. Switch Firebase App Check from Debug provider to Play Integrity in release builds.
3. Restrict the Android API key in Google Cloud Console to your release SHA-1 fingerprint and package name.
4. Increment `versionCode` and `versionName` in `app/build.gradle.kts`.

---

## 3. Continuous Integration (GitHub Actions)

`.github/workflows/android-build.yml` runs automatically on pushes and pull requests to `main` and `develop`:
1. Sets up JDK 21 (Temurin), Android SDK, and Gradle caching.
2. Generates an ephemeral CI `debug.keystore` via `keytool`.
3. Uses `secrets.GOOGLE_SERVICES_JSON_B64` if configured (or falls back to `app/google-services.json.example` for compile verification) without printing secret values.
4. Executes the 4 pure-JVM unit test suites.
5. Builds `:app:assembleDebug` and uploads `app/build/outputs/apk/debug/*.apk` as a workflow artifact.
