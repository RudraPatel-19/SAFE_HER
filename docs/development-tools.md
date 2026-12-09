# AI Development Tools Guide — SafeHer

This guide explains how to develop, debug, and review SafeHer safely using **Google AI Studio**, **Google Antigravity**, **OpenAI Codex**, and **Claude Code** across the independent Android (`app/` or `android/`) and iOS (`ios/`) codebases.

---

## 1. Google AI Studio

- **Official Platform:** [https://aistudio.google.com](https://aistudio.google.com)
- **Best For:** Rapid Android Kotlin + Jetpack Compose iteration with AI Studio's incremental Android build container and browser-based Streaming Android Emulator.

### Workflow with SafeHer
1. **Open the Project:** Open the SafeHer Android applet in Google AI Studio.
2. **Provide Repository Context:** Reference exact file paths (e.g., `app/src/main/java/com/example/...`, `firestore.rules`, `ios/SafeHer/...`) so edits stay scoped.
3. **Keep Android and iOS Separate:**
   - Android builds and previews run live in AI Studio's Linux container.
   - iOS Swift/SwiftUI code can be authored and audited in `ios/`, but **cannot be compiled in AI Studio** (requires macOS + Xcode).
4. **Inspect & Test Changes:** Review file diffs in the code explorer, confirm Gradle compilation succeeds, and inspect behavior in the Streaming Emulator.
5. **Export / Sync to GitHub:** Export the project ZIP or push to GitHub from the settings menu. On your local clone, run `bash scripts/reorganize-for-github.sh` to move Android files into `android/` and Firebase config into `firebase/` without committing `google-services.json` or `debug.keystore.base64`.

---

## 2. Google Antigravity

- **Official Source & Downloads:** [https://antigravity.google](https://antigravity.google)
- **Supported Platforms:** macOS (Apple Silicon & Intel), Windows, and Linux (plus official extensions for VS Code, JetBrains, and Zed).

### Installation & Setup
1. Download the **Antigravity IDE** installer (or standalone app / editor extension) from [https://antigravity.google](https://antigravity.google) for your OS (macOS, Windows, or Linux Mint/Ubuntu).
2. Install and sign in with your Google account.
3. **Open SafeHer:** Choose **File → Open Folder** and select the cloned `SafeHer/` repository root.
4. **Target One Platform Folder:**
   - For Android work, focus your task prompt on `android/` (or `app/` before reorganizing).
   - For iOS work on macOS, focus on `ios/` and open `ios/SafeHer.xcodeproj` in Xcode alongside Antigravity.
5. **Run Terminal Commands & Review Diffs:**
   - Use the integrated terminal for `./gradlew :app:testDebugUnitTest :app:assembleDebug` (Android) or `cd ios && xcodegen generate && xcodebuild test ...` (iOS on macOS).
   - Inspect every proposed diff in Antigravity's review pane before accepting changes.

---

## 3. OpenAI Codex CLI

- **Official Source:** [https://github.com/openai/codex](https://github.com/openai/codex)

### Installation
Install globally via npm (requires Node.js):
```bash
npm install -g @openai/codex
```
Or install using the official standalone installer (macOS / Linux):
```bash
curl -fsSL https://chatgpt.com/codex/install.sh | sh
```
Or Homebrew (macOS / Linux):
```bash
brew install --cask codex
```

### Authentication & Usage with SafeHer
1. Navigate to your local SafeHer clone:
   ```bash
   cd /path/to/SafeHer
   ```
2. Launch Codex:
   ```bash
   codex
   ```
3. On first launch, sign in with your ChatGPT account or configure `OPENAI_API_KEY` in your shell environment (never commit keys to `.env` or Git).
4. Scope prompts explicitly to either Android or iOS, then verify directly in the repo:
   ```bash
   # Android verification (cd android first if reorganized)
   ./gradlew :app:testDebugUnitTest :app:assembleDebug

   # Review all changes before committing
   git status
   git diff
   ```

---

## 4. Claude Code

- **Official Source & Docs:** [https://claude.ai](https://claude.ai) / [https://code.claude.com](https://code.claude.com)

### Installation (Native Installer — No Node.js Required)
**macOS, Linux (including Linux Mint), or WSL:**
```bash
curl -fsSL https://claude.ai/install.sh | bash
```
**Windows (PowerShell):**
```powershell
irm https://claude.ai/install.ps1 | iex
```
**Alternative (Homebrew on macOS/Linux):**
```bash
brew install --cask claude-code
```

### Verification, Authentication & Usage with SafeHer
1. Restart your terminal so `PATH` updates, then verify installation:
   ```bash
   claude --version
   ```
2. Open the repository root and start Claude Code:
   ```bash
   cd /path/to/SafeHer
   claude
   ```
3. Authenticate with your supported Claude account (Claude Pro/Max/Team/Enterprise or Anthropic Console API key).
4. Review every suggested edit, run Gradle unit tests (`./gradlew :app:testDebugUnitTest`) or Xcode tests (`xcodebuild test`), and inspect `git diff` before committing.

---

## 5. Multi-Agent Collaboration & Safety Rules

Follow these rules whenever working with AI coding agents on SafeHer:

1. **One Primary Agent per File Set:** Never run two coding agents simultaneously against the same folder (`app/`/`android/`, `ios/`, or `firestore.rules`). Concurrent edits cause merge conflicts and silent regressions.
2. **Isolate Major Changes on Git Branches:** Create a dedicated branch before starting a feature or migration (`git checkout -b feat/ios-sos-polish`).
3. **Always Review Diffs:** Run `git status` and `git diff` before staging. Reject any edit that weakens `firestore.rules`, hardcodes API keys, or changes the named Firestore database ID (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`).
4. **Verify Builds & Tests After Every Stage:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` (Android), `node --test scripts/firestore.test.js` (Firestore rules), or `xcodebuild test` (iOS on macOS) before committing.
5. **Commit Clean Checkpoints:** Commit verified, passing changes before switching agents or starting the next milestone.
