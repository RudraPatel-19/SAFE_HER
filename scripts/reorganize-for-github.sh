#!/usr/bin/env bash
# Run this script ONLY on your local GitHub clone (NOT inside AI Studio)
# to reorganize SafeHer into the exact GitHub monorepo structure:
#   android/, ios/, firebase/, docs/, apk/, scripts/, .github/workflows/, .gitignore, README.md
set -euo pipefail

mkdir -p android firebase

# 1. Move Android + KMP Gradle project together into android/
[ -d app ] && git mv app android/app
[ -d shared ] && git mv shared android/shared
[ -d gradle ] && git mv gradle android/gradle
[ -f gradlew ] && git mv gradlew android/gradlew
[ -f gradlew.bat ] && git mv gradlew.bat android/gradlew.bat
[ -f build.gradle.kts ] && git mv build.gradle.kts android/build.gradle.kts
[ -f settings.gradle.kts ] && git mv settings.gradle.kts android/settings.gradle.kts
[ -f gradle.properties ] && git mv gradle.properties android/gradle.properties
[ -f .env.example ] && git mv .env.example android/.env.example

# Keep Gradle wrapper executable
chmod +x android/gradlew

# 2. Move shared Firebase configuration into firebase/
[ -f firebase.json ] && git mv firebase.json firebase/firebase.json
[ -f firestore.rules ] && git mv firestore.rules firebase/firestore.rules
[ -f firebase-blueprint.json ] && git mv firebase-blueprint.json firebase/firebase-blueprint.json

# Wire firebase/firestore.indexes.json into firebase/firebase.json if present
if [ -f firebase/firebase.json ] && [ -f firebase/firestore.indexes.json ]; then
  python3 - <<'PY'
import json
path = "firebase/firebase.json"
with open(path, "r", encoding="utf-8") as f:
    data = json.load(f)
if isinstance(data.get("firestore"), list) and data["firestore"]:
    data["firestore"][0]["indexes"] = "firestore.indexes.json"
with open(path, "w", encoding="utf-8") as f:
    json.dump(data, f, indent=2)
    f.write("\n")
PY
fi

# 3. Ensure sensitive / local-only files are NEVER tracked in Git
git rm --cached --ignore-unmatch \
  android/app/google-services.json \
  app/google-services.json \
  ios/SafeHer/Resources/GoogleService-Info.plist \
  debug.keystore \
  debug.keystore.base64 \
  android/debug.keystore \
  android/debug.keystore.base64 \
  metadata.json || true

echo "Monorepo reorganization complete."
echo "Next steps:"
echo "  1. Verify status: git status"
echo "  2. Test Android locally: (cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug)"
echo "  3. On macOS, generate & test iOS: (cd ios && xcodegen generate && open SafeHer.xcodeproj)"
echo "  4. Note: .github/workflows/android-build.yml auto-detects android/settings.gradle.kts automatically."
