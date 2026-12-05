#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
project="$PWD"
out="$project/build/super"
mkdir -p "$out" "$project/app/libs"
exec > >(tee "$out/build.log") 2>&1
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export GOTOOLCHAIN=auto
export PATH="$(go env GOPATH)/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
ndk_version=28.2.13676358
build_tools=36.0.0
gradle_version=8.13
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
for tool in java javap go curl unzip python3 sha256sum; do
  command -v "$tool" >/dev/null || { echo "Missing prerequisite: $tool"; exit 1; }
done
if ! command -v sdkmanager >/dev/null; then
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  curl --fail --location --retry 3 https://dl.google.com/android/repository/commandlinetools-linux-12266719_latest.zip -o "$tmp/sdk.zip"
  unzip -q "$tmp/sdk.zip" -d "$tmp/sdk"
  test ! -e "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp/sdk/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi
# Accept Android SDK licenses only when requested explicitly.
if [[ "${ACCEPT_ANDROID_LICENSES:-0}" == 1 ]]; then
  (set +o pipefail; yes | sdkmanager --licenses >/dev/null)
fi
sdkmanager "platforms;android-36" "build-tools;$build_tools" "ndk;$ndk_version"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/$ndk_version"
export ANDROID_NDK_ROOT="$ANDROID_NDK_HOME"
test -d "$ANDROID_NDK_HOME"
echo "=== Go policy tests ==="
(cd engine && go test -v ./...)
echo "=== Generate Go JNI Android AAR ==="
cp -R engine "$tmp/engine"
cd "$tmp/engine"
mobile_version="${GOMOBILE_VERSION:-}"
if [[ -z "$mobile_version" ]]; then
  mobile_version=$(go list -m -f '{{.Version}}' golang.org/x/mobile@latest)
fi
printf '%s\n' "$mobile_version" > "$out/gomobile-version.txt"
go install "golang.org/x/mobile/cmd/gomobile@$mobile_version"
go install "golang.org/x/mobile/cmd/gobind@$mobile_version"
go get "golang.org/x/mobile/bind@$mobile_version"
gomobile init
gomobile bind -target=android/arm64,android/amd64 -androidapi 29 \
  -javapkg com.immersive.nativebridge -o "$tmp/immersive-policy.aar" ./policy
unzip -p "$tmp/immersive-policy.aar" classes.jar > "$tmp/classes.jar"
javap -classpath "$tmp/classes.jar" com.immersive.nativebridge.policy.Policy | tee "$out/jni-api.txt"
grep -F 'long evaluate(long)' "$out/jni-api.txt"
mv "$tmp/immersive-policy.aar" "$project/app/libs/immersive-policy.aar"
cd "$project"
echo "=== Gradle ==="
if [[ -f gradlew ]]; then
  gradle_cmd=(bash ./gradlew)
else
  cache="$HOME/.cache/immersive/gradle-$gradle_version"
  if [[ ! -x "$cache/bin/gradle" ]]; then
    mkdir -p "$(dirname "$cache")"
    url="https://services.gradle.org/distributions/gradle-$gradle_version-bin.zip"
    curl --fail --location --retry 3 "$url" -o "$tmp/gradle.zip"
    curl --fail --location --retry 3 "$url.sha256" -o "$tmp/gradle.sha256"
    printf '%s  %s\n' "$(tr -d '\r\n' < "$tmp/gradle.sha256")" "$tmp/gradle.zip" | sha256sum -c -
    unzip -q "$tmp/gradle.zip" -d "$(dirname "$cache")"
  fi
  gradle_cmd=("$cache/bin/gradle")
fi
"${gradle_cmd[@]}" --no-daemon --stacktrace --console=plain :app:assembleDebug
apk="$project/app/build/outputs/apk/debug/app-debug.apk"
test -s "$apk"
tools="$ANDROID_HOME/build-tools/$build_tools"
echo "=== APK verification ==="
"$tools/apksigner" verify --verbose --print-certs "$apk" | tee "$out/signature.txt"
"$tools/aapt2" dump badging "$apk" > "$out/badging.txt"
grep -F "package: name='com.immersive.app.superdebug'" "$out/badging.txt"
"$tools/zipalign" -c -P 16 4 "$apk"
python3 "$project/scripts/check-native.py" "$apk" | tee "$out/native-alignment.txt"
cp "$apk" "$out/Immersive-Super-debug.apk"
sha256sum "$out/Immersive-Super-debug.apk" | tee "$out/sha256.txt"
echo "VERIFIED DEBUG APK: $out/Immersive-Super-debug.apk"
