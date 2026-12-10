# Security Policy

## Reporting a Vulnerability

Because SafeHer handles sensitive personal safety workflows and location data, please report suspected security issues responsibly and privately:

1. **Do not** open a public GitHub issue, pull request, or discussion describing an exploitable vulnerability.
2. Submit a private report using **GitHub Security Advisories** (**Security → Advisories → Report a vulnerability**) or email **`security@safeher.app`**.
3. Include a clear description, reproduction steps, affected platform (Android, iOS, or backend), and potential impact.

## Response Commitments

- Initial acknowledgment within **48 hours** of receipt.
- Triage and severity assessment within **5 business days**.
- Coordinated remediation and disclosure timeline agreed with the reporter before public advisory release.

## Supported Releases

Security fixes are applied to the latest `main` branch and the current active `1.x` release line for Android and iOS.

## Contributor Security Expectations

- Never commit API keys, Firebase service accounts, `.env` files, upload keystores, certificates, provisioning profiles, or real `google-services.json` / `GoogleService-Info.plist` files.
- Use the provided `*.example` configuration templates for local builds and manage production credentials through CI/CD Secrets or environment configuration outside version control.
