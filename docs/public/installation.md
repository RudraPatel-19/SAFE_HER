# SafeHer Installation Guide

## For End Users

- **Android:** Install from the official SafeHer release channel or verified signed release package listed in [`docs/download/index.html`](../download/index.html).
- **iOS:** Install via the official Apple App Store or Apple TestFlight invitation (requires iOS 17.0 or later).

## For Contributors (Local Build Setup)

1. Clone the repository and inspect the root `.env.example` template. Never commit `.env` or real credential files.
2. Copy configuration templates and fill in your own Firebase project settings locally:
   - Android: copy `app/google-services.json.example` to `app/google-services.json`
   - iOS: copy `ios/GoogleService-Info.plist.example` to `ios/SafeHer/Resources/GoogleService-Info.plist`
3. Configure your local environment values (such as `<CARTO_API_KEY>` if using custom tile layers) via `.env` or secure CI Secrets.
4. Follow [`android-development.md`](android-development.md) or [`ios-development.md`](ios-development.md) to build and run tests.
