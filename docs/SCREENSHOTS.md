# Application Screenshots

Capture real screenshots from an Android Emulator or physical device and place them in the root `screenshots/` directory (or `docs/images/` for documentation diagrams).

## Recommended Screenshot Set

| File Path | Screen | Notes |
|---|---|---|
| `screenshots/01_splash_onboarding.png` | Splash & Onboarding | Light mode, English/Hindi/Gujarati chips visible |
| `screenshots/02_auth_email_login.png` | Sign In / Sign Up | Email/Password auth screen |
| `screenshots/03_home_dashboard.png` | Home Dashboard | Protection status, quick SOS, safe route cards |
| `screenshots/04_safe_map_navigator.png` | Safe Route Navigator | Vector map canvas, route scores, nearby safe zones |
| `screenshots/05_sos_command.png` | SOS Command Center | SOS trigger, mesh relay status, 112 & guardian actions |
| `screenshots/06_community_alerts.png` | Alerts & Community | Community safety feed and verified volunteers |
| `screenshots/07_evidence_vault.png` | Encrypted Evidence Vault | AES-256-GCM vault list and SHA-256 detail dialog |
| `screenshots/08_ai_safety_assistant.png` | AI Safety Assistant | Quick safety prompts and Gemini / offline response cards |
| `screenshots/09_profile_dark_mode.png` | Profile & Accessibility | Dark mode & High-Contrast toggles |

## Capturing Clean Screenshots

Using Android Studio's **Logcat / Running Devices** toolbar or `adb` on your local workstation:
```bash
adb exec-out screencap -p > screenshots/03_home_dashboard.png
```

Once captured, replace the table rows above with standard Markdown image embeds:
```markdown
![Home Dashboard](../screenshots/03_home_dashboard.png)
```
