#!/usr/bin/env bash
# Gibt den Tag des Vorgänger-Releases aus (kein Draft/Pre-Release, nur Tags v<major>.<minor>.<patch>, ungleich $1).
# Nutzung: GH_TOKEN=... scripts/previous-release.sh [aktueller-tag]
set -euo pipefail
cur="${1:-}"
gh release list --repo "$GITHUB_REPOSITORY" --exclude-drafts --exclude-pre-releases --limit 50 --json tagName,publishedAt \
  --jq '[.[] | select(.tagName | test("^v[0-9]+\\.[0-9]+\\.[0-9]+$"))] | sort_by(.publishedAt) | reverse | .[].tagName' \
  | grep -vx "$cur" | head -1 || true
