#!/usr/bin/env bash
# Lädt die vorgebaute FFmpeg-AAR vom (unveränderlichen) Release-Tag aus app-mobile/libs/media3-decoder-ffmpeg.tag
# und prüft sie gegen die im Repository festgeschriebene SHA-256 (app-mobile/libs/media3-decoder-ffmpeg.sha256).
# Benötigt gh (GH_TOKEN) und GITHUB_REPOSITORY. Die Prüfsumme bleibt das Gate: weicht sie ab, schlägt der Lauf fehl.
set -euo pipefail
cd "$(dirname "$0")/.."
V="$(grep -oP '^media3 = "\K[^"]+' gradle/libs.versions.toml)"
TAG="$(tr -d '[:space:]' < app-mobile/libs/media3-decoder-ffmpeg.tag)"
gh release download "$TAG" --repo "$GITHUB_REPOSITORY" -p "media3-decoder-ffmpeg-$V.aar" -D app-mobile/libs --clobber
(cd app-mobile/libs && sha256sum -c media3-decoder-ffmpeg.sha256)
