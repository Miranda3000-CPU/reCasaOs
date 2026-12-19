# Contributing to ReCasaOS Client

Thank you for your interest in contributing! Whether you are fixing a bug, adding support for a new CasaOS/ReCasaOS API route, improving accessibility, or translating the app, pull requests are welcome.

## Getting Started

1. Fork the repository and create a feature branch from `main`.
2. Make sure your changes compile cleanly:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
3. Open a Pull Request describing **what** changed and **why** (attach screenshots if changing UI).

## Localization Guidelines

- **English (`app/src/main/res/values/strings.xml`)** is the default source of truth.
- Always add new user-facing text as string resources rather than hardcoding literals in Kotlin/Compose.
- To add a new language, copy `app/src/main/res/values/strings.xml` into `app/src/main/res/values-<lang>/strings.xml`, translate all entries, and register the locale in `app/src/main/res/xml/locales_config.xml`.
- Keep existing `pt-BR` translations (`app/src/main/res/values-pt-rBR/strings.xml`) in sync when adding new keys.

## Code Style & Security

- Use Kotlin, Jetpack Compose, and Material 3 theme tokens (`MaterialTheme.colorScheme`).
- Never commit API keys, passwords, keystores, or personal server dumps.
- Encrypt sensitive credentials locally with `KeystoreCrypto` (`AndroidKeyStore`).
- Keep interactive touch targets at least `48.dp` with meaningful `contentDescription` labels.
- Never add mock/fake server telemetry as fallback data — handle unsupported endpoints gracefully.
