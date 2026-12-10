# Internal Access Control Notes

> **Visibility Warning:** Keep member lists, service account emails, and console URLs in your private IAM directory rather than public repository files.

## Principle of Least Privilege

- **GitHub Repository & Actions:** Enable branch protection on `main` (require PR reviews and passing status checks). Keep workflow `permissions: contents: read` at top level and elevate to `contents: write` only on explicit release publish jobs.
- **Google Cloud & Firebase IAM:** Restrict `Owner` / `Firebase Admin` roles to designated maintainers with hardware 2FA enforced. Use scoped deploy roles in CI rather than broad owner service accounts.
- **API Key Restrictions:**
  - Android Firebase API key: restrict to Android apps matching your exact `applicationId` and SHA-1/SHA-256 signing fingerprints.
  - iOS Firebase API key: restrict to your registered Apple Bundle ID (`<IOS_BUNDLE_ID>`).
  - Restrict GCP APIs enabled on each client key strictly to required Firebase/Identity APIs.
- **Secret Rotation Cadence:** Rotate debug/CI tokens immediately on team offboarding and audit GitHub Repository Secrets quarterly.
