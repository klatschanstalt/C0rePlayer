# Security Policy

## Reporting a vulnerability

Please **do not open public issues** for security problems. Report them privately through GitHub Security Advisories:
[Report a vulnerability](https://github.com/klatschanstalt/C0rePlayer/security/advisories/new).

Include the affected version, steps to reproduce and the impact. We acknowledge reports as soon as possible and coordinate disclosure with you.

## Supported versions

Security fixes go into the latest release on the [Releases page](https://github.com/klatschanstalt/C0rePlayer/releases). Older versions are not patched; please update.

## Privacy

The privacy policy is available at [c0re.pw/privacy](https://c0re.pw/privacy/).

## Security model

- **No content, no tracking:** the app has no ads, no analytics or telemetry SDKs and sends no personal data to servers of its own. Network connections go only to sources you add and, optionally, to Trakt and OpenSubtitles with your own keys.
- **Credentials:** encrypted locally with AES-256-GCM; the key lives in the Android Keystore (non-exportable). The parental-control PIN is stored as a salted PBKDF2-SHA256 hash. No credentials or tokens are stored in the database, download index, image-cache keys or watch progress; they are resolved at runtime from encrypted storage.
- **Logs and crash reports:** URLs, Xtream paths, query parameters carrying credentials and auth headers are redacted. Crash reports leave the device only if you share them yourself.
- **Cleartext HTTP:** many IPTV sources offer HTTP only, so forcing HTTPS would break the core function. The network security configuration therefore permits cleartext traffic but trusts only system CAs as trust anchors (user CAs in debug builds only). The app warns when you add or edit an `http://` source.
- **Redirects:** HTTPS-to-HTTP redirects are blocked for API calls; sensitive headers are sent only to the original origin; at most 10 redirects.
- **QR transfer:** sent in clear text only for addresses known to carry no token.
- **Network limits:** API calls have a 180 s call timeout; streaming data sources use the base client without an overall timeout. Decompressed gzip/xz playlists and EPG files are limited to 2 GiB, the XZ decoder to 256 MiB of memory.
- **Android 17 (API 37):** access to the local network (RFC 1918, link-local, ULA, multicast, `.local`/`.lan`/`.home.arpa`, single-label names) requires the runtime permission `ACCESS_LOCAL_NETWORK`. The app asks only after an explanation and only for local targets; loopback is exempt. Certificate Transparency is the default from API 37; the app trusts system CAs only.
- **Sensitive screens:** `FLAG_SECURE` is set on sensitive screens.

## Release integrity

- Releases are built and signed in GitHub Actions. Before publishing, the release workflow verifies that the tag `v<major>.<minor>.<patch>` equals the versionName, that the versionCode is higher than the previous release, the package ID, and the **signing certificate** (SHA-256 pinned against the value of the previous release; the workflow aborts on any mismatch). The play APK, foss APK, AAB and universal APK must carry the identical certificate.
- Assets: `SHA256SUMS` (with a detached OpenPGP signature `SHA256SUMS.asc`, made with the archive key below; the desktop updater verifies it before installing), a build provenance attestation, separate R8 mappings and a software bill of materials (resolved runtime dependencies).
- Write permissions are limited to the publishing job; build and tests run without them.
- Release gate: emulator smoke test and upgrade test; 16 KB page-size alignment check.
- Windows (beta): MSI and portable ZIP are built in GitHub Actions on Windows from the same tag, pass the desktop tests, a real silent install/uninstall of the MSI with a self-test of the installed app, a self-test of the packaged app (bundled libmpv, rendering) and an end-to-end test (HTTP playlist sync, playback in both video outputs, download, recording, multi-view, mini player window), and are covered by `SHA256SUMS` and the build provenance attestation. They are **not code-signed**, so Windows SmartScreen warns on first start; verify the checksum or attestation before running them. The bundled libmpv is pinned by SHA-256 (`scripts/fetch-libmpv-windows.sh`). On Windows, the key for encrypted credentials is protected with DPAPI and bound to the user account. Linux packages (beta) are built in the same release workflow, installed and self-tested in Debian 12, Ubuntu 22.04/24.04 and Arch containers, end-to-end tested under X11, and covered by `SHA256SUMS` and the attestation; they are additionally published as signed APT and pacman repositories (key fingerprint `FF840C31127D19B79FA58540AA680D5E0E4B9FF5`, public key in `packaging/linux/`; the release workflow checks that the signing key matches it) and use the distribution's libmpv, and credentials are protected by a key file readable only by the user (mode 0600) in `$XDG_DATA_HOME/c0replayer`. Google Cast uses the local network only (mDNS discovery, TLS connection to the Cast device); the device must be able to reach the stream itself.

Verify a download:

```bash
sha256sum -c SHA256SUMS
gh attestation verify C0rePlayer-android.apk --repo klatschanstalt/C0rePlayer
```

Signing certificate SHA-256 fingerprint (public value):

```text
639236bef7bc2e844a9ea65205ac204e639d2236fc16c42f7884dedbba2fd374
```

## Supply chain

- CI uses read-only permissions by default; only the jobs that must write have write access.
- All third-party GitHub Actions are pinned to commit SHAs; Dependabot updates Actions and Gradle dependencies weekly.
- The SHA-256 of the prebuilt FFmpeg AAR is checked by the build scripts in CI and release.
- Transitive dependency lower bounds are enforced with Gradle constraints (currently Guava 33.8.0-android or newer, because of GHSA-xxph-c9ww-hj94).

## SBOM and vulnerability checks

- The SBOM is generated from the **actually resolved** Gradle runtime graphs (foss and play release, transitive, SHA-256 per artifact) plus the native libraries of the release APK, in CycloneDX 1.6 and SPDX 2.3. Vulnerabilities are checked with Grype (optionally cross-checked with Trivy) and secrets with gitleaks over history and working tree. CI additionally runs an R8 configuration analysis and stores an SBOM artifact.
- Limits: native libraries (FFmpeg JNI, AndroidX `.so`) are inventoried by hash only and not CVE-checked. A scan with zero findings means only "no known CVE in the databases at scan time".

## Known open issues

There are no open security findings at the time of writing.
