#!/usr/bin/env bash
set -euo pipefail
mkdir -p forma-smoke
pkg=com.placeholder.launcher
exercise() {
  local tag="$1" apk="$2"
  adb install "$apk" | tee "forma-smoke/$tag-install.txt"
  grep -qx 'Success' "forma-smoke/$tag-install.txt"
  adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME "$pkg" | tee "forma-smoke/$tag-home-handler.txt"
  grep -F "$pkg/.HomeActivity" "forma-smoke/$tag-home-handler.txt"
  adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$pkg"
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee "forma-smoke/$tag-home-role.txt"
  grep -F "$pkg/.HomeActivity" "forma-smoke/$tag-home-role.txt"
  adb shell input keyevent KEYCODE_HOME
  for i in 1 2 3; do
    adb shell am start -W -S -a android.intent.action.MAIN -c android.intent.category.HOME -n "$pkg/.HomeActivity" | tee "forma-smoke/$tag-start-$i.txt"
    grep -q '^Status: ok' "forma-smoke/$tag-start-$i.txt"
    grep -Eq '^TotalTime: [0-9]+' "forma-smoke/$tag-start-$i.txt"
  done
  adb shell dumpsys activity activities | grep -F 'topResumedActivity' > "forma-smoke/$tag-resumed.txt"
  grep -F "$pkg/.HomeActivity" "forma-smoke/$tag-resumed.txt"
  adb exec-out screencap -p > "forma-smoke/$tag-home.png"
  adb shell dumpsys meminfo "$pkg" > "forma-smoke/$tag-meminfo.txt"
  adb uninstall "$pkg"
}
trap 'adb logcat -d -t 1400 > forma-smoke/logcat.txt || true' EXIT
exercise original forma/baseline/original.apk
exercise recovery forma-out/forma-roundtrip-test.apk
