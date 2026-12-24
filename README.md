# Lume (Android) — v2.4.0

OLED-safe Android bedside StandBy clock built with **Jetpack Compose + Material 3**, designed for Android 14+ (`minSdk = 34`) and distributed via **GitHub Releases**.

## Features
- **9 Clock Faces & 3 Movement Modes (`1Hz` / `8Hz` / `Sweep`):** Classic, Minimal, Roman, Chronograph (tachymeter bezel, sculpted pushers, persistent timing, `LAP`/`RESET` splits & `00:00.0` readout), Railway, World Time (customizable 4-city catalog with UTC offsets & day/night dots), Large Digital, Flip Clock, and Solar Digital — all with responsive scaling and `Auto | 12h | 24h` time formatting.
- **4 Swipable Pages:** Clocks (vertical 9-face swipe), Widgets (independent vertical stacks with your active watch face inside the Clock slot, deduplicated Calendar & Alarm, Open-Meteo Weather, Battery, Stopwatch, and Now Playing), Dedicated Media Page (with OLED-safe ambient album-art glow), and Photo Slideshow (smooth crossfade, clock scrim & Night Mode dimming).
- **Zero-Screen-Time Bedside Modes:** Pure-Compose **Force Landscape in Android Screen Saver** (`StandByDreamService`) plus opt-in **`TYPE_APPLICATION_OVERLAY`** bedside mode (`LumeOverlayService`) so launching from the instant charging prompt or 1x1 widget avoids Digital Wellbeing Screen Time.
- **3-Tier Album Art & Bulletproof Media Controls:** Resolves `MediaMetadata` bitmaps, safe HTTPS/content URIs, and Notification `LargeIcon` fallbacks with `PlaybackState.actions`-aware transport controls.
- **Security & Privacy Hardened:** Global cleartext block (`network_security_config.xml`), `SafeNetworkGuard` (HTTPS-only, SSRF IP/CIDR filtering, validated redirects, byte & image-bomb caps), `LumeActivity` export isolation in release builds, Direct-Boot-safe `BootReceiver`, and Keyguard-aware **Lock-Screen Privacy Mode**.
- **Production Release Pipeline:** R8 minification + resource shrinking, APK Signature Scheme v2 + v3 signing via GitHub Secrets, `lintRelease`, JVM unit test suites, KVM Android 14 emulator smoke tests, and automated `Lume-<tag>.apk` + `SHA256SUMS.txt` GitHub Releases.

## Installing from GitHub Releases
1. Download `Lume-v2.4.0.apk` (and optionally verify against `SHA256SUMS.txt`) from the **Releases** page.
2. Install the APK on Android 14+ and open **Lume** to configure permissions and your preferred bedside mode.

## Setting Up Signed Releases (Maintainers)
Run `scripts/setup-release-signing.sh` locally to create a 4096-bit PKCS12 keystore outside the repository, upload the 4 secrets (`LUME_KEYSTORE_BASE64`, `LUME_KEYSTORE_PASSWORD`, `LUME_KEY_ALIAS`, `LUME_KEY_PASSWORD`) to GitHub Actions Secrets, then push a `v*` tag (e.g. `git tag -a v2.4.0 -m "Lume v2.4.0" && git push origin v2.4.0`).
