# Contributing to C0rePlayer

Thanks for your interest. Bug reports, ideas, translations, documentation and code are all welcome.

## Ground rules

- **One topic per pull request**, on its own branch. CI must be green before merging.
- **No real data:** never commit or post playlist URLs, server addresses, credentials, tokens or API keys, not even in tests, screenshots or issues. C0rePlayer starts empty (BYOC) and ships no content.
- **Scope:** the app stays free, ad-free and tracking-free; no paywalls, no VPN client, no DVR server, no DRM circumvention.
- **Docs:** `README.md` (German, default) and `README.en.md` (English) are always changed together.
- **UI texts** belong in `strings.xml` for both German and English.
- Be kind: see the [Code of Conduct](CODE_OF_CONDUCT.md).

## Build

Requirements: JDK 21 and the Android SDK.

```bash
git clone https://github.com/klatschanstalt/C0rePlayer.git
cd C0rePlayer
cp secrets.properties.example secrets.properties   # optional: your own API keys
./gradlew :app-mobile:assembleFossDebug --no-daemon
```

Variants: `play` (Google Cast, prebuilt FFmpeg audio extension) and `foss` (no Google services). Use `:app-mobile:assemblePlayDebug` for the play variant.

## Desktop app (Windows and Linux)

The desktop app lives in `app-desktop` and uses the JVM modules `core:*-jvm`. Requirements: JDK 21. On Linux, development also needs the system libmpv (for example `libmpv2` on Debian/Ubuntu, `mpv` on Arch).

```bash
./gradlew :app-desktop:run --no-daemon     # start the app locally
./gradlew :app-desktop:test --no-daemon    # unit tests
```

Packages: Windows installers are built by CI or with `scripts/build-msi.ps1`; Linux packages with `scripts/build-deb.sh` and `scripts/build-arch-pkg.sh`.

## What CI runs

CI (`.github/workflows/ci.yml`) is the reference. Before opening a pull request, the equivalent locally is:

```bash
./gradlew testDebugUnitTest --no-daemon
./gradlew :app-mobile:assemblePlayDebug :app-mobile:assembleFossDebug --no-daemon
./gradlew :app-mobile:lintPlayDebug :app-mobile:lintFossDebug --no-daemon
```

Screenshot tests use Roborazzi. If you cannot run Gradle locally, open the pull request anyway and let CI check it.

## Pull request flow

1. Fork the repository and create a branch for your change.
2. Keep the change focused and add or update tests where it makes sense.
3. Open a pull request and fill in the template.
4. Address review comments; CI has to pass.

## Project structure

A short overview lives in [docs/architecture.md](docs/architecture.md).

## Security

Please report vulnerabilities privately; see [SECURITY.md](SECURITY.md).

## License

By contributing you agree that your contribution is licensed under the [MIT License](LICENSE).
