#!/usr/bin/env bash
# Führt einen Befehl aus und protokolliert Dauer sowie maximalen System-RAM-Verbrauch (MB, 2-s-Takt).
# Nutzung: scripts/measure.sh <logdatei> <befehl …>
set -uo pipefail
log="$1"; shift
start=$(date +%s)
"$@" > "$log" 2>&1 &
pid=$!
peak=0
while [ -d "/proc/$pid" ]; do
  used=$(free -m | awk 'NR==2{print $3}')
  [ "$used" -gt "$peak" ] && peak=$used
  sleep 2
done
wait "$pid"; rc=$?
echo "EXIT=$rc DAUER=$(( $(date +%s) - start ))s RAM_PEAK_SYSTEM_MB=$peak" | tee -a "$log"
exit "$rc"
