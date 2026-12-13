#!/usr/bin/env bash
set -euo pipefail
out=forma/prototype/out/device
mkdir -p "$out"
trap 'adb logcat -d -t 1300 > "$out/logcat.txt" || true' EXIT
base=com.placeholder.launcher
pkg=io.newmanventures.forma.prototype
adb install forma/baseline/original.apk
adb install forma/prototype/out/forma-prototype.apk
adb shell pm path "$base" | grep '^package:'
adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$pkg"
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee "$out/home-role.txt"
grep -F "$pkg/.HomeActivity" "$out/home-role.txt"
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n "$pkg/.HomeActivity" | tee "$out/start.txt"
grep -q '^Status: ok' "$out/start.txt"
adb shell uiautomator dump /sdcard/forma.xml
adb exec-out cat /sdcard/forma.xml > "$out/home.xml"
grep -F 'Find apps' "$out/home.xml"
grep -F 'Layout: Everyday' "$out/home.xml"
grep -F 'Control centre' "$out/home.xml"
adb exec-out screencap -p > "$out/home.png"
adb shell pm path "$base" | grep '^package:'
