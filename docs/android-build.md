# SafeHer Android Build, Dependencies & Linux Mint Setup Guide

All versions below are extracted directly from `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, and `app/build.gradle.kts` (zero guessed versions).

---

## 1. Verified Android Toolchain & Dependencies

### Core Build Configuration
| Setting | Verified Value | Source File |
|---|---|---|
| Application ID | `com.aistudio.safeher.vxqrmk` | `app/build.gradle.kts` |
| Namespace | `com.example` | `app/build.gradle.kts` |
| Version Name / Code | `1.0` / `1` | `app/build.gradle.kts` |
| Compile SDK | `36` (`minorApiLevel = 1`) | `app/build.gradle.kts` |
| Min SDK | `24` (Android 7.0) | `app/build.gradle.kts` |
| Target SDK | `36` | `app/build.gradle.kts` |
| JDK (Runtime / Gradle) | **JDK 21** (verified on OpenJDK Temurin `21.0.13.1`) | CI & build container |
| Java Bytecode Target | `JavaVersion.VERSION_11` (`sourceCompatibility` / `targetCompatibility`) | `app/build.gradle.kts` |
| Gradle Wrapper | `9.3.1` (`gradle-9.3.1-bin.zip`) | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin (AGP) | `9.1.1` | `gradle/libs.versions.toml` |
| Kotlin / Compose Compiler Plugin | `2.4.21` | `gradle/libs.versions.toml` |
| KSP (`com.google.devtools.ksp`) | `2.3.14` | `gradle/libs.versions.toml` |
| Google Services Plugin | `4.5.0` | `gradle/libs.versions.toml` |
| Secrets Gradle Plugin | `2.0.1` | `gradle/libs.versions.toml` |

### Active Runtime Libraries (`app/build.gradle.kts`)
| Category | Library | Version |
|---|---|---|
| Jetpack Compose | `androidx.compose:compose-bom` (`ui`, `ui-graphics`, `ui-tooling-preview`, `material3`, `material-icons-core`, `material-icons-extended`) | `2024.09.00` |
| Activity & Core | `androidx.activity:activity-compose` / `androidx.core:core-ktx` | `1.10.1` / `1.18.0` |
| Lifecycle | `lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose` | `2.8.7` |
| Coroutines | `kotlinx-coroutines-core`, `kotlinx-coroutines-android` | `1.10.2` |
| Local Persistence | `androidx.room:room-runtime`, `room-ktx`, `room-compiler` (KSP) | `2.7.0` |
| Preferences | `androidx.datastore:datastore-preferences` | `1.1.7` |
| Firebase | `com.google.firebase:firebase-bom` (`firebase-auth`, `firebase-firestore`, `firebase-ai`, `firebase-appcheck-recaptcha`, `firebase-appcheck-debug`) | `35.1.0` |
| Location | `com.google.android.gms:play-services-location` | `21.3.0` |
| Image Loading | `io.coil-kt:coil-compose` | `2.7.0` |
| Unit Testing | `junit` (`4.13.2`), `kotlinx-coroutines-test` (`1.10.2`), `robolectric` (`4.16.1`), `androidx.test:core` (`1.6.1`), `androidx.test.ext:junit` (`1.3.0`) | `gradle/libs.versions.toml` |

---

## 2. Linux Mint Development Environment Setup

> **Important:** Linux Mint can build, test, and emulate the **Android** application and run **Firebase Firestore Emulator** rules tests. **Xcode and iOS builds CANNOT run natively on Linux**—iOS requires macOS with Xcode.

### Step 1 — Install Git, OpenJDK 21, and ADB
```bash
sudo apt update
sudo apt install -y git openjdk-21-jdk android-tools-adb unzip curl
java -version
git --version
adb --version
```

### Step 2 — Install Node.js (Optional — Required Only for Firestore Security Rules Tests)
Only needed if you want to run `scripts/firestore.test.js` and the Firebase Emulator CLI:
```bash
sudo apt install -y nodejs npm
node -v
npm -v
```

### Step 3 — Install Android Studio & Android SDK
1. Download **Android Studio** for Linux from [https://developer.android.com/studio](https://developer.android.com/studio).
2. Extract to `/opt/android-studio` and launch `/opt/android-studio/bin/studio.sh`.
3. In **SDK Manager**, install:
   - **Android SDK Platform 36**
   - **Android SDK Build-Tools** (latest 36.x)
   - **Android SDK Platform-Tools**
   - **Android Emulator** + a system image (API 34–36, x86_64)

### Step 4 — Configure Environment Variables (`~/.bashrc` or `~/.zshrc`)
```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export PATH=$PATH:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin
```
Reload your shell:
```bash
source ~/.bashrc
```

### Step 5 — Set Up an Android Emulator (AVD)
1. Open **Android Studio → Device Manager → Create Virtual Device**.
2. Select a Pixel profile with a **Google Play / Google APIs** API 34+ system image.
3. Verify KVM hardware acceleration is enabled (`egrep -c '(vmx|svm)' /proc/cpuinfo` should be > 0; add your user to `kvm` group with `sudo usermod -aG kvm $USER` and log out/in).

### Step 6 — Verify Gradle Build
```bash
# If using the reorganized GitHub monorepo layout:
cd android
# (Inside AI Studio workspace, run from repository root)

chmod +x ./gradlew
./gradlew --version
./gradlew :app:assembleDebug
```

---

## 3. Firebase Configuration (Android)

1. Download `google-services.json` for `com.aistudio.safeher.vxqrmk` from your existing SafeHer Firebase project.
2. Place it at `app/google-services.json` (or `android/app/google-services.json` after running `scripts/reorganize-for-github.sh`).
3. Confirm `google-services.json` is ignored by `.gitignore` and never committed. Template: `app/google-services.json.example`.

---

## 4. Building Debug vs Release APKs

### Debug APK (Development & QA Testing)
```bash
./gradlew :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk` (or `android/app/build/outputs/apk/debug/app-debug.apk`).

### Release APK (Requires Private Upload Keystore via Environment Variables)
Never commit `.jks`/`.keystore` files or passwords. Provide them strictly via environment variables or CI secrets:
```bash
export KEYSTORE_PATH="/secure/path/my-upload-key.jks"
export STORE_PASSWORD="<your-store-password>"
export KEY_PASSWORD="<your-key-password>"
./gradlew :app:assembleRelease
```
