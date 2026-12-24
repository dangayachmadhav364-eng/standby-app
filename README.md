# Lume (Android) — v2.2 (Jetpack Compose)

OLED-safe Android bedside StandBy clock built with **Jetpack Compose + Material 3**, merging all features of `standby-app` with Lume's reliability, media, calendar, widget, and UI upgrades.

## Features
- **9 Clock Faces + 3 Movement Modes (`1Hz` / `8Hz` / `Sweep`):** Classic, Minimal, Roman, Chronograph (with sculpted bezel pushers, persistent timing & `00:00.0` readout), Railway, World Time, Large Digital, Flip Clock, and Solar Digital.
- **4 Swipable Pages:** Clocks (vertical 9-face swipe), Widgets (Clock, Deduplicated Calendar & Alarm, Weather, Battery, Stopwatch, and Now Playing), Dedicated Media Page, and Photo Slideshow.
- **Instant Charging Prompt & Standalone `LumeActivity`:** Fires immediately on plug-in via `StandByNotificationListenerService` (respecting wired/wireless toggles) with lock-screen-ready **Activate** action, plus full `StandByDreamService` Screen Saver support.
- **3-Tier Real Album Art & Bulletproof Media Controls:** Resolves `MediaMetadata` bitmaps, async URI/HTTPS artwork, and Notification `LargeIcon` fallbacks with `PlaybackState.actions`-aware transport controls.
- **Alarms, Timers, Weather, Overheat Guard & Night Mode:** Full foreground ringing service, boot rescheduling, Open-Meteo weather, ambient-light crimson Night Mode, and OLED pixel-shift burn-in protection.
- **1x1 Live Ticking Home-Screen Widget (`Lume Live Clock`):** Native `<AnalogClock>` squircle icon with 12 hour markers.
- **Security & Lock-Screen Privacy (v2.1):** Global cleartext traffic block (`network_security_config.xml`), `SafeNetworkGuard` (HTTPS-only + SSRF IP/CIDR filtering + validated redirects + byte/image-bomb caps), `LumeActivity` export isolation in release builds, `BootReceiver` action allowlisting, and Keyguard-aware Lock-Screen Privacy Mode hiding Calendar titles, Photos, and Bixby while locked.
- **Bedside Efficiency, Auto-Fade HUD & Dual Landscape/Overlay Mode (v2.2):** Adaptive VSync/8Hz/1Hz frame pacing (`ClockTickPolicy`), 4-second auto-fading bedside HUD with tap/swipe wake, responsive digital dials with `Auto | 12h | 24h` formatting, Pure-Compose Force Landscape in Android Screen Saver (`LandscapeDreamWrapper`), and opt-in `TYPE_APPLICATION_OVERLAY` bedside mode (`LumeOverlayService`) to skip Digital Wellbeing Screen Time.
