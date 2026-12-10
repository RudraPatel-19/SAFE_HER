# SafeHer — Android Installation Guide

This guide explains how Android users download and install SafeHer cleanly without any developer tools, and how to verify package integrity before installing.

## Supported Devices

- **Minimum Android Version:** Android 7.0 (API 24)
- **Target Android SDK:** API 36
- **Package ID:** `com.aistudio.safeher.vxqrmk`

---

## Option 1: Automatic Smart Download Page (Recommended)

1. Open the SafeHer Download Portal on your Android phone or tablet (published from `docs/download/index.html` via GitHub Pages).
2. The page automatically detects Android and displays the **Android Signed Release** card only.
3. Verify the **Version**, **Release Date**, and **SHA-256 checksum** displayed on the page.
4. Tap **Download for Android (APK)** once a signed production release is published.
5. Open the downloaded `SafeHer-v<version>-release.apk` file from your browser Downloads list or Files app.

> **Important:** Debug APKs (`app-debug.apk`) are strictly excluded from the public download portal and must only be used for internal QA.

---

## Option 2: Installing a Signed APK Outside Google Play

If you are installing the signed production APK directly from GitHub Releases (rather than Google Play):

1. When Android prompts **"For your security, your phone currently isn't allowed to install unknown apps from this source"**, tap **Settings**.
2. Toggle **Allow from this source** for your browser (e.g., Chrome) or Files app.
3. Return to the prompt and tap **Install**.
4. Once SafeHer finishes installing, you may optionally turn off **Allow from this source** again for tighter device security.
5. Open **SafeHer** and sign in with **Continue with Google** or Email/Password.

---

## Option 3: Verifying SHA-256 Checksum (Optional Security Check)

Before installing a direct APK download, you can verify its integrity against the `sha256` value published in `releases/android/latest.json`:

```bash
sha256sum SafeHer-v1.0.0-release.apk
```

Confirm that the 64-character hex output matches the published `sha256` value character-for-character. Do not install an APK whose checksum does not match.

---

## Upgrading SafeHer

- Official signed production releases use the same permanent upload signing key (`upload` alias).
- Downloading a newer signed release updates SafeHer in place without deleting your account or local PIN settings.
- If you previously installed an older unsigned or debug test build signed with a different key, Android will require uninstalling the old test APK before installing the signed production APK.

---

## Troubleshooting

- **"App not installed as package conflicts with an existing package":** Uninstall any earlier debug/test build of SafeHer first, then install the signed release APK.
- **"Download button says Release Pending":** A signed production APK URL has not yet been published to `releases/android/latest.json`. See `docs/release/release-management.md` for publishing steps.
- **Google Sign-In fails on a self-built APK:** Ensure the APK's SHA-1 and SHA-256 signing fingerprints are registered in Firebase Console and Google Sign-In is enabled under Firebase Authentication.
