# Forma engineering status

## Verified baseline
- Original: `forma/baseline/original.apk`, 14,430,962 bytes; the ten historical transfer chunks independently hash to the committed file. SHA-256: `a4f6168e018e4237a51bbb8f3ee690dc161fb2dfca3ba83d4f98c5231a2f0eba`.
- Identity: `com.placeholder.launcher`, 0.1.0-step1 (version code 1); min SDK 26, target/compile 35. Original is debuggable and signed by an Android debug key.
- [Recovery run](https://github.com/Lukesworld/Immersive/actions/runs/49163347179) passed SDK setup, signature verification, decode, resource rebuild and all 11 exact DEX hash checks. The candidate's signing key is ephemeral and different from the original. It cannot update an existing original install.
- Local reconstruction: identical decoded manifest, 1,392 resource name-to-ID mappings, and eight native library/asset payloads. The compiled resources are not byte-identical. These comparisons are not behavioural tests. APK size is not a startup or battery metric.
- The branch's editable `app/` project is Immersive, not the complete Forma launcher. No matching Gradle project was found across the repository branches checked. Never substitute it or the earlier Forma preview.

## Feature preservation evidence
| Capability | Original manifest evidence | Runtime gate |
|---|---|---|
| HOME and apps | `HomeActivity` handles HOME and LAUNCHER | Confirm home role, app list/search and launch |
| Immersive/overlay | Accessibility service, overlay permission, Quick Settings tile, Immersive activity | Explicit opt-in/disable, permissions denied, back/recents, keyboard and shade |
| Administrative controls | Device Admin receiver and notification listener, each with platform binding permission | Test consent and recovery; distinguish capabilities by privilege tier |
| Development preview | Debuggable app and Compose PreviewActivity | Verify development entry point; document any release difference |
| Personal data and widget/feed | Declarations do not establish functionality | Record actual original behaviour before changing; defer permissions until requested |

## Product and release sequence
1. Establish an emulator and physical-device baseline before modifying the shell; capture screenshots and cold/warm startup, frame timing, memory, search and idle power separately. CI smoke compares cold launches and process memory, not battery or frame pacing.
2. Use Microsoft Launcher's [organisational model](https://support.microsoft.com/en-au/office/using-microsoft-launcher-on-android) as a reference, not a dependency: keep Home quiet, make app search immediately reachable, keep the dock stable, and bring opt-in glance content and controls in gradually.
3. Recover/build maintainable source while retaining working components. First UX slice: Home + drawer/search; only then integrate dock/folders/widgets, feed and a consent-driven control centre. Preserve native back, recents, keyboard and notification shade. Keep administrative/reporting controls explicit and reversible.
4. Release only after the original/candidate feature matrix is exercised, signing is stable and user controlled, and actual Moto G06-class behaviour and metrics support the claims. No stable key or release APK has been produced. Debug-signed CI output is test-only; never uninstall a daily-driver build just to try it without a backup and explicit plan.

The original APK is immutable. All commits for this work belong on `forma-launcher`, not `main`.
