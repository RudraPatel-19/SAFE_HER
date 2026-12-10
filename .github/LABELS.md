# SafeHer GitHub Issue Labels & Triage Priority

Create these repository labels in **GitHub → Issues → Labels** (or run the `gh` CLI commands below):

| Label | Color | Purpose & Triage Priority |
|---|---|---|
| `sos-critical` | `#B60205` | **P0 — Highest Priority.** Any defect affecting SOS activation, Dual PINs, offline SOS queueing, or emergency notifications. Always prioritized above cosmetic work. |
| `security` | `#D93F0B` | Auth bypass, Firestore/Storage rule gap, PII leak, or dependency vulnerability. |
| `android` | `#3DDC84` | Android (`:app` / Jetpack Compose / Credential Manager) issue. |
| `ios` | `#007AFF` | iOS (`ios/` / SwiftUI / Sign in with Apple / CoreLocation) issue. |
| `firebase` | `#FFA000` | Cloud Firestore, Auth, Storage, FCM, or `firestore.rules` issue. |
| `authentication` | `#6F42C1` | Google Sign-In, Sign in with Apple, Email/Password, session persistence, or account deletion. |
| `bug` | `#D73A4A` | Confirmed functional defect or crash. |
| `performance` | `#FBCA04` | Startup latency, memory usage, battery drain, or Firestore query cost. |
| `ui-ux` | `#B57EDC` | Layout, accessibility, dark mode, or Lavender design-token inconsistency. |
| `feature-request` | `#0E8A16` | Enhancement or roadmap proposal. |

### One-Command Label Setup (`gh` CLI)

```bash
gh label create sos-critical   --color B60205 --description "P0 SOS / emergency safety defect" --force
gh label create security       --color D93F0B --description "Security, privacy, or rules vulnerability" --force
gh label create android        --color 3DDC84 --description "Android application" --force
gh label create ios            --color 007AFF --description "iOS application" --force
gh label create firebase       --color FFA000 --description "Firebase Auth, Firestore, Storage, or FCM" --force
gh label create authentication --color 6F42C1 --description "Google, Apple, or Email authentication" --force
gh label create bug            --color D73A4A --description "Defect or unexpected behavior" --force
gh label create performance    --color FBCA04 --description "Startup, memory, battery, or query performance" --force
gh label create ui-ux          --color B57EDC --description "Visual design, accessibility, or UX" --force
gh label create feature-request --color 0E8A16 --description "New feature proposal" --force
```
