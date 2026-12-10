# Internal Architecture Notes

> **Visibility Warning:** Files committed to a public GitHub repository remain readable by the public. Store proprietary secrets or private endpoints outside Git.

## Trust Boundaries

1. **Client Devices (Android & iOS):** Device-local PIN hashes and AES-256-GCM Evidence Vault keys remain exclusively inside Android Keystore / iOS Keychain and are never transmitted to Firebase.
2. **Firebase Auth + App Check:** All Firestore, Storage, and Gemini AI Logic calls require an authenticated Firebase identity and platform App Attestation (reCAPTCHA / Play Integrity on Android release; App Attest / DeviceCheck on iOS release).
3. **Cloud Firestore & Storage Rules:** Server-enforced validation prevents client tampering, cross-user reads, SVG script uploads, and usage-quota bypass.
4. **Cloud Functions v2:** Trusted server-side trigger fan-out reads guardian UIDs and FCM device tokens and updates server-only notification delivery states (`SENT_TO_PROVIDER`, `FAILED`, `UNAVAILABLE`).
5. **Cross-Platform Parity:** Domain rules, Web Mercator tile math, BLE `0xFE9A` wire codec, and design tokens live in `:shared` (`shared/design-system/`).
