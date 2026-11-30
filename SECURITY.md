# Security Policy

## Supported versions

| Version | Platform | Supported |
| --- | --- | --- |
| 2.5.x | Android | Yes |
| 2.5.x | JVM desktop preview | Best effort, no embedded engine |
| 2.5.x | iOS preview | Best effort, no embedded engine |
| Earlier versions | All | No |

Security fixes are made against the latest Android release first.

## Reporting a vulnerability

Use GitHub private vulnerability reporting for this repository. Do not open a public issue, discussion, or pull request for a security problem. Include:

- Affected version and platform
- A clear description of the issue and its impact
- Steps to reproduce, including a minimal proof of concept if available
- Any suggested mitigation

Reports are reviewed by the repository owner. You will receive an acknowledgement within 7 days and a status update at least every 14 days until the report is resolved. If the report is declined, you will receive an explanation.

Please allow reasonable time for a fix before any public disclosure.

## Scope

In scope:

- The shared Kotlin domain and data layers
- The Android WebView engine, shield, JavaScript bridge, download engine, and foreground service
- Persistence formats and backup and restore handling
- Build and dependency configuration that affects shipped binaries

Out of scope:

- Vulnerabilities in third-party websites browsed through the app
- The experimental desktop and iOS previews, which have no embedded engine
- Reports that require a rooted device or compromise of the host OS
- Feature requests and general bug reports, which belong in Issues

## Notes on the security boundary

WatchIt renders untrusted third-party content in an Android WebView. The shield filters network requests and navigations, but a browser that visits arbitrary sites cannot guarantee that a page is benign. The JavaScript bridge is restricted to the configured site and to native-initiated download flows, and cleartext traffic is disabled. Report any bypass of those boundaries privately using the channel above.

Do not send credentials, tokens, or personal data in a security report. Redact them before submitting.
