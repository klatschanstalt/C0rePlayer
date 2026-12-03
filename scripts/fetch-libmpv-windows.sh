#!/usr/bin/env bash
# Lädt die libmpv-Windows-Bibliothek (x86_64) für :app-desktop und prüft die SHA-256.
# Quelle: Builds von mpv-winbuild-cmake (GitHub Releases). Version und Prüfsumme sind hier festgeschrieben;
# ein Update ändert beide Werte im selben PR. Benötigt curl, sha256sum und 7z (auf GitHub-Windows-Runnern vorhanden).
set -euo pipefail
cd "$(dirname "$0")/.."

URL="https://github.com/shinchiro/mpv-winbuild-cmake/releases/download/20261111/mpv-dev-x86_64-20261111-git-bcde6b93cc.7z"
SHA256="273c079b11ea5575822f972756f4c9a71149a5c10130353abeb8586738938452"
DEST="app-desktop/resources/windows"
WORK="${RUNNER_TEMP:-build}/libmpv-download"

rm -rf "$WORK"
mkdir -p "$WORK" "$DEST"
curl -fsSL --retry 3 -o "$WORK/libmpv.7z" "$URL"
echo "$SHA256  $WORK/libmpv.7z" | sha256sum -c -
7z x -y -o"$WORK/x" "$WORK/libmpv.7z" libmpv-2.dll > /dev/null
cp "$WORK/x/libmpv-2.dll" "$DEST/libmpv-2.dll"
echo "libmpv-2.dll -> $DEST ($(wc -c < "$DEST/libmpv-2.dll") bytes)"
