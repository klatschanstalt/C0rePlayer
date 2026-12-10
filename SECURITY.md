# Security policy

## Reporting a vulnerability

Please **do not open public issues** for security problems. Use GitHub's [private vulnerability report form](https://github.com/klatschanstalt/C0rePlayer/security/advisories/new).

Include the affected version, steps to reproduce, and the impact. Remove credentials and private URLs from attachments.

## Supported versions

Security fixes go into the [latest release](https://github.com/klatschanstalt/C0rePlayer/releases/latest).

## Release integrity

- Download the file and `SHA256SUMS` from the same release. With GNU Coreutils, run `sha256sum -c --ignore-missing SHA256SUMS`.
- Android updates verify the SHA-256 checksum. The SHA-256 fingerprint of the APK signing certificate is available in [signing-cert.sha256](release/signing-cert.sha256).
- The desktop updater also verifies the detached OpenPGP signature `SHA256SUMS.asc`. Windows MSI and ZIP downloads are unsigned.
- The APT and pacman repositories are signed with the archive key. Fingerprint: `FF840C31127D19B79FA58540AA680D5E0E4B9FF5`. Public key: [binary keyring](packaging/linux/c0replayer-archive-keyring.gpg) or [ASCII-armored key](packaging/linux/c0replayer-archive-keyring.asc).

## Privacy

See the [privacy policy](https://c0re.pw/privacy/).
