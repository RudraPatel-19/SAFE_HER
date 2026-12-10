# Internal Maintenance Procedures

> **Visibility Warning:** Keep actual monitoring dashboards, alert webhooks, and backup bucket names outside version control when the repository is public.

## Routine Schedules

- **Weekly (Automated via `.github/dependabot.yml`):** Review and merge Dependabot security PRs for Gradle, Cloud Functions npm packages, and GitHub Actions after unit tests pass.
- **Weekly (Backend Check):** Verify `expireStaleLocationShares` scheduled Cloud Function health in Cloud Logging (`<FIREBASE_PROJECT_ID>`), checking zero PII/UID leakage in logs.
- **Monthly:** Run `npm audit` inside `firebase/functions/`, verify Firebase App Check enforcement metrics, and test Firestore Point-in-Time Recovery (PITR) / export drills on `<FIRESTORE_DATABASE_ID>` into a secure bucket (`<BACKUP_BUCKET_URI>`).
- **Pre-Release:** Verify R8 mapping archives (`mapping.txt`) are retained safely per release build without committing build outputs to Git.
