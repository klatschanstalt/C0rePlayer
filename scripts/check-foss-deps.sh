#!/usr/bin/env bash
# Bricht ab, wenn die Variante foss proprietäre Google-Abhängigkeiten (GMS, Firebase, Play-Dienste, Media3-Cast) enthält.
# Aufruf aus dem Repository-Root: scripts/check-foss-deps.sh
set -euo pipefail
cd "$(dirname "$0")/.."
FORBIDDEN='com\.google\.android\.gms|com\.google\.firebase|play-services|media3-cast'
status=0
for cfg in fossReleaseRuntimeClasspath fossReleaseCompileClasspath; do
  out="$(./gradlew :app-mobile:dependencies --configuration "$cfg" --no-daemon -q)"
  if grep -E "$FORBIDDEN" <<<"$out"; then
    echo "::error::Variante foss ($cfg) enthält verbotene Abhängigkeiten (siehe oben)."
    status=1
  else
    echo "foss ($cfg): sauber."
  fi
done
exit $status
