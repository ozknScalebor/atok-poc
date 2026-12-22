#!/usr/bin/env bash
# Installs the APK on a running emulator, starts the app and fails if it crashes within 20 s.
set -euo pipefail
APK="${1:?apk path}"
PKG=dev.atok.field
adb wait-for-device
adb install -r -g "$APK"
adb logcat -c
adb shell am start -W -n "$PKG/dev.atok.mobile.android.MainActivity"
sleep 20
adb exec-out screencap -p > smoke-screenshot.png || true
if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $PKG" -A 20; then
  echo "App crashed"; exit 1
fi
adb shell pidof "$PKG" >/dev/null || { echo "App is not running"; exit 1; }
echo "Smoke test passed"
