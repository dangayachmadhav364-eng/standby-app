# Lume (Android) — v2.5.0

OLED-safe Android bedside StandBy clock built with **Jetpack Compose + Material 3**, modernized on **Gradle 9.9.4 / AGP 9.5.3 / Kotlin 2.5.0**, and distributed automatically via **GitHub Releases**.

## Features
- **9 Clock Faces & 3 Movement Modes (`1Hz` / `8Hz` / `Sweep`):** Classic, Minimal, Roman, Chronograph (tachymeter bezel, sculpted pushers, persistent timing, `LAP`/`RESET` splits & `00:00.0` readout), Railway, World Time (customizable 4-city catalog with UTC offsets & day/night dots), Large Digital, Flip Clock, and Solar Digital — with responsive scaling and `Auto | 12h | 24h` time formatting.
- **Unplug Killswitch & 20-Second Silent Reconnect:** Unplugging while Lume is running kills it immediately across every surface (`LumeActivity`, `LumeOverlayService`, `StandByDreamService`). Plugging back in under 20 seconds resumes Lume automatically without re-asking permission.
- **4 Swipable Pages + Quick Settings Tile:** Clocks (vertical 9-face swipe), Widgets (independent vertical stacks with your active face in `WidgetType.CLOCK`, Calendar & Alarm, Open-Meteo Weather with `°C / °F` toggle, Battery, Stopwatch, Now Playing), Dedicated Media Page (ambient album-art glow + bedside Sleep Timer), Photo Slideshow (crossfades, clock scrim & Night dimming), plus a native One UI Quick Settings tile (`LumeTileService`).
- **Built-In GitHub Releases Updater & Auto-Release CI:** Checks `api.github.com` via `SafeNetworkGuard` for new releases right in Settings, while `.github/workflows/build.yml` runs unit tests, `lintRelease`, R8 shrinking, v2+v3 signing, Android 14 emulator smoke tests, and automatically publishes `Lume-v<version>.apk` + `SHA256SUMS.txt` on every `main` update.
- **Security & Privacy Hardened:** Global cleartext block (`network_security_config.xml`), `SafeNetworkGuard`, `LumeActivity` release export isolation, Direct-Boot-safe `BootReceiver`, and Keyguard-aware **Lock-Screen Privacy Mode**.
