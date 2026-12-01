#!/usr/bin/env bash
# Ermittelt ein Build-Tools-Programm (apksigner, zipalign, aapt2, apkanalyzer ...) ohne hartkodierte Version.
# Nutzung: source scripts/android-tool.sh; TOOL=$(android_tool apksigner)
# Optional: ANDROID_BUILD_TOOLS_VERSION erzwingt eine Version (wird per sdkmanager nachinstalliert).
android_tool() {
  local name="$1" root="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}" ver="${ANDROID_BUILD_TOOLS_VERSION:-}"
  [ -n "$root" ] || { echo "ANDROID_HOME nicht gesetzt" >&2; return 1; }
  if [ -n "$ver" ] && [ ! -d "$root/build-tools/$ver" ]; then
    yes | "$root/cmdline-tools/latest/bin/sdkmanager" "build-tools;$ver" > /dev/null || true
  fi
  if [ -z "$ver" ]; then
    ver=$(ls "$root/build-tools" 2>/dev/null | grep -E '^[0-9]+(\.[0-9]+)*$' | sort -V | tail -1)
  fi
  local p="$root/build-tools/$ver/$name"
  if [ -x "$p" ]; then echo "$p"; return 0; fi
  p="$root/cmdline-tools/latest/bin/$name"
  if [ -x "$p" ]; then echo "$p"; return 0; fi
  echo "$name nicht gefunden (build-tools $ver)" >&2
  return 1
}
