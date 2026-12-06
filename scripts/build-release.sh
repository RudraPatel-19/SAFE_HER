#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

: "${KEYSTORE_PATH:?Set KEYSTORE_PATH to your release upload keystore (.jks) path}"
: "${STORE_PASSWORD:?Set STORE_PASSWORD in your environment}"
: "${KEY_PASSWORD:?Set KEY_PASSWORD in your environment}"

if [ ! -f "$KEYSTORE_PATH" ]; then
  echo "Error: Release keystore not found at KEYSTORE_PATH=$KEYSTORE_PATH" >&2
  exit 1
fi

if [ -x "./gradlew" ]; then
  GRADLE_CMD="./gradlew"
else
  GRADLE_CMD="gradle"
fi

TARGET="${1:-apk}"
if [ "$TARGET" = "aab" ] || [ "$TARGET" = "bundle" ]; then
  echo "Building SafeHer signed Release App Bundle (AAB)..."
  "$GRADLE_CMD" :app:bundleRelease
  echo "Output directory: app/build/outputs/bundle/release/"
else
  echo "Building SafeHer signed Release APK..."
  "$GRADLE_CMD" :app:assembleRelease
  echo "Output directory: app/build/outputs/apk/release/"
fi
