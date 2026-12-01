#!/usr/bin/env bash
# Erzeugt aus einem AAB eine universelle APK (bundletool fest gepinnt, SHA-256-geprüft).
# Nutzung: scripts/bundletool-universal.sh <aab> <ausgabe.apk>
# Signiert wird nur, wenn C0RE_KEYSTORE_FILE/-PASSWORD/C0RE_KEY_ALIAS/C0RE_KEY_PASSWORD gesetzt sind.
set -euo pipefail
VERSION=1.17.2
SHA256=2d4ad908faea64047c1cc9cb747e6aa667c6ab192e09607bd16b67246a8cd6ae
aab="$1"; out="$2"
work=$(mktemp -d)
jar="$work/bundletool.jar"
curl -fsSL -o "$jar" "https://github.com/google/bundletool/releases/download/$VERSION/bundletool-all-$VERSION.jar"
echo "$SHA256  $jar" | sha256sum -c -
args=(build-apks --bundle="$aab" --output="$work/out.apks" --mode=universal)
if [ -n "${C0RE_KEYSTORE_FILE:-}" ]; then
  args+=(--ks="$C0RE_KEYSTORE_FILE" --ks-pass="pass:$C0RE_KEYSTORE_PASSWORD" --ks-key-alias="$C0RE_KEY_ALIAS" --key-pass="pass:$C0RE_KEY_PASSWORD")
fi
java -jar "$jar" "${args[@]}"
unzip -q -o "$work/out.apks" universal.apk -d "$work"
mv "$work/universal.apk" "$out"
rm -rf "$work"
