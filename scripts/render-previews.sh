#!/usr/bin/env bash
# Rendert alle Compose-@Preview-Funktionen ohne Gerät/IDE über die Android CLI und prüft die Ergebnisse
# automatisch (scripts/preview_lint.py: Textüberlappung, horizontales Abschneiden, Touch-Ziele, Kontrast).
#
# Nutzung: scripts/render-previews.sh [--strict] [<build-referenz> …]
#   Build-Referenz = Gradle-Projektpfad, optional mit Variante nach „@“ (Android CLI 1.1, GradleProjectAndVariant):
#     :core:designsystem            Bibliothek (Variante debug)
#     :app-mobile@fossDebug         App mit Flavor (ohne @ wählt die CLI „debug“, das es hier nicht gibt;
#                                   „:app-mobile:fossDebug“ würde als Projektpfad gelesen)
#   Ohne Referenz: alle Module mit Previews.
# Ausgabe: build/previews/<modul>/ (PNG + Komponentenbaum-JSON) und build/previews/report.md.
# Ressourcen wie scripts/gradle-local.sh: kein Daemon, 2 Worker, begrenzter Heap, ein Build gleichzeitig.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

STRICT=""
if [ "${1:-}" = "--strict" ]; then STRICT="--strict"; shift; fi

DEFAULT_REFS=(
  :core:designsystem
  :feature:home
  :feature:livetv
  :feature:vod
  :feature:search
  :feature:settings
  :feature:player-ui
  :app-mobile@fossDebug
)
if [ "$#" -gt 0 ]; then REFS=("$@"); else REFS=("${DEFAULT_REFS[@]}"); fi

export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
export GRADLE_USER_HOME="$ROOT/.gradle-local"
export ANDROID_USER_HOME="$ROOT/.android-home"
RO="${C0RE_RO_DEP_CACHE:-$HOME/.cache/c0re-gradle/caches}"
if [ -d "$RO/modules-2" ]; then export GRADLE_RO_DEP_CACHE="$RO"; fi
ANDROID_CLI="${ANDROID_CLI:-$ANDROID_HOME/cmdline-tools/latest/bin/android}"

BUILD_ARGS=(
  --no-daemon --max-workers="${C0RE_GRADLE_WORKERS:-2}"
  "-Dorg.gradle.jvmargs=-Xmx${C0RE_GRADLE_HEAP:-2560m} -XX:MaxMetaspaceSize=768m -XX:+UseParallelGC -Dfile.encoding=UTF-8"
  -Pkotlin.compiler.execution.strategy=in-process
)

mkdir -p "$ROOT/.gradle"
exec 9>"$ROOT/.gradle/gradle-local.lock"
flock -n 9 || { echo "render-previews: es läuft bereits ein lokaler Build." >&2; exit 3; }

OUT="$ROOT/build/previews"
rm -rf "$OUT"
mkdir -p "$OUT"
for ref in "${REFS[@]}"; do
  name="${ref#:}"; name="${name//:/_}"
  if ! "$ANDROID_CLI" preview list "$ref" -- "${BUILD_ARGS[@]}" > "$OUT/$name.list.log" 2>&1; then
    echo "render-previews: Build/Liste fehlgeschlagen ($ref), siehe $OUT/$name.list.log" >&2
    grep -E '^e: ' "$OUT/$name.list.log" | head -5 >&2 || true
    exit 1
  fi
  mapfile -t fqns < <(grep -E '^[a-z][A-Za-z0-9_.]*\.[A-Z][A-Za-z0-9_]*$' "$OUT/$name.list.log" || true)
  if [ "${#fqns[@]}" -eq 0 ]; then
    echo "render-previews: $ref – keine Previews (Log: $OUT/$name.list.log)"
    continue
  fi
  args=()
  for f in "${fqns[@]}"; do args+=("--fqn=$f"); done
  echo "render-previews: $ref – ${#fqns[@]} Preview-Funktionen"
  "$ANDROID_CLI" preview render "$ref" --component-tree -o "$OUT/$name" "${args[@]}" -- "${BUILD_ARGS[@]}" \
    > "$OUT/$name.render.log" 2>&1 || { echo "render-previews: Rendern fehlgeschlagen ($ref), siehe $OUT/$name.render.log" >&2; exit 1; }
done

python3 -I "$ROOT/scripts/preview_lint.py" "$OUT" --report "$OUT/report.md" $STRICT
echo "render-previews: Bericht $OUT/report.md"
