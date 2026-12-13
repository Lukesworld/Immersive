# Forma product release gate

Ship one cohesive Kotlin/Gradle build, not a series of small APKs. Internal CI outputs are not releases. Never change or replace the immutable baseline in forma/baseline. Work on forma-launcher only.

## Preserve before replacing

Record original and candidate behaviour, device, OS, evidence and result for each row below. Manifest presence, DEX equality in the recovery APK and a passing compiler are not runtime evidence for a new app. An undocumented failure blocks replacement. Existing implementation is preferred; do not replace working components with stubs.

| Area | Release evidence required |
| --- | --- |
| Home and app discovery | Home role, stable customizable grid and dock, launch/search across eligible apps, favourites, folder create/remove/restore |
| Widgets and glance | Standard widget binding, consent/configuration/cancel, opt-in local cards without unnecessary access |
| Native interactions | Home/back/recents, keyboard, notification shade, rotation, font scaling and TalkBack on emulator and Moto G06-class device |
| Existing Immersive features | Accessibility, edge gestures, overlays, Quick Settings, volume, brightness, haptics and disable/recovery compared to original |
| Existing administrative/notification features | Current state and documented platform-granted scope; denial and revocation exercised; no unsupported claims |
| Development | Original development entry points and preview remain usable in development builds; intentional release changes approved |
| Layouts and controls | At least two modes with separately persistent settings, meaningful controls scoped to actual privileges, clear apply/undo and rollback |
| Performance | Original and candidate in the same device and scenarios: cold/warm launch, jank/frame time, memory, search and idle battery; report distributions, not guesses |
| Delivery | Pinned build, clean CI/test/lint, verified user-controlled signer and migration or co-installation strategy, signed APK and checksum, install/rollback guide, screenshots and remaining defects |

The original has package com.placeholder.launcher and a different signer. The product's internal development package is intentionally separate. Original launcher source and a compatible signer have not been located. Do not claim migration, feature parity, production signing or a release. No privilege bypass, simulated admin action, or changes to the original.
