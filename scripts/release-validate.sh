#!/usr/bin/env bash
# Release-Validierung (CP-08): Tag == versionName, versionCode > Vorgänger, Paket-ID, Signatur-Fingerabdruck.
# Nutzung: scripts/release-validate.sh <tag> <apk> [<vorgaenger-apk>]
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$here/android-tool.sh"
tag="$1"; apk="$2"; prev="${3:-}"
APKSIGNER=$(android_tool apksigner); AAPT2=$(android_tool aapt2)
err() { echo "::error::$*"; exit 1; }
badging() { "$AAPT2" dump badging "$1" | grep -m1 '^package:'; }
field() { sed -n "s/.* $2='\([^']*\)'.*/\1/p" <<<"$1"; }
digest() { "$APKSIGNER" verify --print-certs "$1" | grep -m1 'certificate SHA-256 digest' | awk '{print $NF}'; }

# Tag "-" (Probelauf ohne Tag): Tag aus versionName ableiten, Format wird trotzdem geprueft.
if [ "$tag" = "-" ]; then tag="v$(field "$(badging "$apk")" versionName)"; fi
[[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || err "Tag '$tag' entspricht nicht v<major>.<minor>.<patch>"
info=$(badging "$apk")
pkg=$(field "$info" name); vname=$(field "$info" versionName); vcode=$(field "$info" versionCode)
echo "Paket=$pkg versionName=$vname versionCode=$vcode"
[ "$pkg" = "com.c0replayer.mobile" ] || err "Paket-ID '$pkg' != com.c0replayer.mobile"
[ "v$vname" = "$tag" ] || err "Tag '$tag' != versionName 'v$vname'"
sha=$(digest "$apk"); [ -n "$sha" ] || err "APK nicht signiert"
echo "Zertifikat SHA-256: $sha"

expected=""
[ -f release/signing-cert.sha256 ] && expected=$(grep -Eio '[0-9a-f]{64}' release/signing-cert.sha256 | head -1 | tr 'A-F' 'a-f' || true)
if [ -n "$expected" ]; then
  [ "$sha" = "$expected" ] || err "Zertifikat $sha != erwarteter Fingerabdruck (release/signing-cert.sha256)"
  echo "Fingerabdruck entspricht release/signing-cert.sha256."
else
  echo "::warning::release/signing-cert.sha256 enthaelt keinen Fingerabdruck (Platzhalter); Fallback: Vergleich mit Vorgaenger-Release."
fi
if [ -n "$prev" ] && [ -f "$prev" ]; then
  pinfo=$(badging "$prev"); pcode=$(field "$pinfo" versionCode)
  psha=$(digest "$prev")
  echo "Vorgaenger: versionCode=$pcode Zertifikat=$psha"
  [ "$vcode" -gt "$pcode" ] || err "versionCode $vcode nicht groesser als Vorgaenger $pcode"
  [ "$sha" = "$psha" ] || err "Zertifikat weicht vom Vorgaenger-Release ab"
  if [ -z "$expected" ]; then
    echo "::notice::Fingerabdruck des letzten Releases fuer release/signing-cert.sha256: $psha"
  fi
else
  echo "Kein Vorgaenger-Release: Vergleich uebersprungen."
fi
