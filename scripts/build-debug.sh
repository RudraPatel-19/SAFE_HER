#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [ ! -f "debug.keystore" ]; then
  echo "Generating local debug.keystore for debugConfig signing..."
  keytool -genkeypair \
    -keystore debug.keystore \
    -storepass android \
    -alias androiddebugkey \
    -keypass android \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi

if [ -x "./gradlew" ]; then
  GRADLE_CMD="./gradlew"
else
  GRADLE_CMD="gradle"
fi

echo "Building SafeHer Debug APK using $GRADLE_CMD..."
"$GRADLE_CMD" :app:assembleDebug

APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK_PATH" ]; then
  echo "Debug APK generated successfully: $APK_PATH"
else
  echo "Build finished. Check app/build/outputs/apk/debug/ for generated artifacts."
fi
