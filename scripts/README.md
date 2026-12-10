# SafeHer Automation & Maintenance Scripts

- `scripts/build/`
  - `build-debug.sh` — Builds `:app:assembleDebug` (automatically detects `android/` or root Gradle layout).
  - `build-release.sh` — Builds signed Release `.apk` or `.aab` using external keystore environment variables.
  - `clean-project.sh` — Runs `./gradlew clean`.
- `scripts/testing/`
  - `firestore.test.js` — Node test suite against the Firebase Firestore Emulator (`firestore.rules`).
  - `download-portal.test.js` — Security and routing tests for `docs/download/` and `releases/*/latest.json`.
- `scripts/deployment/`
  - `reorganize-for-github.sh` — Finalizes moving AI Studio root-required files (`app/`, `gradle/`, `firebase.json`, `firestore.rules`, `metadata.json`) into `android/`, `firebase/`, and `config/` on a local GitHub clone.
