#!/usr/bin/env bash
# Geräte-Journeys auf einem (CI-)Emulator – ergänzt den Start-Smoke (release-gate-emulator.sh) um echte Bedienung.
#   phone: Onboarding per Touch, Suche per Deep Link, Bildschirmtastatur (IME sichtbar, Texteingabe, Ausblenden),
#          Drehung, Kaltstartzeiten (am start -W), Perfetto-Systemtrace, Frame-Statistik (gfxinfo)
#   tv:    Leanback-Launcher-Eintrag, D-Pad-Fokus (Startfokus, Fokuswechsel, Auswahl per DPAD_CENTER), Zurück-Taste
# Nicht abdeckbar im Emulator: Cast (kein Empfänger), Multicast-UDP (Emulator-NAT leitet kein Multicast weiter).
#
# Nutzung: scripts/device-journeys.sh <phone|tv> <apk> <ausgabeverzeichnis>
# Ergebnis: <ausgabe>/journey.md (Schritte mit ✅/❌), Screenshots, UI-Dumps, Trace; Exit 1 bei fehlgeschlagenem Schritt.
set -uo pipefail
MODE="$1"; APK="$2"; OUT="$3"
PKG=com.c0replayer.mobile
HERE="$(cd "$(dirname "$0")" && pwd)"
mkdir -p "$OUT"
REPORT="$OUT/journey.md"
FAIL=0
echo "# Journey: $MODE ($(basename "$APK"))" > "$REPORT"

ok()   { echo "- ✅ $*" | tee -a "$REPORT"; }
bad()  { echo "- ❌ $*" | tee -a "$REPORT"; FAIL=1; }
info() { echo "  - $*" | tee -a "$REPORT"; }
# Dateiname aus Zeitstempel: dump() läuft in $(…)-Subshells, ein Zähler würde dort nicht hochzählen.
dump() { local f; f="$OUT/ui-$(date +%s%N | cut -c1-13)-$1.xml"; adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; adb pull /sdcard/ui.xml "$f" > /dev/null 2>&1; echo "$f"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null; }
find_ui() { python3 -I "$HERE/ui_find.py" "$@"; }
idle() { sleep "${1:-2}"; }
alive() { adb shell pidof "$PKG" > /dev/null 2>&1; }
ime_shown() { adb shell dumpsys input_method | grep -qE 'mInputShown=true|isInputViewShown=true'; }

adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard > /dev/null 2>&1
# System-ANR-Dialoge des Emulators (z. B. „Pixel Launcher isn't responding“) würden die App verdecken.
adb shell settings put global hide_error_dialogs 1 > /dev/null 2>&1; idle 5
adb uninstall "$PKG" > /dev/null 2>&1
adb install -g "$APK" > "$OUT/install.txt" 2>&1 && ok "Installation" || { bad "Installation"; cat "$OUT/install.txt"; exit 1; }
adb logcat -c

journey_phone() {
  adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; idle 6
  local ui; ui="$(dump onboarding)"
  if find_ui "$ui" text "Later" > /dev/null; then ok "Onboarding erscheint beim ersten Start (leere App, BYOC)"; else bad "Onboarding nicht sichtbar"; fi
  shot 01-onboarding
  local later; later="$(find_ui "$ui" text "Later")" && adb shell input tap $later; idle 3
  ui="$(dump home)"
  if find_ui "$ui" text "Later" > /dev/null; then bad "Onboarding schließt nicht per Touch (Later)"; else ok "Onboarding per Touch geschlossen"; fi
  shot 02-home

  # Bildschirmtastatur: Suche über Deep Link öffnen, Feld antippen, IME prüfen, tippen, ausblenden.
  adb shell am start -a android.intent.action.VIEW -d "c0replayer://search" "$PKG" > /dev/null 2>&1; idle 3
  ui="$(dump search)"
  local field; field="$(find_ui "$ui" class android.widget.EditText)"
  if [ -n "$field" ]; then
    ok "Suche per Deep Link geöffnet, Textfeld vorhanden"
    adb shell input tap $field; idle 2
    if ime_shown; then ok "Bildschirmtastatur erscheint beim Antippen"; else bad "Bildschirmtastatur erscheint nicht"; fi
    adb shell input text "c0retest"; idle 2
    ui="$(dump search-typed)"; shot 03-search-ime
    local value; value="$(find_ui "$ui" value android.widget.EditText)"
    if [[ "$value" == *c0retest* ]]; then ok "Texteingabe über IME im Feld angekommen"; else bad "Texteingabe fehlt (Feld: '$value')"; fi
    adb shell input keyevent KEYCODE_BACK; idle 2
    if ime_shown; then bad "Tastatur bleibt nach Zurück sichtbar"; else ok "Zurück blendet die Tastatur aus"; fi
  else
    bad "Suchfeld nicht gefunden"
  fi

  # Glas-Dialog mit Textfeldern (PIN festlegen): unterstes Feld antippen, es muss oberhalb der Tastatur bleiben.
  adb shell input keyevent KEYCODE_BACK; idle 1
  local nav pin i
  nav="$(find_ui "$(dump settings-nav)" text "Settings")" && adb shell input tap $nav; idle 3
  # Übersicht → Bereich „Parental controls“ (zweistufige Einstellungen).
  nav="$(find_ui "$(dump settings-overview)" text "Parental controls")" && adb shell input tap $nav; idle 3
  for i in 1 2 3 4 5 6 7 8; do
    pin="$(find_ui "$(dump "settings-$i")" text "Set PIN")" && break
    adb shell input swipe 540 1800 540 900 400; idle 1
  done
  if [ -n "${pin:-}" ]; then
    adb shell input tap $pin; idle 2
    local repeat_field h b
    repeat_field="$(find_ui "$(dump pin-dialog)" text "Repeat new PIN")"
    if [ -n "$repeat_field" ]; then
      adb shell input tap $repeat_field; idle 2
      shot 05-pin-dialog-ime
      ui="$(dump pin-dialog-ime)"
      h="$(adb shell wm size | tr -d '\r' | awk -F'x' 'NR==1{print $NF}')"
      b="$(find_ui "$ui" focused | sed -E 's/.*\]\[[0-9]+,([0-9]+)\]$/\1/')"
      if ime_shown && [ -n "$b" ] && [ "$b" -le $((h * 62 / 100)) ]; then
        ok "Glas-Dialog: fokussiertes PIN-Feld bleibt über der Tastatur (Unterkante $b von $h px)"
      else
        bad "Glas-Dialog: PIN-Feld evtl. von der Tastatur verdeckt (Unterkante ${b:-?} von ${h:-?} px, IME $(ime_shown && echo sichtbar || echo nicht sichtbar))"
      fi
      adb shell input keyevent KEYCODE_BACK; idle 1; adb shell input keyevent KEYCODE_BACK; idle 1
    else
      bad "PIN-Dialog ohne Feld \"Repeat new PIN\""
    fi
  else
    bad "Eintrag \"Set PIN\" in den Einstellungen nicht gefunden"
  fi

  # Drehung bei laufender App (configChanges: Activity bleibt bestehen).
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation 1; idle 3; shot 04-landscape
  alive && ok "Querformat ohne Absturz" || bad "App nach Drehung beendet"
  adb shell settings put system user_rotation 0; idle 2

  # Kaltstart (5 Läufe) – Median von TotalTime.
  local times=() t
  for _ in 1 2 3 4 5; do
    adb shell am force-stop "$PKG"; idle 1
    t="$(adb shell am start -W -n "$PKG/.MainActivity" 2>/dev/null | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}')"
    [ -n "$t" ] && times+=("$t")
    idle 2
  done
  if [ "${#times[@]}" -gt 0 ]; then
    ok "Kaltstart: $(printf '%s\n' "${times[@]}" | sort -n | awk '{a[NR]=$1} END{print "Median " a[int((NR+1)/2)] " ms, Min " a[1] " ms, Max " a[NR] " ms (" NR " Läufe)"}')"
  else
    bad "Kaltstartzeit nicht messbar"
  fi

  # Kaltstart mit kompiliertem Baseline-Profil (wie nach Play-Installation/Hintergrund-Dexopt).
  adb shell cmd package compile -f -m speed-profile "$PKG" > "$OUT/compile.txt" 2>&1
  times=()
  for _ in 1 2 3 4 5; do
    adb shell am force-stop "$PKG"; idle 1
    t="$(adb shell am start -W -n "$PKG/.MainActivity" 2>/dev/null | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}')"
    [ -n "$t" ] && times+=("$t")
    idle 2
  done
  if [ "${#times[@]}" -gt 0 ]; then
    ok "Kaltstart mit speed-profile: $(printf '%s\n' "${times[@]}" | sort -n | awk '{a[NR]=$1} END{print "Median " a[int((NR+1)/2)] " ms, Min " a[1] " ms, Max " a[NR] " ms (" NR " Läufe)"}')"
  else
    bad "Kaltstartzeit mit speed-profile nicht messbar"
  fi

  # Perfetto-Systemtrace während Kaltstart + Scrollen (mit kompiliertem Profil), dazu Frame-Statistik.
  adb shell am force-stop "$PKG"
  adb shell perfetto --background --txt -o /data/misc/perfetto-traces/c0re.pftrace -c - > /dev/null 2>&1 <<'CFG'
buffers { size_kb: 65536 fill_policy: DISCARD }
data_sources { config { name: "linux.ftrace" ftrace_config {
  ftrace_events: "sched/sched_switch" ftrace_events: "power/suspend_resume" ftrace_events: "sched/sched_wakeup" ftrace_events: "sched/sched_waking"
  ftrace_events: "task/task_newtask" ftrace_events: "task/task_rename" ftrace_events: "sched/sched_process_exit"
  atrace_categories: "am" atrace_categories: "wm" atrace_categories: "gfx" atrace_categories: "view"
  atrace_categories: "dalvik" atrace_categories: "input" atrace_apps: "com.c0replayer.mobile" } } }
data_sources { config { name: "linux.process_stats" process_stats_config { scan_all_processes_on_start: true proc_stats_poll_ms: 1000 } } }
duration_ms: 15000
CFG
  idle 1
  adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; idle 4
  local settings; settings="$(find_ui "$(dump perf-home)" text "Settings")" && adb shell input tap $settings; idle 3
  adb shell dumpsys gfxinfo "$PKG" reset > /dev/null 2>&1
  for _ in 1 2 3; do adb shell input swipe 540 1600 540 600 300; idle 1; adb shell input swipe 540 600 540 1600 300; idle 1; done
  adb shell dumpsys gfxinfo "$PKG" > "$OUT/gfxinfo.txt" 2>&1
  sleep 8
  adb pull /data/misc/perfetto-traces/c0re.pftrace "$OUT/c0re.pftrace" > /dev/null 2>&1
  if [ -s "$OUT/c0re.pftrace" ]; then ok "Perfetto-Trace aufgenommen ($(du -k "$OUT/c0re.pftrace" | cut -f1) KB)"; else bad "Perfetto-Trace fehlt"; fi
  local frames janky
  frames="$(awk -F': ' '/Total frames rendered/{print $2; exit}' "$OUT/gfxinfo.txt")"
  janky="$(awk -F': ' '/Janky frames:/{print $2; exit}' "$OUT/gfxinfo.txt")"
  info "Frames beim Scrollen: ${frames:-?}, davon ruckelnd: ${janky:-?} (Emulator ohne GPU, nur Richtwert)"
}

journey_tv() {
  if adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER "$PKG" | grep -q "$PKG/"; then
    ok "Leanback-Launcher-Eintrag vorhanden"
  else
    bad "Kein Leanback-Launcher-Eintrag"
  fi
  adb shell monkey -p "$PKG" -c android.intent.category.LEANBACK_LAUNCHER 1 > /dev/null 2>&1; idle 6
  shot 01-tv-start
  # Onboarding nur per D-Pad: bis "Later" fokussiert ist navigieren, dann DPAD_CENTER.
  local ui f i
  ui="$(dump tv-onboarding)"
  if find_ui "$ui" text "Later" > /dev/null; then
    for i in $(seq 1 12); do
      f="$(find_ui "$(dump tv-focus)" focused)"
      [[ "$f" == Later\|* ]] && break
      case $((i % 3)) in 0) adb shell input keyevent KEYCODE_DPAD_LEFT ;; *) adb shell input keyevent KEYCODE_DPAD_DOWN ;; esac
      idle 1
    done
    if [[ "$f" == Later\|* ]]; then
      ok "Later per D-Pad fokussierbar"
      adb shell input keyevent KEYCODE_DPAD_CENTER; idle 3
      if find_ui "$(dump tv-after-onboarding)" text "Later" > /dev/null; then bad "DPAD_CENTER schließt Onboarding nicht"; else ok "Onboarding per DPAD_CENTER geschlossen"; fi
    else
      bad "Later per D-Pad nicht erreichbar (letzter Fokus: ${f:-keiner})"
    fi
  fi
  shot 02-tv-home
  f="$(find_ui "$(dump tv-home)" focused)"
  if [ -n "$f" ]; then ok "Startfokus vorhanden: ${f%%|*}"; else bad "Kein Startfokus auf dem Startbildschirm"; fi
  local seen=("$f")
  for key in DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_RIGHT DPAD_UP; do
    adb shell input keyevent "KEYCODE_$key"; idle 1
    seen+=("$(find_ui "$(dump "tv-$key")" focused)")
  done
  local distinct; distinct="$(printf '%s\n' "${seen[@]}" | grep -v '^$' | sort -u | wc -l)"
  if [ "$distinct" -ge 3 ]; then ok "D-Pad bewegt den Fokus ($distinct verschiedene Ziele)"; else bad "D-Pad bewegt den Fokus kaum ($distinct Ziele)"; fi
  printf '%s\n' "${seen[@]}" | sed 's/^/    Fokus: /' >> "$REPORT"
  shot 03-tv-focus
  adb shell input keyevent KEYCODE_BACK; idle 2
  alive && ok "Zurück-Taste ohne Absturz" || info "App nach Zurück beendet (oberste Ebene, erwartet)"
}

"journey_$MODE"

adb logcat -d -b crash > "$OUT/crash.txt" 2>&1
adb logcat -d > "$OUT/logcat.txt" 2>&1
if grep -q "$PKG" "$OUT/crash.txt"; then bad "Absturz im Crash-Log"; else ok "Kein Absturz im Crash-Log"; fi
if grep -qE "ANR in $PKG" "$OUT/logcat.txt"; then bad "ANR im Log"; else ok "Kein ANR"; fi
exit "$FAIL"
