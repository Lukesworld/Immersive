# Forma — Tod engineering assignment

## Mission
Turn the supplied production-launcher-debug APK into a polished daily-driver Android launcher and system-control environment. Do not deliver another cosmetic rebrand. Treat Steve Jobs' product philosophy as a design reference: ruthless prioritisation, simplicity, coherent interaction, excellent typography and motion, invisible complexity, and attention to the smallest details. Study Microsoft Launcher for its integrated home-screen, app drawer, feed, dock and configuration model; do not copy its branding or proprietary assets.

## Immutable input
Use `forma/baseline/original.apk`, 14,430,962 bytes, SHA-256 `a4f6168e018e4237a51bbb8f3ee690dc161fb2dfca3ba83d4f98c5231a2f0eba`. Original has 11 DEX files and 566 archive entries. Do not use Forma-preview.apk. If input is missing, obtain production-launcher-debug.zip or original.apk from the user and validate exact bytes before committing. Retain original artifact separately; never overwrite it.

## Product requirements
- Home: polished wallpaper-driven adaptive layout, responsive dock, folders, widgets, grid, clock, accessible typography, consistent light/dark theming and clear setup.
- App discovery: fast app drawer, search, alphabetical navigation, favourites, app info shortcuts and intentional long-press interactions.
- Glance feed: useful opt-in calendar and device status cards; privacy-sensitive information stays on device.
- Control centre: one coherent entry point to existing accessibility/immersive, edge gesture, volume, brightness, haptics, notification and administrative controls. Avoid redundant menus and permission prompts.
- Gesture integration: preserve Android home/back/recents behaviour, native keyboard and notification shade; make overlays opt-in, reversible and non-interfering. No hidden persistent overlays or deceptive permission surfaces.
- Administration: clearly distinguish standard launcher, user-granted special access, supported device-admin policy and legitimately provisioned device owner/root capabilities. Never bypass Android or enterprise security, never claim unavailable privileges; provide user-facing recovery and disable controls.
- Preserve all existing app functions and debug/preview access in development builds. Inventory original manifest, services, resources and executable behaviour before modifying. Any intentional release-mode change needs explicit documentation and approval; no silent feature removal.

## Engineering execution
1. Use the GitHub Actions recovery workflow and APKTool/JADX for inspection. Capture original manifest, class/module map, permissions, signatures and feature inventory. Original DEX is not a complete editable source project.
2. Locate original source if available. Otherwise recover resources and interfaces and build maintainable Java/Kotlin Gradle modules. Retain original components where feasible; do not replace an existing working service with an empty stub. Separate home UI, app repository, permissions, settings, gesture and overlay services.
3. Build incrementally. Establish compileSdk 35 or newer compatible SDK, minSdk 26 as baseline, Java 17, reproducible dependency versions and Gradle wrapper. Create debug and release variants. Preserve application identity and migration where signing permits.
4. Optimise measured startup, frame jank, memory, idle power, database/search latency and overlay scheduling. Avoid unnecessary background work, wake locks and polling. Use lifecycle-aware state, event-driven listeners, bounded caches and lazy rendering; profile before and after. Keep UI smooth on Moto G06-class hardware.
5. CI must build, lint and test, verify signed APK, and upload artifacts plus reports. Add emulator smoke tests for home role, app list/search, preferences, gestures, rotation, accessibility onboarding and graceful permission denial. Test physical device before claiming production readiness.
6. Use stable user-controlled release signing (CI secret or offline key); never commit private key material. Debug builds keep debugging; release decisions are explicit. Document any uninstall/reinstall or permission reset needed if signing differs from original.

## Release gates
- Feature matrix: original behaviour, candidate behaviour, evidence, pass/fail; no undocumented regressions.
- Design: screenshots of home/drawer/feed/control centre; consistent spacing, accessibility, touch targets and motion; no fake status controls.
- Performance: compare cold/warm startup, frame times, memory, idle power and search against original with reproducible scenarios; publish actual metrics, not invented claims.
- Safety: permissions are least necessary, consent-driven, reversible, and supported on authorised devices; no security bypass.
- Deliverables: source code, Gradle wrapper, passing CI, signed APK, SHA-256, installation/rollback guide, screenshots, release notes, known defects and test report.
- Do not call a rebuild, cosmetic patch, or unsigned binary a production release. Report blockers and failed tests transparently. Work only on forma-launcher; do not merge main without approval.

## First action
Check whether the original APK is present and run the baseline workflow. If absent, import the exact APK first. Then establish a working source baseline, implement the home-shell redesign, verify all preserved features, and iterate on measured performance before preparing release.
