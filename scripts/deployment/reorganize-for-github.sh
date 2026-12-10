#!/usr/bin/env bash
# Run this script ONLY on your local GitHub clone (NOT inside AI Studio)
# to finish moving AI Studio root-required files into the Phase 19 monorepo layout:
#   android/, ios/, firebase/, shared/, docs/, scripts/, releases/, config/, .github/
set -euo pipefail

mkdir -p android firebase/config/environment firebase/firestore firebase/storage config/project

# 1. Move Android Gradle project & module into android/
[ -d app ] && git mv app android/app
[ -d gradle ] && git mv gradle android/gradle
[ -f gradlew ] && git mv gradlew android/gradlew
[ -f gradlew.bat ] && git mv gradlew.bat android/gradlew.bat
[ -f build.gradle.kts ] && git mv build.gradle.kts android/build.gradle.kts
[ -f settings.gradle.kts ] && git mv settings.gradle.kts android/settings.gradle.kts
[ -f gradle.properties ] && git mv gradle.properties android/gradle.properties
[ -f .env.example ] && git mv .env.example firebase/config/environment/.env.example

chmod +x android/gradlew

# Update android/settings.gradle.kts to point :shared back to ../shared
if [ -f android/settings.gradle.kts ]; then
  python3 - <<'PY'
from pathlib import Path
p = Path("android/settings.gradle.kts")
text = p.read_text(encoding="utf-8")
if 'project(":shared").projectDir' not in text:
    text += '\nproject(":shared").projectDir = file("../shared")\n'
    p.write_text(text, encoding="utf-8")
PY
fi

# 2. Move AI Studio root Firebase files into firebase/config and firebase/firestore
[ -f firebase.json ] && git mv firebase.json firebase/config/firebase.json
[ -f firebase-blueprint.json ] && git mv firebase-blueprint.json firebase/config/firebase-blueprint.json
[ -f firestore.rules ] && git mv firestore.rules firebase/firestore/firestore.rules
[ -f storage.rules ] && git mv storage.rules firebase/storage/storage.rules

# Update paths inside firebase/config/firebase.json
if [ -f firebase/config/firebase.json ]; then
  python3 - <<'PY'
import json
path = "firebase/config/firebase.json"
with open(path, "r", encoding="utf-8") as f:
    data = json.load(f)
if isinstance(data.get("firestore"), list) and data["firestore"]:
    data["firestore"][0]["rules"] = "../firestore/firestore.rules"
    data["firestore"][0]["indexes"] = "../firestore/firestore.indexes.json"
if isinstance(data.get("storage"), dict):
    data["storage"]["rules"] = "../storage/storage.rules"
if isinstance(data.get("functions"), list) and data["functions"]:
    data["functions"][0]["source"] = "../functions"
with open(path, "w", encoding="utf-8") as f:
    json.dump(data, f, indent=2)
    f.write("\n")
PY
fi

# 3. Move AI Studio project metadata into config/project/
[ -f metadata.json ] && git mv metadata.json config/project/metadata.json

# 4. Ensure sensitive or local-only files are NEVER tracked in Git
git rm --cached --ignore-unmatch \
  android/app/google-services.json \
  app/google-services.json \
  ios/SafeHer/Resources/GoogleService-Info.plist \
  debug.keystore \
  debug.keystore.base64 \
  android/debug.keystore \
  android/debug.keystore.base64 || true

echo "Phase 19 GitHub monorepo reorganization complete."
echo "Next steps:"
echo "  1. git status"
echo "  2. (cd android && ./gradlew :shared:jvmTest :app:testDebugUnitTest :app:assembleDebug)"
echo "  3. On macOS: (cd ios && xcodegen generate && open SafeHer.xcodeproj)"
