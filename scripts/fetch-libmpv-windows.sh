#!/usr/bin/env bash
# Lädt die libmpv-Windows-Bibliothek (x86_64) für :app-desktop und prüft die SHA-256.
# Quelle: Builds von mpv-winbuild-cmake (GitHub Releases), gespiegelt als Pre-Release dieses Repos. Version und Prüfsumme sind hier festgeschrieben;
# ein Update ändert beide Werte im selben PR. Benötigt curl, sha256sum und 7z (auf GitHub-Windows-Runnern vorhanden).
set -euo pipefail
cd "$(dirname "$0")/.."

FILE="mpv-dev-x86_64-20261111-git-bcde6b93cc.7z"
# Zuerst die unveränderliche Kopie im eigenen Repo (Pre-Release), sonst upstream – beide gegen dieselbe SHA-256.
MIRROR="https://github.com/klatschanstalt/C0rePlayer/releases/download/libmpv-windows-20261111-bcde6b93cc/$FILE"
UPSTREAM="https://github.com/shinchiro/mpv-winbuild-cmake/releases/download/20261111/$FILE"
SHA256="273c079b11ea5575822f972756f4c9a71149a5c10130353abeb8586738938452"
DEST="app-desktop/resources/windows"
WORK="${RUNNER_TEMP:-build}/libmpv-download"

rm -rf "$WORK"
mkdir -p "$WORK" "$DEST"
curl -fsSL --retry 3 -o "$WORK/libmpv.7z" "$MIRROR" || curl -fsSL --retry 3 -o "$WORK/libmpv.7z" "$UPSTREAM"
echo "$SHA256  $WORK/libmpv.7z" | sha256sum -c -
7z x -y -o"$WORK/x" "$WORK/libmpv.7z" libmpv-2.dll > /dev/null
cp "$WORK/x/libmpv-2.dll" "$DEST/libmpv-2.dll"
# Zusätzliche Prüfung der extrahierten DLL gegen packaging/windows/libmpv.sha256 (Platzhalter: nur Hash ausgeben, Warnung).
DLL_SHA="$(sha256sum "$DEST/libmpv-2.dll" | cut -d' ' -f1)"
echo "libmpv-2.dll SHA-256: $DLL_SHA"
EXPECTED="$(grep -v '^#' packaging/windows/libmpv.sha256 2>/dev/null | awk 'NF {print $1; exit}')"
if [[ "$EXPECTED" =~ ^[0-9a-f]{64}$ ]]; then
  [ "$EXPECTED" = "$DLL_SHA" ] || { echo "::error::libmpv-2.dll SHA-256 weicht von packaging/windows/libmpv.sha256 ab (erwartet $EXPECTED, erhalten $DLL_SHA)"; exit 1; }
  echo "libmpv-2.dll SHA-256 stimmt mit packaging/windows/libmpv.sha256 überein."
else
  echo "::warning::packaging/windows/libmpv.sha256 enthält noch keinen festen Hash (Platzhalter); Wert $DLL_SHA eintragen."
fi
echo "libmpv-2.dll -> $DEST ($(wc -c < "$DEST/libmpv-2.dll") bytes)"
