#!/usr/bin/env bash
set -euo pipefail
repo="$(cd "$(dirname "$0")/../../.." && pwd)"
cd "$repo"
: "${ANDROID_HOME:?}" "${APKTOOL_JAR:?}" "${FORMA_CLASSES:?}"
[[ -d "$FORMA_CLASSES" ]]
api="$ANDROID_HOME/platforms/android-35/android.jar"
bt="$ANDROID_HOME/build-tools/35.0.0"
base="$repo/forma/baseline/original.apk"
out="${FORMA_INTEGRATION_OUT:-$repo/forma/product/out-integrated}"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
stage="$(mktemp -d "$out/work.XXXXXX")"
trap 'rm -rf "$stage"' EXIT
mkdir -p "$stage/framework" "$stage/dex"
checker="$repo/forma/product/tools/add-forma-entry.py"
python3 "$checker" verify-input "$base"
java -jar "$APKTOOL_JAR" d -p "$stage/framework" -f -s "$base" -o "$stage/original"
cp "$stage/original/AndroidManifest.xml" "$stage/original.xml"
python3 "$checker" patch "$stage/original/AndroidManifest.xml"
java -jar "$APKTOOL_JAR" b -p "$stage/framework" "$stage/original" -o "$stage/rebuilt.apk"
jar cf "$stage/addon.jar" -C "$FORMA_CLASSES" io/newmanventures/forma
"$bt/d8" --min-api 26 --lib "$api" --output "$stage/dex" "$stage/addon.jar"
python3 "$checker" append "$base" "$stage/rebuilt.apk" "$stage/dex/classes.dex"
"$bt/zipalign" -P 16 -f 4 "$stage/rebuilt.apk" "$stage/aligned.apk"
key="${FORMA_INTEGRATION_KEYSTORE:-$stage/ci-debug.jks}"
if [[ ! -f "$key" ]]; then
  keytool -genkeypair -keystore "$key" -alias forma-integration -storepass android -keypass android -dname 'CN=Forma Integration Test' -keyalg RSA -keysize 2048 -validity 365
fi
"$bt/apksigner" sign --ks "$key" --ks-key-alias forma-integration --ks-pass pass:android --key-pass pass:android --out "$out/forma-integrated-test.apk" "$stage/aligned.apk"
"$bt/apksigner" verify --verbose --print-certs "$out/forma-integrated-test.apk" > "$out/signer.txt"
"$bt/zipalign" -c -P 16 4 "$out/forma-integrated-test.apk"
java -jar "$APKTOOL_JAR" d -p "$stage/framework" -f -s "$out/forma-integrated-test.apk" -o "$stage/candidate"
python3 "$checker" manifest "$stage/original.xml" "$stage/candidate/AndroidManifest.xml"
python3 "$checker" audit "$base" "$out/forma-integrated-test.apk"
for apk in "$base" "$out/forma-integrated-test.apk"; do
  "$bt/aapt2" dump resources "$apk" | awk '/^    resource 0x/ {print $2, $3}' | LC_ALL=C sort > "$out/$(basename "$apk").resources"
done
test -s "$out/original.apk.resources"
diff -u "$out/original.apk.resources" "$out/forma-integrated-test.apk.resources"
(cd "$out" && sha256sum forma-integrated-test.apk > SHA256SUMS)
echo 'Original manifest contract and resource IDs preserved; emulator testing still required.'
