# Forma launcher — engineering handoff

This is a separate development branch. The existing Immersive project is not the source of the uploaded launcher; do not substitute its APK for the supplied baseline.

## Baseline
Add the original, unmodified APK at `forma/baseline/original.apk` **only if authorised to publish it**. This repository is public; use a private repository instead if the binary or recovered source should not be public.

SHA-256: `a4f6168e018e4237a51bbb8f3ee690dc161fb2dfca3ba83d4f98c5231a2f0eba`
Original archive: 566 entries, 11 DEX files. Original .zip and .apk bytes are identical.

## Build sequence
1. Run the Forma baseline workflow manually. It validates provenance, inspects signing, decodes resources and smali, and attempts an unchanged-code round trip.
2. Recover the application architecture and map existing screens, gestures, services, permissions, actions and configuration. Prefer the original source if located; decompiled code is an analysis reference, not automatically a buildable Gradle project.
3. Build a coherent native home screen, app drawer, adaptive dock, search, widgets and an integrated system-control UI. Preserve existing implementation and settings unless a verified replacement is available.
4. Maintain debugging and preview access from the original development build. Do not silently remove permissions, components or features.
5. Display actual Android permission state; use supported system APIs and user-authorised grants. No claims of root or device-owner rights unless genuinely provisioned.
6. Establish a Gradle source build when reconstructed source is available. Test launcher role, launch/search, accessibility/immersive behaviour, overlays, gestures, notification integration, persistence and performance on emulator and physical device. Record results, feature coverage and regressions.
7. Keep a stable signing key for subsequent test upgrades; the workflow's temporary signing key is for round-trip testing only and cannot update a differently signed APK.

## Acceptance
A passing round trip is not a production redesign. Deliver a signed installable APK, reproducible source, CI evidence, feature comparison and device-test results. Preserve the original APK independently. Do not merge to main automatically.
