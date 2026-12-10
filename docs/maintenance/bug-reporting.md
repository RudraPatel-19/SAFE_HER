# SafeHer — Bug Reporting, User Feedback & Issue Triage Guide

## 1. Two-Channel Feedback & Bug Intake

1. **In-App User Feedback System (End Users — Android & iOS):**
   - Accessible from **Profile → Send Feedback & Report a Bug** on both platforms (`FeedbackSupportScreen.kt` on Android, `FeedbackAndSupportFormView` on iOS).
   - Supports: **General Feedback**, **Report a Bug**, **Suggest a Feature**, optional **1–5 Star Rating**, and **Support / Version Info**.
   - Required categories (enforced by `FeedbackValidator` and `firestore.rules`):
     - `UI_UX` (`UI/UX issue`)
     - `LOGIN` (`Login issue`)
     - `SOS` (`SOS issue`)
     - `LOCATION` (`Location issue`)
     - `NOTIFICATION` (`Notification issue`)
     - `PERFORMANCE` (`Performance issue`)
     - `OTHER` (`Other`)
   - Stored privately under `users/{uid}/feedback/{feedbackId}` (owner-only read/create/delete, immutable after creation, no unnecessary personal information collected).

2. **GitHub Issues (Engineering, QA & Beta Testers):**
   - Standard bug template: `.github/ISSUE_TEMPLATE/bug_report.md`
   - High-priority SOS defect template: `.github/ISSUE_TEMPLATE/sos_critical_incident.md`
   - Feature request template: `.github/ISSUE_TEMPLATE/feature_request.md`
   - Canonical labels (`/.github/LABELS.md`): `android`, `ios`, `firebase`, `authentication`, `sos-critical`, `ui-ux`, `performance`, `security`, `bug`, `feature-request`.

---

## 2. Mandatory Triage & Prioritization Rules

1. Any feedback or issue categorized as **SOS (`sos-critical`)** or **Security (`security`)** is triaged **first**, ahead of all cosmetic or feature work.
2. Every accepted bug issue must record:
   - Issue title, clear description, Platform (`Android` / `iOS` / `Firebase`), Application version (`X.Y.Z` + build number), Steps to reproduce, Expected result, Actual result, Severity, and **PII-redacted** screenshots/logs.
3. Never copy raw user emails, phone numbers, GPS coordinates, or tokens from Firebase into public GitHub Issues.
