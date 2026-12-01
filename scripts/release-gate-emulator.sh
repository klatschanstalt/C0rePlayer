#!/usr/bin/env bash
# Läuft auf dem Emulator (android-emulator-runner). Nutzung: release-gate-emulator.sh <neue.apk> <vorgaenger.apk> <ausgabeordner>
# 1) optional Vorgänger installieren/starten, 2) neue APK per "adb install -r" darüber, 3) Start, Crash-Prüfung, UI-Smoke.
set -uo pipefail
NEW="$1"; PREV="$2"; OUT="$3"
PKG=com.c0replayer.mobile
mkdir -p "$OUT"
: > "$OUT/result.txt"
log() { echo "$*" | tee -a "$OUT/result.txt"; }

launch_and_check() {
  local label="$1"
  adb logcat -c
  adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
  sleep 10
  adb logcat -d > "$OUT/logcat-$label.txt" 2>&1
  adb logcat -d -b crash > "$OUT/crash-$label.txt" 2>&1
  if ! adb shell pidof "$PKG" > /dev/null 2>&1; then
    log "FEHLER [$label]: Prozess läuft nach 10 s nicht"; return 1
  fi
  if grep -q 'FATAL EXCEPTION' "$OUT/logcat-$label.txt" "$OUT/crash-$label.txt"; then
    log "FEHLER [$label]: FATAL EXCEPTION im logcat"; grep -h -A8 'FATAL EXCEPTION' "$OUT/logcat-$label.txt" | head -30 | tee -a "$OUT/result.txt"; return 1
  fi
  if grep -q "ANR in $PKG" "$OUT/logcat-$label.txt"; then
    log "FEHLER [$label]: ANR"; return 1
  fi
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui-$label.xml" > /dev/null 2>&1
  if grep -q "package=\"$PKG\"" "$OUT/ui-$label.xml" 2>/dev/null; then
    log "OK [$label]: Prozess läuft, kein Absturz, UI sichtbar"
  else
    log "FEHLER [$label]: App-UI im uiautomator-Dump nicht sichtbar"; return 1
  fi
}

adb wait-for-device
status=0
if [ -f "$PREV" ]; then
  adb install -g "$PREV" > "$OUT/install-prev.txt" 2>&1 || { cat "$OUT/install-prev.txt"; log "FEHLER: Installation Vorgänger"; exit 1; }
  launch_and_check prev || status=1
  adb shell am force-stop "$PKG"
  adb install -r -g "$NEW" > "$OUT/install-new.txt" 2>&1 || { cat "$OUT/install-new.txt"; log "FEHLER: Upgrade-Installation (adb install -r)"; exit 1; }
  log "Upgrade installiert"
else
  log "Kein Vorgänger: Frischinstallation"
  adb install -g "$NEW" > "$OUT/install-new.txt" 2>&1 || { cat "$OUT/install-new.txt"; log "FEHLER: Installation"; exit 1; }
fi
launch_and_check new || status=1
exit "$status"
