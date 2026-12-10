# SafeHer — iOS Installation Guide

This guide explains how iPhone and iPad users install SafeHer through Apple's official distribution channels without developer tools.

## Supported Devices

- **Minimum iOS / iPadOS Version:** iOS 17.0+
- **Bundle Identifier:** `com.safeher.ios.app`
- **Supported Hardware:** iPhone and iPad

---

## Why SafeHer Does Not Distribute Direct `.ipa` Files

On standard (non-jailbroken) consumer iPhones and iPads, Apple's iOS security model does **not** allow users to tap a raw `.ipa` file in Safari and install it. Serving raw `.ipa` downloads creates a broken, insecure experience.

Accordingly, the SafeHer Download Portal (`docs/download/index.html`) strictly enforces Apple-compliant installation channels:

1. **Apple App Store** (`https://apps.apple.com/...`) — Primary public production distribution.
2. **Apple TestFlight** (`https://testflight.apple.com/join/...`) — Official beta and pre-release testing.

---

## Installing via Apple App Store (Public Release)

1. Open the SafeHer Download Portal in Safari on your iPhone or iPad.
2. The page automatically detects iPhone or iPad (including iPadOS Safari desktop-mode) and presents the **iOS App Store** button only.
3. Tap **Download on the App Store** to open the official SafeHer listing in the App Store app.
4. Tap **Get** and confirm with Face ID, Touch ID, or your Apple Account password.
5. Launch **SafeHer** and sign in using **Sign in with Apple** or Email/Password.

---

## Installing via Apple TestFlight (Beta Release)

When a public beta is active prior to App Store launch:

1. Install Apple's free **TestFlight** app from the App Store if you do not already have it.
2. Open the SafeHer Download Portal on your iPhone or iPad and tap **Install via Apple TestFlight**.
3. Tap **Accept** and **Install** inside TestFlight.
4. Launch **SafeHer** from your Home Screen.

---

## Current Availability Note

- If the portal shows **iOS App Store / TestFlight Pending**, no live App Store or TestFlight link has been published in `releases/ios/latest.json` yet.
- SafeHer never displays fabricated App Store links or broken `.ipa` download buttons.
- Publishing the signed iOS archive requires a macOS build host with Xcode 15.4+, an active Apple Developer Program account, and App Store Connect credentials (see `docs/release/IOS_RELEASE_GUIDE.md` and `docs/release/release-management.md`).
