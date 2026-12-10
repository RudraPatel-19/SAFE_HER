# SafeHer — Backup, Export & Disaster Recovery Procedure

## 1. Cloud Firestore Managed Backups (PITR & Scheduled Exports)

> **Current Status:** Automated Cloud Firestore scheduled backups and Point-in-Time Recovery (PITR) are configured in Google Cloud Console (not via local client code) and must be enabled on project `gen-lang-client-0178664543` before public launch.

### Recommended Production Configuration
1. **Enable Point-in-Time Recovery (PITR)** on named database `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99` (7-day minute-granularity recovery window).
2. **Configure Daily Automated Exports** to a dedicated, private, CMEK/Google-managed encrypted GCS bucket (`gs://safeher-firestore-backups-prod`) with Object Versioning and 30-day retention lifecycle:
   ```bash
   gcloud firestore backups schedules create \
     --database="ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99" \
     --recurrence=daily \
     --retention=30d
   ```
3. **Restrict Backup Bucket IAM:** Limit restore/export permissions strictly to designated Release/SRE administrators (zero public access, zero app client access).

---

## 2. Recovery Runbook

1. **Accidental Data Corruption (Non-User-Deleted):**
   - Restore from the latest PITR timestamp or daily backup into a **staging database first** (`gcloud firestore databases restore`), verify document integrity, and selectively repair affected collections without restoring records that users intentionally deleted.
2. **Firestore / Storage Rules Rollback:**
   - Check out the last verified Git tag (`git checkout vX.Y.Z -- firestore.rules storage.rules`), run `firebase emulators:exec --only firestore "node --test scripts/firestore.test.js"`, and redeploy immediately.
3. **Offline Device Resilience:**
   - Android (`Room` v3 + `WorkManager`) and iOS (`OfflineEmergencyStore` encrypted JSON queue) retain unsynced emergency packets locally across cloud outages and flush deterministically on reconnect without duplicating incident IDs.
4. **User Deletion Respect:**
   - Never restore data for a user who exercised in-app **Delete Account & All Data**; maintain a deletion audit check during disaster recovery.
