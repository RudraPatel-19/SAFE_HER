# SafeHer

**SafeHer** is a cross-platform personal safety application for **Android** and **iOS** designed to support SOS activation, trusted guardian location sharing, interactive safety routing, and offline-resilient protection.

---

## Core Capabilities

- **Cross-Platform Accounts:** Native Google Sign-In on Android, Sign in with Apple on iOS, and Email/Password authentication.
- **Emergency SOS & Dual PINs:** Cancelable SOS workflow with live GPS capture and device-local Normal & Duress PINs.
- **Interactive Safety Maps:** Real street map rendering, safety point discovery, community incident reporting, and safe route comparison.
- **Offline Resilience:** Local emergency queueing and optional peer-to-peer Bluetooth Low Energy emergency relay when mobile connectivity is unavailable.
- **Multilingual UI:** English, Hindi, and Gujarati support across Android and iOS.

---

## Repository Layout

```text
SAFEHER/
├── app/                 # Native Android application (Kotlin + Jetpack Compose)
├── ios/                 # Native iOS application (Swift + SwiftUI + XcodeGen)
├── shared/              # Kotlin Multiplatform shared domain logic & design tokens
├── firebase/            # Cloud Functions v2, Storage rules & Firestore indexes
├── docs/
│   ├── public/          # Public project, setup, privacy & security contact docs
│   ├── internal/        # Maintainer/operator documentation templates (placeholders only)
│   └── download/        # Static device-detecting download portal
├── releases/            # Signed release metadata manifests
├── scripts/             # Build, test & verification helper scripts
└── .github/             # CI/CD workflows, issue templates & SECURITY.md
```

---

## Getting Started

- Public overview & setup guide: [`docs/public/installation.md`](docs/public/installation.md)
- Android development guide: [`docs/public/android-development.md`](docs/public/android-development.md)
- iOS development guide: [`docs/public/ios-development.md`](docs/public/ios-development.md)
- Privacy overview: [`docs/public/privacy-overview.md`](docs/public/privacy-overview.md)
- Vulnerability reporting: [`.github/SECURITY.md`](.github/SECURITY.md) · [`docs/public/security-contact.md`](docs/public/security-contact.md)

---

## License

Licensed under the terms in [`LICENSE`](LICENSE).
