# SafeHer Documentation

SafeHer documentation is organized into **public** developer/user guides and **internal** maintainer/operational templates.

> **Important Security Notice:** If this repository is hosted publicly on GitHub, every tracked file inside `docs/internal/` is also publicly readable. Never store real secrets, credentials, project IDs, API keys, or private operational details in any tracked file.

## Public Documentation (`docs/public/`)

- [`public/project-overview.md`](public/project-overview.md) — SafeHer mission and high-level capabilities
- [`public/installation.md`](public/installation.md) — End-user and local development environment setup
- [`public/android-development.md`](public/android-development.md) — Android (Kotlin + Jetpack Compose) build & testing guide
- [`public/ios-development.md`](public/ios-development.md) — iOS (Swift + SwiftUI) build & testing guide
- [`public/contribution-guidelines.md`](public/contribution-guidelines.md) — Contribution & code security expectations
- [`public/privacy-overview.md`](public/privacy-overview.md) — Public summary of user data handling & deletion
- [`public/security-contact.md`](public/security-contact.md) — Responsible vulnerability disclosure instructions

## Internal Operational Documentation (`docs/internal/`)

- [`internal/security-audit.md`](internal/security-audit.md) — Security audit checklist & controls summary
- [`internal/architecture-notes.md`](internal/architecture-notes.md) — Cross-platform architecture & trust boundaries
- [`internal/backend-operations.md`](internal/backend-operations.md) — Firebase rules, indexes & Cloud Functions operations
- [`internal/deployment-procedures.md`](internal/deployment-procedures.md) — Signed Android/iOS & backend release checklists
- [`internal/incident-response.md`](internal/incident-response.md) — Security & operational incident response workflow
- [`internal/access-control-notes.md`](internal/access-control-notes.md) — Least-privilege IAM, GitHub Secrets & key rotation rules
- [`internal/maintenance-procedures.md`](internal/maintenance-procedures.md) — Dependency updates, backups & monitoring procedures
