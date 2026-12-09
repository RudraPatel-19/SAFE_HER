# SafeHer — Store Privacy Disclosures & Policy Drafts

> **Notice:** These drafts accurately reflect SafeHer's current codebase behavior as of 2026-12-09. Review with legal counsel before publishing publicly on your production domain and update immediately if you add Crashlytics, analytics, push notifications, or SMS gateways.

---

## 1. Google Play Data Safety Form Draft

- **Does your app collect or share any of the required user data types?** **Yes** (collects user-provided & safety-essential data; does **not** sell data or share with third-party advertisers).
- **Is all user data collected encrypted in transit?** **Yes** (HTTPS/TLS enforced via `usesCleartextTraffic="false"` and Firebase SDK TLS).
- **Do you provide a way for users to request that their data is deleted?** **Yes** (in-app Account Deletion in Profile deletes Firebase Auth account, Firestore owner documents, and local Room/DataStore/Keystore records; also host a web deletion request link per Play policy).

| Data Category | Data Type | Collected | Shared | Purpose | Optional / Required |
|---|---|---|---|---|---|
| Personal info | Name | Yes | No | App functionality, Account management | Required for cloud account |
| Personal info | Email address | Yes | No | Account management, Authentication | Required for cloud account |
| Personal info | Phone number | Yes (optional) | No | App functionality (profile & trusted guardians) | Optional |
| Location | Precise location | Yes | User-initiated only | Emergency SOS records, live journey tracking, safe routes | Required for SOS/location features |
| User content | Community safety reports & SOS incident metadata | Yes | Community reports visible to authenticated users when marked public | App functionality, Community safety | Optional |
| Photos & Audio | Evidence Vault media | Stored encrypted locally on device (AES-256-GCM); only metadata synced if user signs in | User-initiated share intent only | App functionality (user-consented evidence capture) | Optional |
| Security credentials | 4-digit Normal & Duress PINs | **Never collected / never uploaded** (hashed strictly on-device via PBKDF2-HMAC-SHA256) | No | Device-local SOS verification | Optional |

---

## 2. Apple App Store Privacy ("Privacy Nutrition Label") Draft

- **Data Used to Track You:** None.
- **Data Linked to You (App Functionality Only):**
  - Contact Info: Name, Email Address, Phone Number (optional).
  - Location: Precise Location (When In Use — attached to SOS events, MapKit safe routes, and community reports).
  - User Content: Community safety reports, trusted guardian list, emergency incident logs.
  - Identifiers: Firebase User ID (`uid`).
- **Data Not Collected:** Advertising identifiers (IDFA), financial info, browsing history, contacts address book (guardians are manually entered by the user), 4-digit PINs (Keychain-only).

---

## 3. Privacy Policy Draft (Host at `https://<your-domain>/privacy`)

**Effective Date:** `<YYYY-MM-DD>`

SafeHer ("we", "our") builds personal safety tools for Android and iOS. We collect only the information needed to run your safety features:

1. **Account & Profile Data:** Full name, email address, and optional phone number managed via Firebase Authentication and Cloud Firestore.
2. **Trusted Emergency Contacts:** Contact names and phone numbers you manually add are stored privately under your account (`users/{uid}/guardians`) and are never readable by other users.
3. **Location Data:** Accessed only after you grant permission to record GPS coordinates on SOS alerts, navigate routes, find nearby police stations/hospitals, or run live journey check-ins.
4. **Local-Only Security Data:** Your 4-digit Normal and Duress PINs are hashed with PBKDF2-HMAC-SHA256 and stored strictly on your device (Android Keystore / iOS Keychain). They are never transmitted to Firebase. Encrypted Evidence Vault audio/media files remain encrypted locally on your device unless you explicitly share them.
5. **Bluetooth Offline Relay (`0xFE9A`):** Opt-in only. Broadcasts anonymized, HMAC-authenticated 18-byte emergency frames with no name, phone number, or email address.
6. **Data Retention & Deletion:** You can permanently delete your account and associated cloud and local records at any time from **Profile → Delete Account**, or by contacting `<support-email>`.
7. **No Data Selling or Ads:** We do not sell your personal information or serve third-party behavioral ads.

---

## 4. Terms of Use Draft (Host at `https://<your-domain>/terms`)

1. **Not a Replacement for Emergency Services:** SafeHer is a personal safety aid. It does **not** replace official emergency services (such as 112, 911, police, ambulance, or fire dispatch). Always dial official emergency numbers directly when in immediate danger.
2. **Connectivity & Delivery Limitations:** Cloud SOS logging requires an active signed-in account and internet connectivity. When offline, alerts queue locally on-device and sync only when connectivity and a valid session return. SafeHer does not guarantee that emergency contacts or third parties will receive or respond to alerts.
3. **Community Reports:** Do not submit false, defamatory, or illegal reports.
4. **User Responsibility:** Keep your device charged, permissions appropriately configured, and your emergency contacts up to date.

---

## 5. Account Deletion & Support Details

- **In-App Deletion Path:** Open SafeHer → **Profile** → **Delete Account** → Confirm. Deletes owner Firestore records (`users/{uid}`, `guardians`, `incidents`, `journeys`, `evidence`, `emergency_events`, `emergency_relay_logs`, `community_reports`), deletes the Firebase Auth account (requiring recent sign-in if session is old), and clears local Room/DataStore/Keychain data.
- **Web Deletion Request URL (Required by Google Play):** Host a simple form or contact page at `https://<your-domain>/delete-account`.
- **Support Contact Placeholder:** Replace `<support-email>` and `<https://your-domain/support>` before store submission.
