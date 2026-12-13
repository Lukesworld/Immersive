# Forma Prototype 0.2

This is a separate Android Home app, not a replacement for the production baseline. It installs as io.newmanventures.forma.prototype on Android 8 or newer. It asks for no permissions and does not modify the original launcher, administrative features, or overlays.

Tap Find apps to search and launch. Hold a result to pin it or open app info. Everyday and Focus each have their own four-pin dock. Control centre opens Android's display, sound, Wi-Fi, accessibility and default Home settings. To set or undo default Home, choose Control centre > Change default Home > Open Android settings. The original can remain installed.

Build with JDK 17, Android platform 35, Build Tools 35.0.0, Bash and zip. Set ANDROID_HOME and run bash forma/prototype/build.sh from repository root. Output: signed APK, unit tests, checksum, signature and badging in forma/prototype/out. Keep the automatically created test keystore private or set FORMA_TEST_KEYSTORE to a stable local test key. CI uses an ephemeral key and cannot update local test builds signed with another key.

The Home-only controls let each layout dim Forma to 30% or keep the display awake while Forma is visible. Apply and Undo are explicit. These are window settings, not global brightness or timeout changes. The capability screen reads the current Home role and Battery Saver state.
Search is local. No original settings or services are migrated. No widgets, cross-profile app discovery, feeds, administrator actions, battery benchmarks or device performance claims yet. A passing build or signature does not establish phone behaviour.
