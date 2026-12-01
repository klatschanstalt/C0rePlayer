#!/usr/bin/env bash
# Ressourcenbegrenzter lokaler Gradle-Aufruf für den VPS (7 GB RAM, 4 Kerne, geteilt mit anderen Diensten).
# Regeln: CLAUDE.md §0/§3 – kein Daemon, isolierter GRADLE_USER_HOME, nie mehrere Builds parallel,
# keine lokalen R8-Release-Builds (Release-Artefakte kommen aus der CI).
#
# Nutzung: scripts/gradle-local.sh <tasks/args …>
# Optional: C0RE_GRADLE_HEAP (Default 2560m), C0RE_GRADLE_WORKERS (Default 2),
#           C0RE_RO_DEP_CACHE (read-only Abhängigkeits-Cache, Default: gemeinsamer Cache falls vorhanden).
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

export GRADLE_USER_HOME="$ROOT/.gradle-local"
export ANDROID_USER_HOME="$ROOT/.android-home"
: "${ANDROID_HOME:=/opt/android-sdk}"
export ANDROID_HOME

# Gemeinsamer Cache wird ausschließlich gelesen (Gradle schreibt nie in GRADLE_RO_DEP_CACHE);
# fehlende Artefakte landen im isolierten .gradle-local.
RO="${C0RE_RO_DEP_CACHE:-$HOME/.cache/c0re-gradle/caches}"
if [ -d "$RO/modules-2" ]; then export GRADLE_RO_DEP_CACHE="$RO"; fi

# Release-/R8-Tasks lokal blockieren (Serverabsturz, siehe CLAUDE.md §3). Dry-Run (-m) führt nichts aus und
# ist erlaubt (Configuration-Cache-Prüfung der Release-Taskgraphen).
DRY=0
for a in "$@"; do case "$a" in -m|--dry-run) DRY=1 ;; esac; done
for a in "$@"; do
  [ "$DRY" = 1 ] && break
  case "$a" in
    build|:*:build|assemble|*assemble*Release*|*bundle*Release*|*package*Release*|*minify*Release*|*Benchmark*|*benchmark*)
      if [ "${C0RE_ALLOW_RELEASE:-0}" != "1" ]; then
        echo "gradle-local: '$a' ist lokal gesperrt (Release/R8). Artefakt aus der CI verwenden." >&2
        exit 2
      fi ;;
  esac
done

# Nur ein lokaler Build gleichzeitig.
exec 9>"$ROOT/.gradle/gradle-local.lock"
flock -n 9 || { echo "gradle-local: es läuft bereits ein lokaler Build." >&2; exit 3; }

HEAP="${C0RE_GRADLE_HEAP:-2560m}"
WORKERS="${C0RE_GRADLE_WORKERS:-2}"

exec nice -n 10 ./gradlew --no-daemon \
  --max-workers="$WORKERS" \
  -Dorg.gradle.jvmargs="-Xmx$HEAP -XX:MaxMetaspaceSize=768m -XX:+UseParallelGC -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  "$@"
