#!/usr/bin/env bash
# Release-Aufbewahrung: Es bleiben nur die KEEP (Standard 2) neuesten veröffentlichten Produkt-Releases bestehen.
#
# Produkt-Release = Tag vX.Y.Z, weder Draft noch Pre-Release. Pre-Releases (Toolchain-Builds wie libmpv/FFmpeg, die
# scripts/fetch-*.sh als Build-Eingabe laden) und Drafts werden nie angefasst. Gelöscht wird nur das Release samt
# Assets über die REST-API – Git-Tags und Commits bleiben erhalten.
#
# Nutzung (GH_TOKEN und GITHUB_REPOSITORY gesetzt):
#   scripts/release-retention.sh verify <tag>                  # neues Release vollständig, signiert, als Latest erreichbar?
#   scripts/release-retention.sh prune [--keep N] [--dry-run] [--expect-latest <tag>]
# Idempotent: ein zweiter Lauf löscht nichts mehr; bereits entfernte Releases (404) gelten als erledigt.
set -euo pipefail
cd "$(dirname "$0")/.."
repo="${GITHUB_REPOSITORY:?GITHUB_REPOSITORY fehlt}"
SIGNING_FPR=FF840C31127D19B79FA58540AA680D5E0E4B9FF5
KEYRING=packaging/linux/c0replayer-archive-keyring.asc
TAG_RE='^v[0-9]+\.[0-9]+\.[0-9]+$'

die() { echo "::error::$*" >&2; exit 1; }

# Veröffentlichte Produkt-Releases, neueste zuerst: "<published_at>\t<tag>\t<id>"
product_releases() {
  gh api --paginate "repos/$repo/releases?per_page=100" --jq \
    '.[] | select(.draft == false and .prerelease == false and (.tag_name | test("^v[0-9]+\\.[0-9]+\\.[0-9]+$")))
         | [.published_at, .tag_name, (.id | tostring)] | @tsv' | sort -r
}

latest_tag() { gh api "repos/$repo/releases/latest" --jq .tag_name; }

verify() {
  local tag="${1:?Tag fehlt}" tmp
  [[ "$tag" =~ $TAG_RE ]] || die "Kein Produkt-Tag: $tag"
  local meta; meta="$(gh api "repos/$repo/releases/tags/$tag")" || die "Release $tag nicht gefunden"
  [ "$(jq -r '.draft or .prerelease' <<<"$meta")" = false ] || die "$tag ist Draft oder Pre-Release"
  [ "$(latest_tag)" = "$tag" ] || die "releases/latest zeigt nicht auf $tag"

  tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' RETURN
  gh release download "$tag" --repo "$repo" -p SHA256SUMS -p SHA256SUMS.asc -D "$tmp"

  # Signatur mit dem öffentlichen Release-Schlüssel aus dem Repository (derselbe wie im Desktop-Updater).
  export GNUPGHOME="$tmp/gnupg"; mkdir -m 700 "$GNUPGHOME"
  gpg --batch --quiet --import "$KEYRING"
  gpg --batch --status-fd 1 --verify "$tmp/SHA256SUMS.asc" "$tmp/SHA256SUMS" 2>/dev/null \
    | grep -q "VALIDSIG $SIGNING_FPR" || die "SHA256SUMS.asc ist nicht gültig mit $SIGNING_FPR signiert"

  # Jede Datei aus SHA256SUMS muss als hochgeladenes Asset existieren und den Digest haben.
  local n=0 sum name digest state
  while read -r sum name; do
    name="${name#\*}"
    read -r state digest < <(jq -r --arg n "$name" \
      '.assets[] | select(.name == $n) | "\(.state) \(.digest // "")"' <<<"$meta") || die "Asset fehlt: $name"
    [ "$state" = uploaded ] || die "Asset unvollständig ($state): $name"
    if [ -n "$digest" ]; then
      [ "$digest" = "sha256:$sum" ] || die "Prüfsumme weicht ab: $name"
    else
      gh release download "$tag" --repo "$repo" -p "$name" -D "$tmp"
      echo "$sum  $tmp/$name" | sha256sum -c --quiet - || die "Prüfsumme weicht ab: $name"
      rm -f "$tmp/$name"
    fi
    n=$((n + 1))
  done < "$tmp/SHA256SUMS"
  [ "$n" -gt 0 ] || die "SHA256SUMS ist leer"

  # Öffentliche Downloadbarkeit über die stabilen latest-Links (Updater, APT/pacman-Quellen, README).
  curl -fsSLI -o /dev/null --retry 3 "https://github.com/$repo/releases/latest/download/SHA256SUMS" \
    || die "latest/download nicht erreichbar"
  echo "Release $tag verifiziert: $n Assets, Signatur gültig, Latest korrekt."
}

prune() {
  local keep=2 dry=0 expect=""
  while [ $# -gt 0 ]; do
    case "$1" in
      --keep) keep="${2:-}"; shift 2 ;;
      --dry-run) dry=1; shift ;;
      --expect-latest) expect="${2:-}"; shift 2 ;;
      *) die "Unbekannte Option: $1" ;;
    esac
  done
  [[ "$keep" =~ ^[1-9][0-9]*$ ]] || die "--keep muss eine Zahl >= 1 sein"

  local releases; releases="$(product_releases)"
  [ -n "$releases" ] || die "Keine veröffentlichten Produkt-Releases gefunden – Abbruch ohne Löschung"
  local newest; newest="$(head -1 <<<"$releases" | cut -f2)"
  if [ -n "$expect" ]; then
    [ "$newest" = "$expect" ] || die "Neuestes Release ist $newest, erwartet $expect – Abbruch ohne Löschung"
    [ "$(latest_tag)" = "$expect" ] || die "releases/latest zeigt nicht auf $expect – Abbruch ohne Löschung"
  fi

  echo "Behalten:"; head -n "$keep" <<<"$releases" | cut -f1,2 | sed 's/^/  /'
  local doomed; doomed="$(tail -n +"$((keep + 1))" <<<"$releases")"
  if [ -z "$doomed" ]; then echo "Nichts zu entfernen."; return 0; fi

  local published tag id
  while IFS=$'\t' read -r published tag id; do
    if [ "$dry" = 1 ]; then echo "  [dry-run] würde entfernen: $tag ($published)"; continue; fi
    if out="$(gh api -X DELETE "repos/$repo/releases/$id" 2>&1)"; then
      echo "  entfernt: $tag ($published), Tag bleibt erhalten"
    elif grep -q "HTTP 404" <<<"$out"; then
      echo "  bereits entfernt: $tag"
    else
      die "Löschen von $tag fehlgeschlagen: $out"
    fi
  done <<<"$doomed"

  if [ "$dry" = 0 ]; then
    local left; left="$(product_releases | wc -l)"
    [ "$left" -le "$keep" ] || die "Nach der Bereinigung noch $left Produkt-Releases"
    [ "$(latest_tag)" = "$newest" ] || die "Latest hat sich unerwartet geändert"
    echo "Ergebnis: $left Produkt-Release(s), Latest = $newest."
  fi
}

cmd="${1:-}"; shift || true
case "$cmd" in
  verify) verify "$@" ;;
  prune) prune "$@" ;;
  *) echo "Nutzung: $0 verify <tag> | prune [--keep N] [--dry-run] [--expect-latest <tag>]" >&2; exit 2 ;;
esac
