#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
if [[ ! -d "$SDK" ]]; then echo "Set ANDROID_HOME to your Android SDK"; exit 1; fi
export ANDROID_HOME="$SDK"
TOOLS="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"
if [[ ! -x "$TOOLS/aapt2" || ! -f "$JAR" ]]; then
 M="$(command -v sdkmanager || true)"
 [[ -n "$M" ]] || M="$(find "$SDK/cmdline-tools" -name sdkmanager -type f | sort -V | tail -1)"
 [[ -n "$M" ]] || { echo "Install Android command-line tools"; exit 1; }
 (set +o pipefail; yes | "$M" --licenses >/dev/null)
 "$M" "platforms;android-35" "build-tools;35.0.0"
fi
mkdir -p build/classes build/dex
rm -rf build/classes build/dex
mkdir -p build/classes build/dex
"$TOOLS/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -o build/base.apk
javac --release 8 -classpath "$JAR" -d build/classes $(find src -name '*.java')
"$TOOLS/d8" --min-api 29 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../base.apk classes*.dex)
"$TOOLS/zipalign" -f 4 build/base.apk build/aligned.apk
KEY="${ATLAS_KEYSTORE:-$PWD/build/atlas-debug.jks}"
if [[ ! -f "$KEY" ]]; then keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias atlas -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Atlas Development"; fi
"$TOOLS/apksigner" sign --ks "$KEY" --ks-key-alias atlas --ks-pass pass:android --key-pass pass:android --out build/Atlas-Desktop.apk build/aligned.apk
"$TOOLS/apksigner" verify --verbose build/Atlas-Desktop.apk
echo "APK: $PWD/build/Atlas-Desktop.apk"
