# Contributing

Thank you for your interest in WatchIt Pro. This document explains how to report problems, propose changes, and prepare a pull request.

## Licensing note

WatchIt Pro is proprietary, closed-source software. All rights are reserved by the copyright holder. External code contributions are accepted only with explicit written permission from the copyright holder. By submitting a pull request, you confirm that you have the right to submit the contribution and that the copyright holder may license it under the project terms. Do not submit code that you do not own or that is subject to an incompatible license.

## Code of conduct

All participation is governed by [CODE_OF_CONDUCT.md](./CODE_OF_CONDUCT.md). By participating, you agree to uphold it.

## Reporting bugs

Open an issue using the bug report template. Include:

- The exact version and platform, with device and OS where relevant
- Clear steps to reproduce, and the expected versus observed result
- Logcat output or a stack trace for crashes
- Whether the problem reproduces on Android, desktop, or iOS

Remember that desktop and iOS are experimental previews. A missing embedded player or shield on those targets is expected behavior, not a bug. For security vulnerabilities, use [SECURITY.md](./SECURITY.md) instead of a public issue.

## Suggesting enhancements

Open an issue using the feature request template. Describe the problem you are solving before the proposed solution, and state which platform the idea applies to. Features that require a native engine on desktop or iOS are tracked separately from Android work.

## Writing contributing guidelines

These guidelines are maintained in this file and are reviewed alongside the code. When proposing a change to the guidelines:

1. State the concrete behavior you want to change and why.
2. Keep the wording short and testable. A guideline that cannot be checked in review is not useful.
3. Prefer examples over rules of taste. Show a good commit message or a good test rather than describing one in the abstract.
4. Update the templates in `.github/` when the expected issue or pull request content changes.
5. Add the change to the same pull request if it is small, or open a separate documentation pull request if it is substantial.

Guideline changes follow the same review process as code changes.

## Development setup

- JDK 17 or newer
- Android SDK with API 34 tooling
- A connected device or emulator for Android-specific work

The `./kotlin` wrapper bootstraps the Kotlin Toolchain on first run and requires network access. After setup:

```bash
./kotlin test
./kotlin build -m androidApp -p android
```

## Code style

- Follow the existing Kotlin and Compose conventions in the repository.
- Keep changes narrow. One pull request should address one concern.
- Add or update tests for behavior changes in common code.
- Do not commit secrets, signing keystores, local paths, or build outputs.
- Do not introduce alpha, beta, or milestone dependencies without approval.

## Commit messages

Use a short imperative subject with an optional scope, for example `fix(shield): keep blocklists ahead of declared CDNs`. Explain the why in the body when the change is not obvious from the diff.

## Tests and verification

Run `./kotlin test` before opening a pull request. State in the pull request which commands you actually ran and which you could not run. A reviewer will treat an unverified claim as unverified, not as a pass. Android instrumentation, WebView behavior, and Compose interactions currently need manual verification on a device.

## Review process

1. Open the pull request against `main` and complete the template.
2. Link the related issue.
3. Keep the diff small enough to review.
4. Address review comments with new commits or a clean squash, as requested.
5. The copyright holder performs the final review and merge.

## Security

Do not disclose vulnerabilities in public issues, pull requests, or commit messages. Follow [SECURITY.md](./SECURITY.md).
