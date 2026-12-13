#!/usr/bin/env bash
set -euo pipefail
out=forma/product/out-integrated/runtime
apk=forma/product/out-integrated/forma-integrated-test.apk
mkdir -p "$out"
trap 'adb logcat -d -t 1500 > "$out/logcat.txt" || true' EXIT
adb install "$apk"
adb shell cmd role add-role-holder --user 0 android.app.role.HOME com.placeholder.launcher
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee "$out/home-role.txt"
grep -Fq 'com.placeholder.launcher/.HomeActivity' "$out/home-role.txt"
show() {
  local key="$1" component="$2"
  adb shell am start -W -n "$component" | tee "$out/$key-start.txt"
  grep -q '^Status: ok' "$out/$key-start.txt"
  local cls="${component#*/}"
  for _ in 1 2 3 4; do
    adb shell dumpsys activity activities > "$out/$key-activity.txt"
    if grep -E 'topResumedActivity|mResumedActivity' "$out/$key-activity.txt" | grep -Fq "$cls"; then
      adb exec-out screencap -p > "$out/$key.png"
      return 0
    fi
    sleep 1
  done
  echo "Expected activity wasn't resumed: $component" >&2
  return 1
}
show original com.placeholder.launcher/.HomeActivity
show next com.placeholder.launcher/io.newmanventures.forma.FormaActivity
adb shell uiautomator dump /sdcard/forma-integrated.xml
adb exec-out cat /sdcard/forma-integrated.xml > "$out/next.xml"
grep -Fq 'Find apps' "$out/next.xml"
adb shell input keyevent KEYCODE_HOME
show original-return com.placeholder.launcher/.HomeActivity
(cd forma/product/out-integrated && sha256sum -c SHA256SUMS)
