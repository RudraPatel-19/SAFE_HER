# SafeHer — Release Management, Semantic Versioning & Update Policy

## 1. Semantic Versioning Strategy

Both Android (`gradle.properties`: `safeher.versionName` / `safeher.versionCode`) and iOS (`ios/project.yml`: `MARKETING_VERSION` / `CURRENT_PROJECT_VERSION`) follow strict `MAJOR.MINOR.PATCH` semantic versioning:

- `1.0.0` (Build `1`) — Initial public release candidate.
- `1.0.1` (Build `2`) — Critical SOS, security, or crash hotfix (no breaking schema changes).
- `1.1.0` (Build `3`) — Backward-compatible new features and platform updates.
- `2.0.0` (Build `N`) — Major architectural or data-model milestone (with tested forward migration).

Git tags follow `vMAJOR.MINOR.PATCH` (e.g., `v1.0.0`). Never overwrite or move a published tag (`android-release.yml` enforces tag uniqueness).

---

## 2. Update Policy (`AppVersionPolicy` in `:shared`)

Implemented in `shared/src/commonMain/kotlin/com/safeher/shared/maintenance/AppVersionPolicy.kt`:
- **`UpToDate`:** Installed version >= latest version -> silent normal operation.
- **`OptionalUpdateAvailable`:** Non-critical update -> non-blocking banner/notice only; **never** forces unnecessary updates.
- **`CriticalUpdateRequired`:** Triggered **only** when installed version is below `minSupportedVersion` or a critical security / SOS reliability fix is required.

---

## 3. Safe Data Migration & Compatibility Verification

Before shipping any update:
1. **Room Schema (Android):** Always provide explicit `Migration(old, new)` blocks — never use `fallbackToDestructiveMigration()` on user safety records or offline SOS queues.
2. **Firestore Schema:** Add new fields as optional in `firestore.rules` first so older clients continue syncing cleanly during staged rollouts.
3. **Keystore / Keychain PIN Continuity:** Never change PIN KDF parameters without preserving verification of previously hashed PIN blobs.
4. **OS Compatibility Matrix:** Verify runtime permission changes, foreground service rules, and background execution limits on every new Android API level and iOS major release before declaring support.

---

## 4. Staged Rollout & Approval Gates

- Automated CI workflows (`.github/workflows/android-release.yml`, `.github/workflows/ios-release.yml`) **never** auto-publish to Google Play or Apple App Store.
- Release flow: `Internal Testing / TestFlight` -> `Closed Beta` -> `Staged Production (5% -> 20% -> 50% -> 100%)`, halting immediately on any `sos-critical` regression or >1% crash rate.
