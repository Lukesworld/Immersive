# Immersive Super — integration development branch

Baseline: existing Immersive-4 Kotlin source, with original application package retained for release.
This branch adds a new Go policy implementation inspired by the Orchestrator APK. It is not a recovery of the original Go source. No binary from that APK is reused.

## Codespaces build
Prerequisites: Linux x86_64 Codespace, JDK 17, Go with automatic toolchain selection, curl, unzip, Python 3. The script provisions the Android SDK if necessary, uses NDK r28c, tests all policy flag combinations, generates a JNI AAR, compiles a signed debug APK, and checks the JNI method, certificate, package, ZIP and ELF alignment. Android SDK licenses must be accepted by the operator.

```bash
ACCEPT_ANDROID_LICENSES=1 bash Immersive-4/scripts/build-super.sh
```

Output: `Immersive-4/build/super/Immersive-Super-debug.apk`. Debug uses package `com.immersive.app.superdebug` to permit side-by-side testing. Release retains `com.immersive.app`. Do not use the debug key for production. The tool resolves the current gomobile module version and records it; set GOMOBILE_VERSION to that exact version for subsequent builds.

## Safety and integration
- Android accessibility service remains the sole executor of explicitly configured actions.
- Go evaluates eight Boolean flags, without reading user content or using network sockets.
- The Kotlin reference policy remains authoritative and disables the native bridge on disagreement or linkage failure.
- Existing gesture, custom lighting, haptic, notification and app exclusion features remain in the baseline.
- The existing fullscreen preview only hides bars in Immersive's own window.
- No runtime/device test is claimed until performed. The original Orchestrator Go project should be imported separately for a true source merge.
