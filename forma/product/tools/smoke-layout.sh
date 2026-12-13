#!/usr/bin/env bash
set -euo pipefail
apk=forma/product/app/build/outputs/apk/debug/app-debug.apk
out=forma/product/app/build/reports/emulator
mkdir -p "$out"
trap 'adb logcat -d -t 1000 > "$out/logcat.txt" || true' EXIT
adb install forma/baseline/original.apk
adb install "$apk"
adb shell cmd role add-role-holder --user 0 android.app.role.HOME io.newmanventures.forma
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee "$out/home-role.txt"
grep -F 'io.newmanventures.forma/.FormaActivity' "$out/home-role.txt"
start() {
  adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n io.newmanventures.forma/.FormaActivity > "$out/start.txt"
  grep -q '^Status: ok' "$out/start.txt"
}
at() {
  local coords
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/forma-product.xml > /dev/null
    adb exec-out cat /sdcard/forma-product.xml > "$out/window.xml"
    if coords=$(python3 - "$out/window.xml" "$2" <<'PY'
import re,sys,xml.etree.ElementTree as ET
text = sys.argv[2].casefold()
for n in ET.parse(sys.argv[1]).iter('node'):
    if n.get('package') == 'io.newmanventures.forma' and text in n.get('text','').casefold():
        x,y,z,w = map(int,re.findall(r'\d+',n.get('bounds')))
        if z > x and w > y:
            print((x+z)//2,(y+w)//2); break
else: raise SystemExit(1)
PY
    ); then
      if [[ "$1" == tap ]]; then adb shell input tap $coords; fi
      return 0
    fi
  done
  echo "Screen did not show: $2" >&2
  return 1
}
start
at tap 'Layout: Everyday'
at tap 'Focus'
at seen 'Layout: Focus'
adb exec-out screencap -p > "$out/home.png"
at tap 'Control centre'
at tap 'Edit layout controls'
at tap 'Dim Forma to 30%'
at tap 'Apply to layout'
at seen 'Dim home'
adb shell am force-stop io.newmanventures.forma
start
at seen 'Layout: Focus'
at seen 'Dim home'
at tap 'Control centre'
at tap 'Edit layout controls'
at tap 'Undo change'
at seen 'System brightness'
at tap 'Find apps'
at seen 'Search installed apps'
adb shell input text 'zzformaunmatched13579'
at seen 'No matching apps.'
adb exec-out screencap -p > "$out/search.png"
adb shell pm path com.placeholder.launcher | grep '^package:'
