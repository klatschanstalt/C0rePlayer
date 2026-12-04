#!/usr/bin/env bash
# Lädt die libmpv-Windows-Bibliothek (x86_64, LGPL-Build) für :app-desktop und prüft die SHA-256.
# Quelle: eigener LGPL-Build (mpv -Dgpl=false, FFmpeg ohne --enable-gpl) aus .github/workflows/libmpv-windows-lgpl.yml,
# veröffentlicht als unveränderliches Pre-Release dieses Repos. Release-Tag, Archiv und Prüfsumme sind hier
# festgeschrieben; ein Update ändert sie gemeinsam mit packaging/windows/libmpv.sha256 im selben PR.
# Benötigt curl, sha256sum und unzip (auf GitHub-Windows-Runnern über Git-Bash vorhanden).
set -euo pipefail
cd "$(dirname "$0")/.."

RELEASE="libmpv-windows-lgpl-v0.42.0-n9.0.3-fbb58fd"
FILE="libmpv-windows-lgpl-v0.42.0-n9.0.3.zip"
SHA256="793f0f5274cb65cddb6d3bc7ccedd3f010ebbc8674679072d171cb65a39d8271"
URL="https://github.com/klatschanstalt/C0rePlayer/releases/download/$RELEASE/$FILE"
DEST="app-desktop/resources/windows"
WORK="${RUNNER_TEMP:-build}/libmpv-download"

rm -rf "$WORK"
mkdir -p "$WORK" "$DEST"
curl -fsSL --retry 3 -o "$WORK/libmpv.zip" "$URL"
echo "$SHA256  $WORK/libmpv.zip" | sha256sum -c -
unzip -q -o "$WORK/libmpv.zip" -d "$WORK/x"
# libmpv-2.dll und ihre Laufzeit-DLLs (im selben Verzeichnis; JNA lädt per vollem Pfad, Windows findet sie dort).
find "$DEST" -maxdepth 1 -name '*.dll' -delete
cp "$WORK"/x/*.dll "$DEST/"
rm -rf "$DEST/libmpv-licenses"; mkdir -p "$DEST/libmpv-licenses"
cp -r "$WORK"/x/licenses/. "$DEST/libmpv-licenses/"
cp "$WORK/x/BUILDINFO.txt" "$DEST/libmpv-licenses/BUILDINFO.txt"
# Zusätzliche Prüfung der extrahierten DLL gegen packaging/windows/libmpv.sha256.
DLL_SHA="$(sha256sum "$DEST/libmpv-2.dll" | cut -d' ' -f1)"
echo "libmpv-2.dll SHA-256: $DLL_SHA"
EXPECTED="$(grep -v '^#' packaging/windows/libmpv.sha256 2>/dev/null | awk 'NF {print $1; exit}')"
if [[ "$EXPECTED" =~ ^[0-9a-f]{64}$ ]]; then
  [ "$EXPECTED" = "$DLL_SHA" ] || { echo "::error::libmpv-2.dll SHA-256 weicht von packaging/windows/libmpv.sha256 ab (erwartet $EXPECTED, erhalten $DLL_SHA)"; exit 1; }
  echo "libmpv-2.dll SHA-256 stimmt mit packaging/windows/libmpv.sha256 überein."
else
  echo "::warning::packaging/windows/libmpv.sha256 enthält keinen festen Hash; Wert $DLL_SHA eintragen."
fi
echo "DLLs -> $DEST: $(cd "$DEST" && ls *.dll | tr '\n' ' ')"
