#!/usr/bin/env bash
# Prüft 16-KB-Seitengröße für native Bibliotheken in APKs (Pflicht für Android 15+ mit 16-KB-Seiten).
#  - ZIP-Ausrichtung: zipalign -c -P 16 -v 4
#  - ELF-LOAD-Alignment >= 0x4000 für alle lib/<abi>/*.so
# arm64-v8a und x86_64: Pflicht (Fehler). armeabi-v7a und x86: nur Warnung (FFmpeg-JNI dort 4 KB).
# Nutzung: scripts/check-16kb.sh <apk> [<apk> ...]
set -uo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=android-tool.sh
source "$here/android-tool.sh"
[ "$#" -ge 1 ] || { echo "Nutzung: $0 <apk>..." >&2; exit 2; }
ZIPALIGN=$(android_tool zipalign) || exit 2
READELF=$(command -v llvm-readelf || command -v readelf || true)
[ -n "$READELF" ] || { echo "::error::readelf nicht gefunden"; exit 2; }
fail=0
for apk in "$@"; do
  echo "=== $apk ==="
  if "$ZIPALIGN" -c -P 16 -v 4 "$apk" > "${TMPDIR:-/tmp}/zipalign.log" 2>&1; then
    echo "ZIP-Ausrichtung (16 KB): OK"
  else
    grep -i 'lib/.*\.so' "${TMPDIR:-/tmp}/zipalign.log" | grep -iv 'OK' | head -20
    # Nur Pflicht-ABIs führen zum Fehler; v7/x86 bleiben Warnung.
    if grep -E 'lib/(arm64-v8a|x86_64)/.*\(BAD' "${TMPDIR:-/tmp}/zipalign.log" > /dev/null; then
      echo "::error::ZIP-Ausrichtung arm64-v8a/x86_64 in $apk nicht 16-KB-konform"; fail=1
    else
      echo "::warning::zipalign meldet Abweichungen (nur nicht-pflichtige Einträge/ABIs) in $apk"
    fi
  fi
  dir=$(mktemp -d)
  unzip -q -o "$apk" 'lib/*' -d "$dir" 2>/dev/null || true
  found=0
  while IFS= read -r so; do
    found=1
    abi=$(basename "$(dirname "$so")")
    min=$("$READELF" -lW "$so" 2>/dev/null | awk '$1=="LOAD" {print $NF}' | while read -r a; do printf '%d\n' "$a"; done | sort -n | head -1)
    [ -n "$min" ] || { echo "::warning::$abi/$(basename "$so"): keine LOAD-Segmente lesbar"; continue; }
    if [ "$min" -ge 16384 ]; then
      echo "OK    $abi/$(basename "$so") align=$min"
    else
      case "$abi" in
        arm64-v8a|x86_64) echo "::error::$abi/$(basename "$so") LOAD-Alignment $min < 0x4000"; fail=1 ;;
        *) echo "::warning::$abi/$(basename "$so") LOAD-Alignment $min (< 16 KB, nur Warnung)" ;;
      esac
    fi
  done < <(find "$dir/lib" -name '*.so' 2>/dev/null | sort)
  [ "$found" -eq 1 ] || echo "Keine nativen Bibliotheken in $apk."
  rm -rf "$dir"
done
exit "$fail"
