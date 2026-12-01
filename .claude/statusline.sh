#!/usr/bin/env bash
# Claude-Code-Statusline für C0rePlayer: Modell, Branch, freier Speicher, verfügbarer RAM, laufender lokaler Build.
# Liest das Statusline-JSON von stdin; nur schnelle, lesende Befehle (läuft bei jeder Aktualisierung).
input="$(cat)"
model="$(jq -r '.model.display_name // empty' <<<"$input" 2>/dev/null)"
dir="$(jq -r '.workspace.current_dir // empty' <<<"$input" 2>/dev/null)"
cd "${dir:-.}" 2>/dev/null || true
branch="$(git branch --show-current 2>/dev/null)"
disk="$(df -h --output=avail . 2>/dev/null | tail -1 | tr -d ' ')"
ram="$(free -g 2>/dev/null | awk 'NR==2{print $7}')"
build=""
if [ -f .gradle/gradle-local.lock ] && ! flock -n .gradle/gradle-local.lock true 2>/dev/null; then build=" · Gradle läuft"; fi
printf '%s · %s · Disk %s frei · RAM %s G frei%s' "${model:-Claude}" "${branch:-?}" "${disk:-?}" "${ram:-?}" "$build"
