# Lume v2.0 — Pure Jetpack Compose Merge Design

**Date:** 2026-12-23
**Repository:** `standby-app` (`applicationId = "com.personal.standby"`, `minSdk = 34`, `targetSdk = 35`)
**Approach Selected:** Approach 2 — Pure Jetpack Compose Lume (no Rust/NDK overhead)

## Goals
1. Preserve 100% of existing `standby-app` features: 9 clock faces, Alarms/Timers with ringing foreground service and boot recovery, Open-Meteo Weather, SAF Photo Slideshow, Charging telemetry panel, Bixby launcher, Overheat Guard, Night Mode ambient light dimming, DataStore persistence, and `StandByDreamService`.
2. Add instant plug-in charging activation prompts (`StandByNotificationListenerService` + `ChargingPromptNotifier` + `DismissReceiver` + backup `ChargingJobService`) launching a standalone lock-screen-ready `LumeActivity`.
3. Upgrade media integration with 3-tier live album artwork (`MediaMetadata` bitmap -> async URI/HTTPS loader -> Notification `LargeIcon` fallback), `PlaybackState.actions`-aware transport controls with single-fallback key dispatch, and crisp Compose vector icons with WCAG contrast checking.
4. Upgrade Calendar to deduplicated multi-event agenda (72-hour window capturing ongoing and all-day events, up to 5 events).
5. Add selectable analog movement (`1Hz` Quartz, `8Hz` High-Beat, `Continuous` Sweep) across all 6 analog faces, and upgrade `ChronographAnalogFace` with sculpted 2 & 4 o'clock bezel pushers, shared persistent `ChronoStateHolder`, and tabular `00:00.0` readout.
6. Redesign `SettingsActivity` in the OLED Horology design system with proper window insets, direct-tap pickers, live `READY`/`SETUP` badges, and `Test Charging Notification`.
7. Add a 1x1 ticking `Lume Live Clock` home-screen widget, monochrome vector launcher icon, **Lume** branding, JVM unit tests, and automated remote API 34 Android emulator CI verification.
