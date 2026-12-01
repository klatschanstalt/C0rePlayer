#!/usr/bin/env bash
# Sicherheits-QA ohne Doppel-Scans: jedes Werkzeug hat eine eigene Aufgabe.
#   1. Gradle-Export der tatsächlich aufgelösten Runtime-Abhängigkeiten (foss/play Release, inkl. transitiv)
#   2. CycloneDX 1.6 (scripts/sbom.py, inkl. nativer .so aus dem Release-APK) → SPDX 2.3 per Syft
#   3. Syft: Inventar des fertigen Release-APK (was tatsächlich ausgeliefert wird)
#   4. Grype: CVEs auf der Abhängigkeits-SBOM (primärer Schwachstellen-Scan)
#   5. Trivy: Gegenprüfung derselben SBOM mit anderer Advisory-Quelle (nur mit --cross-check)
#   6. gitleaks: Secrets in Git-Historie und Arbeitsverzeichnis (.gitleaks.toml)
# Datenbanken werden NICHT aktualisiert (vorhandene Grype-/Trivy-DB). Berichte: .qa/security/ (git-ignoriert).
#
# Nutzung: scripts/security-scan.sh [--cross-check] [--apk-dir <verzeichnis mit Release-APKs>]
#   Ohne --apk-dir: .qa/release/<neueste Version>/ (z. B. per `gh release download`).
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
OUT="$ROOT/.qa/security"
CROSS=0
APK_DIR=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --cross-check) CROSS=1 ;;
    --apk-dir) APK_DIR="$2"; shift ;;
    *) echo "Unbekannte Option: $1" >&2; exit 2 ;;
  esac
  shift
done
[ -n "$APK_DIR" ] || APK_DIR="$(find "$ROOT/.qa/release" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -V | tail -1)"
mkdir -p "$OUT"
VERSION="$(grep -oP 'versionName = "\K[^"]+' app-mobile/build.gradle.kts)"
FFMPEG_TAG="$(tr -d '[:space:]' < app-mobile/libs/media3-decoder-ffmpeg.tag 2>/dev/null || true)"

echo "== 1/6 Gradle: aufgelöste Abhängigkeiten"
scripts/gradle-local.sh -q --init-script scripts/sbom-deps.gradle.kts :app-mobile:exportReleaseDependencies

for variant in foss play; do
  apk=""
  case "$variant" in
    foss) apk="$(find "$APK_DIR" -maxdepth 1 -name '*foss*.apk' 2>/dev/null | head -1)" ;;
    play) apk="$(find "$APK_DIR" -maxdepth 1 -name '*.apk' ! -name '*foss*' 2>/dev/null | head -1)" ;;
  esac
  cdx="$OUT/c0replayer-$variant-$VERSION.cdx.json"
  echo "== 2/6 SBOM $variant (APK: ${apk:-keins})"
  python3 -I scripts/sbom.py --deps "app-mobile/build/sbom/${variant}Release-runtime.json" \
    ${apk:+--apk "$apk"} ${FFMPEG_TAG:+--ffmpeg-version "$FFMPEG_TAG"} --version "$VERSION" --out "$cdx"
  syft convert "$cdx" -o "spdx-json=$OUT/c0replayer-$variant-$VERSION.spdx.json" -q
  if [ -n "$apk" ]; then
    echo "== 3/6 Syft-Inventar $(basename "$apk")"
    syft scan "file:$apk" -o "cyclonedx-json=$OUT/apk-$variant-$VERSION.syft.cdx.json" -q
  fi
  echo "== 4/6 Grype $variant"
  GRYPE_DB_AUTO_UPDATE=false grype "sbom:$cdx" -o json --file "$OUT/grype-$variant.json" -q || true
  jq -r '"Grype \(.source.target.name? // "sbom"): \(.matches|length) Treffer " + ([.matches[].vulnerability.severity] | group_by(.) | map("\(.[0])=\(length)") | join(" "))' "$OUT/grype-$variant.json"
  if [ "$CROSS" = 1 ]; then
    echo "== 5/6 Trivy-Gegenprüfung $variant"
    trivy sbom --skip-db-update --skip-java-db-update --quiet --format json -o "$OUT/trivy-$variant.json" "$cdx" || true
    jq -r '"Trivy: \([.Results[]?.Vulnerabilities[]?] | length) Treffer"' "$OUT/trivy-$variant.json"
  fi
done

echo "== 6/6 gitleaks"
gitleaks git --no-banner --redact -c .gitleaks.toml -f json -r "$OUT/gitleaks-history.json" . || true
gitleaks dir --no-banner --redact -c .gitleaks.toml -f json -r "$OUT/gitleaks-worktree.json" --max-target-megabytes 5 . || true
echo "Berichte: $OUT"
