# Installation Guide

This guide walks through setting up **SafeHer** on a local workstation from scratch.

## 1. Prerequisites

Install the following tools before opening the project:

- **Android Studio**: Ladybug, Meerkat, or newer (with Android SDK Command-Line Tools enabled)
- **JDK**: **JDK 17 or JDK 21** (Gradle 9.3.1 + AGP 9.1.1 require JDK 17+ at build time; compiled bytecode targets Java 11)
- **Android SDK Platform**: API **36** (minor API level 1) + Build-Tools matching API 36
- **Git**: 2.30+
- **Firebase Account** (optional for offline-only testing, required for Auth, Firestore sync, and Gemini AI Assistant)

## 2. Clone the Repository

```bash
git clone https://github.com/<your-org>/SafeHer.git
cd SafeHer
```

## 3. Configure Environment & Secrets

1. Copy `.env.example` to `.env` only if you need local debug tokens (for example, `FIREBASE_APPCHECK_DEBUG_TOKEN`):
   ```bash
   cp .env.example .env
   ```
   Never commit `.env` to version control (it is already ignored in `.gitignore`).
2. Configure `app/google-services.json` by following [FIREBASE_SETUP.md](FIREBASE_SETUP.md). For quick local compilation without connecting your own Firebase project, you can copy `app/google-services.json.example` to `app/google-services.json` (cloud features will remain disabled until linked to a real project).

## 4. Prepare the Debug Keystore

`app/build.gradle.kts` signs debug APKs with `${rootDir}/debug.keystore` using alias `androiddebugkey` and password `android`. If `debug.keystore` does not exist in the repository root, generate it once:

```bash
keytool -genkeypair \
  -keystore debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

> **Security**: `debug.keystore` is excluded in `.gitignore`. Never commit your own signing keystores or reuse a debug keystore for release builds.

## 5. Open & Sync in Android Studio

1. Launch Android Studio → **Open** → select the `SafeHer` root directory.
2. Open **Settings → Build, Execution, Deployment → Build Tools → Gradle** and verify **Gradle JDK** is set to **JDK 17** or **JDK 21**.
3. Open **Tools → SDK Manager** and install **Android SDK Platform 36** if prompted.
4. Click **Sync Project with Gradle Files**.

## 6. Run on an Emulator or Device

1. Create an Android Virtual Device (AVD) running **Android 7.0 (API 24)** through **Android 16 (API 36)** with Google Play Services enabled (recommended for FusedLocationProvider and Firebase).
2. Or connect a physical Android device with **USB Debugging** enabled.
3. Select the `app` run configuration and click **Run** (`Shift+F10`), or install from terminal:
   ```bash
   chmod +x ./gradlew
   ./gradlew :app:installDebug
   ```

> **Windows users**: Because the repository includes the POSIX `./gradlew` script without `gradlew.bat`, run builds through Android Studio, WSL2, or a local Gradle 9.3.1 installation (`gradle :app:installDebug`).
