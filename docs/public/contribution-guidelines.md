# SafeHer Contribution Guidelines

Thank you for helping improve SafeHer. Please follow these practices when submitting pull requests:

## Development Standards

- **Android:** Kotlin + Jetpack Compose + Material 3 following MVVM and Clean Architecture.
- **iOS:** Swift + SwiftUI + Swift Concurrency following MVVM.
- **Shared Module:** Pure Kotlin Multiplatform logic in `shared/` with zero platform UI dependencies.

## Mandatory Security & Privacy Checks

1. Never commit `.env`, API keys, keystores (`*.jks`, `*.keystore`), Apple certificates/keys (`*.p12`, `*.p8`, `*.mobileprovision`), or real `google-services.json` / `GoogleService-Info.plist`.
2. Never add anonymous authentication (`signInAnonymously`) or disable TLS/ATS transport security.
3. Run unit tests (`./gradlew :shared:jvmTest :app:testDebugUnitTest`) before opening a pull request.
4. For security vulnerabilities, **do not** open a public issue — follow [`security-contact.md`](security-contact.md).
