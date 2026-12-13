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
tap_text() {
  local point
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/forma.xml > /dev/null
    adb exec-out cat /sdcard/forma.xml > "$out/current.xml"
    if point=$(python3 - "$out/current.xml" "$1" <<'PY'
import re,sys,xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).iter('node'):
    if n.get('text','').casefold() == sys.argv[2].casefold():
        x,y,z,w = map(int,re.findall(r'\d+',n.get('bounds')))
        print((x+z)//2,(y+w)//2)
        break
else: raise SystemExit(1)
PY
    ); then
      adb shell input tap $point
      return 0
    fi
  done
  echo "Could not find: $1" >&2; return 1
}
tap_text 'Control centre'
tap_text 'Configure this layout'
tap_text 'Dim Forma to 30%'
tap_text 'Apply to this layout'
adb shell uiautomator dump /sdcard/forma.xml > /dev/null
adb exec-out cat /sdcard/forma.xml > "$out/dim.xml"
grep -Fq 'Dim home' "$out/dim.xml"
tap_text 'Control centre'
tap_text 'Configure this layout'
tap_text 'Undo last change'
adb shell uiautomator dump /sdcard/forma.xml > /dev/null
adb exec-out cat /sdcard/forma.xml > "$out/restored.xml"
grep -Fq 'System brightness' "$out/restored.xml"
