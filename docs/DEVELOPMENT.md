# Development Guide

## Codebase Conventions

### Language & Architecture
- **100% Kotlin** with **Jetpack Compose (Material 3)** — do not add XML layouts or Java source files.
- **State management**: Expose immutable state via `StateFlow` in `SafeHerViewModel` and collect with `collectAsStateWithLifecycle()`.
- **Modularity**: Keep each screen in its own focused file under `app/src/main/java/com/example/ui/screens/`. Avoid re-combining unrelated screens into monolithic files.

### UI & Accessibility Rules
- Always pull colors from `MaterialTheme.colorScheme` (defined in `ui/theme/Theme.kt`) and text styles from `MaterialTheme.typography` (Poppins display/headlines + Inter body in `ui/theme/Type.kt`).
- Verify changes against **Light**, **Dark**, and **High-Contrast** modes.
- Include non-null `contentDescription` on interactive icons and images.
- Attach `Modifier.testTag("snake_case_name")` to primary buttons, toggles, and form fields.
- Register `BackHandler` on every secondary screen so system back navigation returns cleanly instead of exiting the app.

### Security Rules for Contributors
- Validate and sanitize all user-entered strings via `SecurityInputValidator`.
- Validate selected images/videos with `MediaUploadValidator` (magic-byte + size limits) using Android's zero-permission Photo Picker (`ActivityResultContracts.PickVisualMedia`). Never request `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES`.
- Log security events through `SafeHerSecurityLogger` — never log passwords, PINs, tokens, or raw PII to Logcat.

## Adding a New Screen

1. Create `app/src/main/java/com/example/ui/screens/MyFeatureScreen.kt` in `package com.example.ui.screens`.
2. Reuse shared components from `ui/components/SafeHerComponents.kt` (`SafeHerCard`, `SafeHerSoftBackdrop`, `VioletGradientButton`, `SafeHerOutlinedButton`, `StatusPill`, `SubScreenTopBar`).
3. Wire state and callbacks through `SafeHerViewModel.kt` and route it in `MainActivity.kt`.
4. Add unit tests covering any new validation, state transition, or crypto/mesh logic in `app/src/test/java/com/example/`.

## Running Tests

### Pure-JVM Unit Test Suites (Recommended Fast Loop)
```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest"
```

These four suites verify:
- `ExampleUnitTest`: Core sanity checks.
- `SecurityHardeningTest`: PBKDF2 PIN hashing, brute-force lockout/backoff, AES-256-GCM vault encryption, input sanitization, media magic-byte checks, and deep-link validation.
- `PerformanceAndResilienceTest`: Circuit breaker transitions, transport compression, offline mesh packet encoding/decoding, and rendered fragment caching.
- `SafeHerQaSuiteTest`: End-to-end QA assertions across SafeHer safety models, directories, and helper logic.

### Robolectric Tests
`ExampleRobolectricTest` requires network access on first run so Robolectric can download the Android API 36 framework JAR from Maven Central:
```bash
./gradlew :app:testDebugUnitTest --tests "com.example.ExampleRobolectricTest"
```
If you are building in an offline environment, run the four pure-JVM suites above instead.
