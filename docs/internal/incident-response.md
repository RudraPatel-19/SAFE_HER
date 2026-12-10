# Internal Incident Response Runbook

> **Visibility Warning:** Store live incident tickets, attacker IoCs, and user support logs in your private incident tracker — never commit them to a public GitHub repo.

## Severity Tiers

- **SEV-1 (Critical):** Suspected credential/signing key exposure, Firestore/Storage unauthorized read/write, or SOS delivery outage.
- **SEV-2 (High):** Authentication regression, Cloud Functions fan-out failures, or critical client crash.
- **SEV-3 (Medium/Low):** Non-blocking UI defects or dependency advisories without active exploit.

## Immediate Containment Playbook

1. **Key / Credential Exposure:** Revoke/rotate the exposed key immediately in Google Cloud Console, Firebase Console, Apple Developer Portal, or GitHub Secrets; restrict API keys by package/bundle ID and SHA-1/SHA-256 fingerprint.
2. **Backend Rule Regression:** Validate a fix against `scripts/testing/firestore.test.js` and deploy updated `firestore.rules` / `firebase/storage/storage.rules` immediately.
3. **History Scrubbing (If Secret Committed to GitHub):** Rotate credentials first (mandatory), then scrub history from all branches/tags using `git filter-repo` or BFG Repo-Cleaner and notify collaborators before force-pushing.
4. **Post-Incident Review:** Document root cause, affected versions, and regression test additions privately before closing.
