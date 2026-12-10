# SafeHer — Google Play & Apple App Store Listing Assets (v1.0.0)

> **Policy & Honesty Guardrails:** Title is 7 characters (`<= 30`), free of emojis/ALL CAPS/buzzwords. Descriptions strictly reflect verified capabilities — **no** guarantee of police/911 dispatch, **no** guarantee of uninterrupted offline delivery, and **no** advertising of peer-to-peer BLE emergency relay as production-verified until physical two-device field QA confirms it.

---

## 1. Core Store Identity

- **App Name (Android & iOS):** `SafeHer` (7 characters)
- **Apple App Store Subtitle (<= 30 chars):** `Personal Safety & SOS Companion` (31 chars — use `Personal Safety & SOS Alerts`, 28 chars)
- **Google Play Short Description (<= 80 chars):** `Quick SOS alerts, trusted contacts, live location sharing, and safe routes.` (75 chars)
- **Primary Category Recommendation:**
  - Google Play: **Lifestyle** (or **Maps & Navigation** depending on regional store taxonomy)
  - Apple App Store: **Lifestyle** (Secondary: **Utilities**)
- **Content / Age Rating:** Teen / 12+ (contains safety incident reports and emergency helpline information; zero gambling, ads, or user-to-user uncontrolled media streams).

---

## 2. Full Store Description (Accurate & Compliant)

> **SafeHer** is a personal safety companion designed to help you stay connected with people you trust during commutes, solo travel, and everyday routines.
>
> **Key Features**
> - **Cancelable Emergency SOS:** Start an SOS alert with a short countdown to prevent accidental triggers. Captures your live GPS location when permission is granted, saves an incident record to your account, and queues alerts locally when offline so they sync when connectivity returns.
> - **4-Digit Normal & Duress PINs:** Protect SOS cancellation with device-local PIN verification. Entering an incorrect PIN never silently stops an active emergency.
> - **Trusted Emergency Contacts:** Save up to 5 private emergency contacts under your account.
> - **Time-Bounded Live Location Sharing:** Share your live GPS location for a chosen duration (15 minutes to 8 hours) with verified recipients you select, and revoke access at any time.
> - **Interactive Safety Map & Safe Routes:** View your live location, search nearby police stations, hospitals, and pharmacies, calculate walking routes, and check community-submitted safety reports.
> - **Encrypted Evidence Vault & Offline Maps:** Save local safety notes/media encrypted on-device and download map tiles for offline reference.
> - **In-App Privacy Control & Account Deletion:** Manage permissions, review privacy settings, submit feedback, or permanently delete your account and cloud data directly in the app.
>
> **Important Safety Notice**
> SafeHer is a personal safety companion and does **not** automatically call or dispatch police, ambulance, or government emergency services. Cloud alerts and live location sharing require internet connectivity and enabled device permissions. In immediate danger, always dial your local emergency number (such as 112 or 911).

---

## 3. Keywords (Apple App Store — <= 100 chars)

`personal safety,sos alert,emergency contacts,live location,safe routes,women safety,check-in` (92 chars)

---

## 4. Privacy Summary (Store Listing Blurb)

SafeHer collects only the account details, emergency contacts, safety reports, and opt-in location data needed to operate core safety features. SafeHer does **not** track you across third-party apps or sell your personal data. 4-digit SOS PINs are stored only on your device using salted PBKDF2 hashing and are never uploaded to Firebase. You can permanently delete your account and associated cloud data from Profile at any time.

*(Replace with published legal URLs before submission — legal counsel review required prior to claiming regulatory compliance.)*

---

## 5. Support & Legal Placeholders (Replace Before Store Submission)

- **Support Email:** `support@safeher.app` *(placeholder — replace with monitored production inbox)*
- **Support URL:** `https://safeher.app/support` *(placeholder — host live page before submission)*
- **Privacy Policy URL:** `https://safeher.app/privacy` *(placeholder — host live page matching `docs/release/STORE_PRIVACY_DISCLOSURES.md`)*
- **Terms & Conditions URL:** `https://safeher.app/terms` *(placeholder)*
- **Account Deletion Web URL (Required by Google Play):** `https://safeher.app/account-deletion` *(placeholder)*

---

## 6. App Icon & Screenshot Checklist

### App Icon Specifications
- **Google Play Hi-Res Icon:** `512 × 512 px`, 32-bit PNG, no alpha clipping issues; matches SafeHer lavender shield (`#B57EDC -> #8E5BBE`).
- **Google Play Feature Graphic:** `1024 × 500 px`, PNG/JPG, clean lavender branding, no misleading dispatch claims.
- **Apple App Store Icon:** `1024 × 1024 px`, non-transparent sRGB PNG (zero alpha channel) in `ios/SafeHer/Resources/Assets.xcassets/AppIcon.appiconset`.

### Screenshot Capture Checklist (Capture from Real Production-Like Builds Only)
1. **Login Screen** (Android: `Continue with Google` + Email; iOS: HIG `Sign in with Apple` + Email)
2. **Home Safety Dashboard** (Safety status, SOS quick entry, quick actions)
3. **SOS Activation & Countdown Screen** (showing honest delivery status + cancel protection)
4. **Live Safety Map & Nearby Emergency Services** (real map tiles & safe route UI)
5. **Trusted Emergency Contacts & Live Location Share** (showing time-bounded expiry & revoke controls)
6. **Profile, Privacy & In-App Account Deletion / Feedback**

Required device sizes:
- **Android:** Phone `1080 × 1920` (16:9 or 9:16), optional 7" & 10" tablet screenshots.
- **iOS:** 6.9" / 6.7" iPhone (`1320 × 2868` or `1290 × 2796`) and 6.5" iPhone (`1284 × 2778`).

---

## 7. Release Notes (`v1.0.0`, Build `1`)

### Android (`v1.0.0` / `versionCode 1`)
- Initial release candidate of SafeHer for Android (API 24–36).
- Sign in with Google (Jetpack Credential Manager) or Email/Password.
- Cancelable SOS activation, 4-digit Normal & Duress PINs, offline SOS queueing with background sync, trusted emergency contacts, time-bounded live location sharing, interactive safety map with nearby emergency places, offline maps, and in-app feedback & account deletion.

### iOS (`v1.0.0` / Build `1`)
- Initial release candidate of SafeHer for iPhone (iOS 17+).
- Sign in with Apple (including Private Relay support) or Email/Password.
- Cancelable SOS activation, Keychain-protected 4-digit Normal & Duress PINs, offline emergency queue, trusted emergency contacts, time-bounded live location sharing, Apple MapKit safe routes & nearby emergency services, community safety reports, and in-app feedback & account deletion.
