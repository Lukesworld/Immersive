#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
jdk="${JAVA_HOME:+$JAVA_HOME/bin/}"
sdk="${ANDROID_HOME:?Set ANDROID_HOME to an Android SDK with platform 35 and build-tools 35.0.0}"
tools="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-35/android.jar"
out="${FORMA_OUT:-$PWD/out}"
mkdir -p "$out/classes" "$out/dex" "$out/test"
mapfile -d '' sources < <(find src -type f -name '*.java' -print0 | sort -z)
"${jdk}javac" --release 17 -d "$out/test" src/io/newmanventures/forma/prototype/SearchOrder.java test/SearchTest.java
"${jdk}java" -cp "$out/test" io.newmanventures.forma.prototype.SearchTest
"${jdk}javac" --release 8 -cp "$api" -d "$out/classes" "${sources[@]}"
mapfile -d '' classes < <(find "$out/classes" -name '*.class' -print0 | sort -z)
"$tools/d8" --release --min-api 26 --lib "$api" --output "$out/dex" "${classes[@]}"
"$tools/aapt2" compile --dir res -o "$out/resources.zip"
"$tools/aapt2" link -I "$api" --manifest AndroidManifest.xml -o "$out/unsigned.apk" "$out/resources.zip"
(cd "$out/dex" && zip -q -X "$out/unsigned.apk" classes.dex)
"$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
key="${FORMA_TEST_KEYSTORE:-$out/local-test.jks}"
if [[ ! -f "$key" ]]; then
  "${jdk}keytool" -genkeypair -keystore "$key" -alias forma-prototype -storepass android -keypass android -dname 'CN=Forma Prototype Test' -keyalg RSA -keysize 2048 -validity 3650
fi
"$tools/apksigner" sign --ks "$key" --ks-key-alias forma-prototype --ks-pass pass:android --key-pass pass:android --out "$out/forma-prototype.apk" "$out/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs "$out/forma-prototype.apk" > "$out/signature.txt"
"$tools/aapt2" dump badging "$out/forma-prototype.apk" > "$out/badging.txt"
(cd "$out" && sha256sum forma-prototype.apk > SHA256SUMS)
printf 'Signed prototype: %s\n' "$out/forma-prototype.apk"
