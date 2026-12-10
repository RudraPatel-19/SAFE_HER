# SafeHer — Emergency & Production Incident Response Procedure

## 1. Severity Classification & Response SLAs

| Severity | Examples | Target Ack | Target Mitigation / Hotfix |
|---|---|---|---|
| **SEV-1 (`sos-critical`)** | SOS fails to record locally or in Firestore; wrong PIN cancels active SOS; Duress PIN exposes alert UI; Firestore security rule data leak; total Auth outage | **< 15 min** | **Immediate hotfix (`X.Y.(Z+1)`), halt store rollout** |
| **SEV-2 (High)** | Google/Apple Sign-In regression on an OS version; live location sharing broken; crash rate > 1% of sessions; FCM alert delivery failing | **< 1 hour** | **Same-day fix & staged expedited review** |
| **SEV-3 (Medium)** | Map geocoding/Overpass timeout; non-SOS screen crash with workaround; offline map download stall | **< 24 hours** | **Next scheduled patch release** |
| **SEV-4 (Low)** | Minor visual alignment, translation typo, non-blocking UI polish | **< 3 business days** | **Backlog / next minor release** |

---

## 2. SEV-1 (`sos-critical`) Playbook

1. **Confirm & Contain (0–15 min):**
   - Reproduce using a test account (never inspect unrelated real user private data).
   - If a staged rollout is in progress on Google Play or App Store, **immediately halt rollout**.
   - If a Firestore rule regression caused an unauthorized access window, deploy the last known good `firestore.rules` immediately after verifying with `firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"`.
2. **Isolate Root Cause (15–60 min):**
   - Inspect scrubbed telemetry by `SosLifecycleStage` (1 through 6) to determine whether failure is client-side (Android/iOS), Firebase Auth/Firestore, or push provider (FCM/APNs).
   - Verify offline fallback (`Room` / encrypted iOS queue) still records emergencies even when cloud sync fails.
3. **Patch, Verify & Release Hotfix:**
   - Create `hotfix/vX.Y.Z` from the current production release tag.
   - Add a regression test in `:shared`, `:app` (`Phase10AuthenticationTest` / `SafeHerQaSuiteTest`), `ios/SafeHerTests/`, and/or `scripts/testing/firestore.test.js`.
   - Run full CI + physical-device SOS verification before submitting an expedited patch release (`versionCode` strictly incremented).
   - Never force-delete user records to "fix" corrupted sync state.
4. **Post-Incident Review (Within 48 Hours):**
   - Document timeline, root cause, user impact, and permanent guardrail tests in a GitHub Issue labeled `sos-critical`.
   - If user safety or privacy was impacted, issue transparent user guidance through support channels and release notes.
