#!/usr/bin/env bash
# Updater-Ende-zu-Ende auf dem Emulator (läuft innerhalb von android-emulator-runner).
# Nutzung: android-update-e2e.sh <alt.apk> <neu.apk> <neueVersion> [ausgabeordner]
# Ablauf: lokaler Fake-Release-Server (nur 127.0.0.1, per `adb reverse` erreichbar) -> alt.apk installieren ->
# Debug-Property setzen -> Debug-Activity startet Update-Prüfung/Download/Installation -> Systemdialog per
# uiautomator bestätigen -> Version prüfen. Die APKs müssen Debug-Builds (Paket com.c0replayer.mobile.debug) mit
# gleicher Signatur sein; Testhaken existieren nur dort. Ausgabe "RESULT: OK" bei Erfolg, sonst Exit 1.
set -uo pipefail
OLD="${1:?alt.apk}"; NEW="${2:?neu.apk}"; VERSION="${3:?neueVersion}"; OUT="${4:-update-e2e-results}"
PKG="${C0RE_PKG:-com.c0replayer.mobile.debug}"
ASSET="${C0RE_ASSET:-C0rePlayer-android-foss.apk}"   # entspricht UpdatePolicy.ASSET_FOSS (play: C0rePlayer-android.apk)
ACTIVITY="$PKG/com.c0replayer.mobile.e2e.UpdateE2EActivity"
TAGS="C0reUpdateE2E"
mkdir -p "$OUT"; OUT="$(cd "$OUT" && pwd)"
REL="$OUT/release"; mkdir -p "$REL"
log() { echo "$*" | tee -a "$OUT/result.txt"; }
: > "$OUT/result.txt"

PORT="$(python3 -c 'import socket;s=socket.socket();s.bind(("127.0.0.1",0));print(s.getsockname()[1]);s.close()')"
SERVER_PID=""
cleanup() {
  [ -n "$SERVER_PID" ] && kill "$SERVER_PID" 2>/dev/null
  adb reverse --remove "tcp:$PORT" >/dev/null 2>&1
  adb shell setprop debug.c0re.updateApi "" >/dev/null 2>&1
}
trap cleanup EXIT

fail() {
  log "FEHLER: $*"
  adb logcat -d -s "$TAGS" > "$OUT/logcat-updater.txt" 2>&1
  adb logcat -d > "$OUT/logcat-full.txt" 2>&1
  adb exec-out screencap -p > "$OUT/screenshot-fail.png" 2>/dev/null
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/ui-fail.xml" >/dev/null 2>&1
  adb shell dumpsys package "$PKG" 2>/dev/null | grep -E "versionCode|versionName|installerPackageName" > "$OUT/package-fail.txt"
  echo "--- logcat (Updater-Tags / Installer, gefiltert) ---"
  grep -E "C0reUpdateE2E|PackageInstaller|AppUpdater|AndroidRuntime" "$OUT/logcat-full.txt" | tail -40
  echo "RESULT: FAIL"
  exit 1
}

# --- Fake-Release (Pfadschema aus UpdateChecker: /repos/<REPO>/releases/latest; Asset-Namen wie UpdatePolicy) ---
cp "$NEW" "$REL/$ASSET"
( cd "$REL" && sha256sum "$ASSET" > SHA256SUMS )
SIZE="$(stat -c %s "$REL/$ASSET")"
cat > "$OUT/server.py" <<PY
import http.server, json, os, sys
PORT = int(sys.argv[1]); REL = sys.argv[2]
BASE = "http://127.0.0.1:%d" % PORT
def assets():
    out = []
    for n in sorted(os.listdir(REL)):
        out.append({"name": n, "browser_download_url": BASE + "/dl/" + n, "size": os.path.getsize(os.path.join(REL, n))})
    return out
class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, fmt, *a):
        sys.stderr.write("%s\n" % (fmt % a))
    def do_GET(self):
        if self.path == "/repos/klatschanstalt/C0rePlayer/releases/latest":
            body = json.dumps({"tag_name": "v$VERSION", "name": "v$VERSION", "body": "Updater-E2E-Testrelease",
                               "html_url": BASE + "/release", "assets": assets()}).encode()
            ctype = "application/json"
        elif self.path.startswith("/dl/") and os.path.isfile(os.path.join(REL, os.path.basename(self.path))):
            body = open(os.path.join(REL, os.path.basename(self.path)), "rb").read()
            ctype = "application/octet-stream"
        else:
            self.send_response(404); self.end_headers(); return
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)
http.server.ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
PY
python3 -I "$OUT/server.py" "$PORT" "$REL" > "$OUT/server.log" 2>&1 &
SERVER_PID=$!
sleep 1
curl -fsS "http://127.0.0.1:$PORT/repos/klatschanstalt/C0rePlayer/releases/latest" > "$OUT/release.json" || fail "Fake-Release-Server antwortet nicht"
log "Fake-Release-Server auf 127.0.0.1:$PORT (Asset $ASSET, $SIZE Bytes)"

adb wait-for-device
adb reverse "tcp:$PORT" "tcp:$PORT" || fail "adb reverse fehlgeschlagen"

# --- Alte Version installieren (Installer ist die Shell, kein Store -> Updater aktiv) ---
adb uninstall "$PKG" >/dev/null 2>&1
adb install -g "$OLD" > "$OUT/install-old.txt" 2>&1 || { cat "$OUT/install-old.txt"; fail "Installation der alten APK"; }
version_info() { adb shell dumpsys package "$PKG" | tr -d '\r' | grep -E "^\s*(versionName|versionCode)=" | tr -s ' ' | head -2 | tr '\n' ' '; }
BEFORE="$(version_info)"
log "vorher: $BEFORE"
# Updater darf "Unbekannte Apps installieren" (sonst öffnet er nur die Systemeinstellung).
adb shell appops set "$PKG" REQUEST_INSTALL_PACKAGES allow >/dev/null 2>&1
adb shell setprop debug.c0re.updateApi "http://127.0.0.1:$PORT" || fail "setprop fehlgeschlagen"

adb shell am force-stop "$PKG"
adb logcat -c
adb shell am start -n "$ACTIVITY" > "$OUT/am-start.txt" 2>&1 || { cat "$OUT/am-start.txt"; fail "Debug-Activity nicht startbar"; }

# --- Systemdialog bestätigen und auf neue Version warten ---
tap_confirm() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/ui.xml "$OUT/ui-last.xml" >/dev/null 2>&1 || return 1
  python3 -I - "$OUT/ui-last.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(1)
wanted = ["aktualisieren", "update", "installieren", "install", "trotzdem installieren", "install anyway", "weiter", "continue", "ok"]
best = None
for n in root.iter("node"):
    text = (n.get("text") or "").strip().lower()
    pkg = n.get("package") or ""
    if text in wanted and "installer" in pkg:
        rank = wanted.index(text)
        if best is None or rank < best[0]:
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds") or "")
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                best = (rank, (x1 + x2) // 2, (y1 + y2) // 2, text)
if best is None:
    sys.exit(1)
print("%d %d %s" % (best[1], best[2], best[3]))
PY
}

OK=0
for i in $(seq 1 60); do
  cur="$(version_info)"
  if echo "$cur" | grep -q "versionName=$VERSION"; then OK=1; break; fi
  if hit="$(tap_confirm)"; then
    set -- $hit
    log "Dialog gefunden, tippe '$3' bei $1,$2 (Versuch $i)"
    adb shell input tap "$1" "$2"
    adb exec-out screencap -p > "$OUT/screenshot-dialog-$i.png" 2>/dev/null
  fi
  sleep 3
done
adb logcat -d -s "$TAGS" > "$OUT/logcat-updater.txt" 2>&1
adb logcat -d > "$OUT/logcat-full.txt" 2>&1
[ "$OK" = 1 ] || fail "Version nach 180 s nicht aktualisiert (aktuell: $(version_info))"

AFTER_INFO="$(adb shell dumpsys package "$PKG" | tr -d '\r' | grep -E "^\s*(versionName|versionCode)=" | tr -s ' ' | head -2)"
log "nachher: $(echo "$AFTER_INFO" | tr '\n' ' ')"
echo "$AFTER_INFO" | grep -q "versionName=$VERSION" || fail "versionName stimmt nicht"
grep -q "E2E_STATUS Available $VERSION" "$OUT/logcat-updater.txt" || log "Hinweis: Status 'Available $VERSION' nicht im logcat (App-Prozess evtl. früh beendet)"
# versionCode muss größer sein als vorher
OLD_CODE="$(echo "$BEFORE" | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p')"
NEW_CODE="$(echo "$AFTER_INFO" | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p')"
[ -n "$OLD_CODE" ] && [ -n "$NEW_CODE" ] && [ "$NEW_CODE" -gt "$OLD_CODE" ] || fail "versionCode nicht gestiegen ($OLD_CODE -> $NEW_CODE)"
echo "RESULT: OK" | tee -a "$OUT/result.txt"
