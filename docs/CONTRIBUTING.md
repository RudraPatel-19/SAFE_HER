# Contributing to SafeHer

Thank you for your interest in contributing to **SafeHer**. Because SafeHer is a personal safety application, reliability, privacy, and honest documentation take priority over rapid feature churn.

## Ground Rules

1. **No Fake Safety Features**: Never mock emergency dispatch, fake GPS coordinates as real telemetry, or add dead-end UI buttons without working behavior.
2. **Preserve Zero-Trust Boundaries**: Do not weaken `firestore.rules`, bypass PIN/PBKDF2 hashing, or downgrade AES-256-GCM Evidence Vault encryption.
3. **Never Commit Secrets**: Do not commit `.env`, `*.jks`, `*.keystore`, service-account JSON files, or hardcoded API keys.
4. **Preserve Platform Identifiers**: Keep `namespace = "com.example"` and `applicationId = "com.aistudio.safeher.vxqrmk"` unless a coordinated migration PR is explicitly approved.

## Development Workflow

1. Fork the repository and create a topic branch from `main`:
   ```bash
   git checkout -b feat/short-description
   # or
   git checkout -b fix/short-description
   ```
2. Set up your local Android environment using [INSTALLATION.md](INSTALLATION.md) and [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
3. Follow Kotlin / Jetpack Compose Material 3 conventions:
   - Use `MaterialTheme.colorScheme` and `MaterialTheme.typography` instead of hardcoded colors or font sizes in composables.
   - Keep screen files modular and single-responsibility (target under 500–700 lines where practical).
   - Provide `contentDescription` on interactive icons/images and `Modifier.testTag(...)` on primary action controls.
   - Handle `BackHandler` on secondary/sub-screen composables.
4. Run local verification before opening a pull request:
   ```bash
   ./gradlew :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" \
     --tests "com.example.AuthRepositoryTest" \
     --tests "com.example.EmailPasswordAuthTest" \
     --tests "com.example.SecurityHardeningTest" \
     --tests "com.example.PerformanceAndResilienceTest" \
     --tests "com.example.SafeHerQaSuiteTest" \
     --tests "com.example.DuressPinAndBleRelayTest"
   ./gradlew :app:assembleDebug
   ```
5. Open a Pull Request using the repository PR template.

## Commit Message Style

Use clear imperative commit messages following Conventional Commits:

- `feat(sos): add countdown cancel confirmation`
- `fix(auth): clear stale verification banner after sign-out`
- `security(vault): enforce MIME magic-byte check on video imports`
- `docs(firebase): document App Check debug token setup`
- `refactor(ui): split ProfileScreen and EvidenceVaultScreen`

## Reporting Issues

- For bugs and crashes, use the **Bug Report** issue template.
- For feature proposals, use the **Feature Request** issue template.
- For security vulnerabilities, **do not** open a public issue — follow [SECURITY.md](../.github/SECURITY.md).
