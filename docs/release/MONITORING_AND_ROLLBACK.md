# SafeHer — Post-Release Monitoring, Crash Diagnostics & Rollback Plan

## 1. Current Telemetry & Crash Reporting Reality (Honest Baseline)

| Capability | Current Status in Codebase | Notes |
|---|---|---|
| Local Security & Startup Audit Log | **IMPLEMENTED** (`SafeHerSecurityLogger` on Android) | Redacts UIDs/tokens/PII; local ring-buffer only (does **not** upload to cloud). |
| Firebase Crashlytics (Android & iOS) | **NOT INTEGRATED** | Neither `firebase-crashlytics` (Gradle) nor `FirebaseCrashlytics` (SwiftPM) is currently added. |
| Google Play Vitals / App Store Crashes | **AVAILABLE AUTOMATICALLY** once published on Play / TestFlight | Provides crash-free user rate, ANR rate, and symbolized stack traces (upload mapping/dSYM files). |
| Firebase Console Auth & Firestore Metrics | **AVAILABLE AUTOMATICALLY** | Monitors Auth error spikes (`OPERATION_NOT_ALLOWED`, `TOO_MANY_REQUESTS`), Firestore read/write denials (`PERMISSION_DENIED`), and quota usage. |

> **Recommendation before External Beta / Public Launch:** Integrate **Firebase Crashlytics** on both Android (`com.google.firebase:firebase-crashlytics`) and iOS (`FirebaseCrashlytics`), strictly disabling PII/location/PIN custom keys so crash reports never leak user identity, coordinates, or emergency contacts.

---

## 2. Key Health Metrics & Alert Thresholds

Monitor these daily during staged rollout (10% → 25% → 50% → 100%):

| Metric | Source | Healthy Target | Halt Rollout Threshold |
|---|---|---|---|
| Crash-Free Sessions | Play Vitals / App Store Organizer / Crashlytics | `>= 99.5%` | `< 99.0%` or any repeatable startup/SOS crash |
| User-Perceived ANR Rate (Android) | Google Play Vitals | `< 0.47%` | `>= 0.47%` (Play bad-behavior threshold) |
| Auth Failure Rate (`PROVIDER_DISABLED` / `APP_CHECK`) | Firebase Console → Authentication | `< 1%` non-credential errors | Sudden spike after release |
| Firestore `PERMISSION_DENIED` Rate | Firebase Console → Firestore Usage | Near `0` for normal app flows | Any spike on legitimate owner reads/writes |
| Offline Sync Backlog / Failure Reports | Beta tester feedback & support inbox | `0` lost SOS records | Any confirmed data loss or duplicate SOS burst |

---

## 3. Staged Rollout Strategy

1. **Internal Testing (0% public):** Team + technical testers on physical Android & iOS devices (minimum 48h soak).
2. **Closed Beta:** Controlled tester cohort across multiple OEMs (Samsung, Pixel, Xiaomi/OnePlus — especially verifying Doze/background service & splash rendering) and iPhone models.
3. **Production Phase 1 — 10% Staged Rollout (48–72 hours):** Watch Play Vitals, Firebase Auth/Firestore metrics, and user reviews.
4. **Production Phase 2 — 25% → 50% → 100%:** Advance only when crash-free rate, ANR rate, and SOS/Auth flows remain green at each stage.

---

## 4. Incident Triage & Rollback Procedure

### Severity Levels
- **SEV-0 (Immediate Halt):** Startup crash/blue screen, inability to sign in or trigger SOS, accidental Duress PIN exposure, or Firestore rule blocking SOS writes.
- **SEV-1 (Hotfix within 24h):** Offline sync failure, GPS lock failure, offline map crash, or guardian CRUD failure.
- **SEV-2 (Next planned release):** Non-blocking UI glitches, copy errors, minor theme defects.

### Rollback Actions
- **Google Play Console:**
  1. Immediately click **Halt rollout** on the active staged production release so no additional users receive the broken build.
  2. Fix the root cause on a hotfix branch, increment `safeher.versionCode` strictly (Play never allows re-uploading or downgrading a lower `versionCode`), run all automated tests + physical smoke test, and ship a hotfix AAB.
- **Apple App Store / TestFlight:**
  1. Pause **Phased Release** in App Store Connect (holds further automatic updates for up to 30 days).
  2. For TestFlight, **Expire Build** immediately to block new installs.
  3. Ship an expedited-review hotfix build with incremented `CURRENT_PROJECT_VERSION`.
- **Firebase Security Rules (`firestore.rules`):**
  1. Never push untested rules directly. If a deployed ruleset causes unexpected `PERMISSION_DENIED` errors, immediately roll back to the previous verified rules version in **Firebase Console → Firestore Database → Rules → Version History**.
