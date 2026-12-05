# Immersive 5.1 — UX and power acceptance gates

The working 5.0 branch remains unchanged. This branch replaces the large gesture matrix in the main interface with right volume, top brightness, and two colored bottom shortcuts. Fullscreen compatibility reproduces the documented zero-size accessibility overlay approach; host-window bar hiding is not guaranteed by Android and requires a real-device gate. The center 36% of the bottom lane and mandatory system gesture insets are deliberately reserved. The original 3.2 source archive was not available for a byte-for-byte port.

## Required device verification

- Enable accessibility, leave the setup screen, check home screen and at least three third-party apps; record whether native status and nav bars actually hide, whether content expands, and whether the native shade and Circle to Search are usable.
- Open and close Gboard repeatedly, test device rotation, lock, unlock, home/recents, permission screens, app exclusions and quick-settings pause. Overlays must detach without blocking normal input.
- Right slider starts at current media volume, upward increases it, downward decreases it; top slider starts at current manual brightness, right increases it and left decreases it. No inward activation gesture. Brightness writes throttled to about 40/s, final value applied on release.
- Bottom segments show color and action while touched, retract in about 120 ms (80 ms in battery saver), trigger only short taps; central native gesture lane remains available. App selection and flashlight need explicit user setup.
- Color wheel, intensity, optional learning toggle/reset, notification permission, DND/silent filtering and 3-second pulse cooldown.
- Native engine bridge must report Go JNI after enabling; fallback policy remains authoritative.
- No idle rendering timers, wake locks, periodic training, network calls or fullscreen lighting surface. Transparent edge windows still incur some compositor/input overhead.

## Battery and responsiveness experiment

Run matched A/B tests with Immersive paused and enabled, same brightness, refresh rate, apps and notification workload. Repeat at least three times, compare idle screen-on CPU/GPU time, screen-off power, touch response, frame pacing and incremental energy. Include a 30-minute fixed-interaction test and overnight idle test. Use Android Studio Power Profiler where supported; otherwise compare battery gauge and system trace. Target less than one percentage point additional battery use per eight hours of matched idle use, subject to measurement resolution, and no persistent screen-off work. This is an acceptance target, not a measured result.

The current adaptive model is an exponentially weighted average of completed slider velocity per channel. It is local, bounded, resettable and updates only when a gesture ends; it affects the glow response, never the selected system action or system brightness automatically. It is not a neural model or an LLM.
