# Lume (Android) — v3.3.0

OLED-safe Android bedside StandBy clock built with **Jetpack Compose + Material 3**, unified on a WCAG 2.1 AA true-black (`#000000`) design token system (`LumeColors`, `LumeTokens`, `LumeComponents`, `LumeGlass`, `LumeThemes`, `LumeMotion`), modernized on **Gradle 9.9.4 / AGP 9.5.3 / Kotlin 2.5.0**, and shipped as a signed R8-shrunk APK via **GitHub Releases**.

> **Build status:** `app/build.gradle.kts` is at `v3.3.0` (`versionCode = 20`, Phase 12 implemented and pending CI verification).

## Download & In-Place Updates
- **Latest published release:** [Lume Latest Release](https://github.com/dangayachmadhav364-eng/standby-app/releases/latest) (`Lume-v<version>.apk` · `SHA256SUMS.txt` published by CI; no hardcoded/unverified sizes or checksums are listed here)
- **In-app updater (v2.9.5+):** Settings checks GitHub Releases (`api.github.com` with `releases/latest` redirect fallback), downloads APKs directly through `SafeNetworkGuard`, verifies ZIP magic bytes + SHA-256 digest, and launches Android's installer in-place via a strictly scoped `FileProvider`.
- **Signing & migration:** Release APKs are consistently signed with `CN=Lume Release, O=Lume, C=IN` (v2/v3), so updates install in-place without losing settings. Upgrading from an old **debug** build requires uninstalling first (use **Backup & Restore → Export JSON** in Settings to preserve your setup).
- **Requirements:** Android 14+ (`minSdk = 34`, `targetSdk = 36`, `compileSdk = 37`).
- **OnePlus / Pixel / Android 13–15+ sideload tip:** If **Display over other apps** or **Notification access** shows *"App was denied access"*, open **App info → ⋮ → Allow restricted settings**, then enable the toggle.

## Highlights (`v3.2.1` & Current Branch)
- **10 Clock Faces & 3 Movement Modes (`1Hz` / `8Hz` / `Sweep`):** Tri-Compax Mechanical Chronograph (ceramic tachymeter bezel, tappable 2/4 o'clock pushers, fluted crown, 1/5th-second track, recessed snailed 30M / 12H / SEC subdials, 4:30 date aperture), Classic, Minimal, Roman (Breguet hands & guilloché rings), Railway, World Time (24h GMT bezel + city pills), **World Map** (OLED dot-matrix continents with live solar day/night terminator), Large Digital, Flip Clock, and Solar Digital (horizon progress arc).
- **3 Bedside Pages & Borderless Single-Layer OLED:** Dual independent **Widgets** stacks (`Clock`, `Calendar`, `Weather`, `Battery`, `Stopwatch`, `Media`) redesigned as a borderless single `#000000` OLED layer (`v3.2.1`), **Media** player with animated album-glow extraction & sleep timer, and **Photos** slideshow with crossfades, Ken Burns drift & OLED edge vignetting. `LumeGlassSurface` adds specular frosted glass that automatically falls back to pure `#000000` in Night Mode and overheating states.
- **StandBy Live Surfaces & Hardware Night Mode (`v3.2.0`):** **Live Activity Pill** for active timers/alarms/charging, **Glanceable Notification Takeover** with **Preview on Tap Only** privacy mode, **Display Sleep (20s idle) + Nudge Wake** (`MotionWakeMonitor`), and hardware monochrome red `RenderEffect` Night Mode (zero green/blue OLED subpixels lit).
- **7 Curated OLED Themes, Motion & Wheel Pickers:** One-tap `Obsidian`, `Amber`, `Matcha`, `Slate`, `Crimson`, `Horology Gold`, and `Mono` presets (all WCAG 2.1 AA >= 4.5:1 with dynamic `onAccentColor` contrast), `LumeMotion` spring physics & zero-recomposition `Modifier.Node` press scale, plus snapping `LumeWheelPicker` drums for alarms and custom countdown timers.
- **Lock-Screen Activation & Unplug Killswitch:** Auto-launches over the lock screen on plug-in (`USE_FULL_SCREEN_INTENT`), plus overlay mode, Screen Saver (`DreamService`), Quick Settings tile, and `X/8 READY` permissions summary. Unplugging immediately terminates Lume across every surface; re-plugging within 20 seconds auto-resumes silently.
- **Security, Privacy & JSON Backup:** `allowBackup="false"`, `usesCleartextTraffic="false"`, system-CA-only `network_security_config.xml`, non-exported internal components (`LumeActivity` is `exported="false"` in release), centralized `SafeNetworkGuard` (HTTPS-only, SSRF CIDR filtering, host allowlists, bounded reads), and local schema-validated **Export / Import JSON** backup in Settings.

## Upcoming in `v3.3.0` (Phase 12 — In Progress, Pending CI Verification)
- **Compact mode across all 10 clock faces** for clean rendering inside half-screen widget stacks
- **Smart Stack auto-rotate** & **auto-fading idle chrome** (plus ambient album glow) on `WidgetsPage`
- **Sunrise Wake-Up Ramp** for gentler bedside alarms
- **Offline Sleep Sounds** (Brown / Pink / Rain synthesis)
- **Interactive World City Picker sheet** for `World Time` and `World Map` faces
- **Real Open-Meteo sunrise, sunset, precipitation probability & UV index** weather telemetry

## Repository Layout
- `app/` — Android app (`ui/`, `dream/`, `overlay/`, `tile/`, `widget/`, `charging/`, `prefs/`, `data/`, `media/`, `alarm/`, `security/`) and **75 JVM unit tests across 16 files** (54 verified in Phases 1–11 + 21 Phase 12 tests pending CI verification)
- `.github/` — CI workflow (`build.yml`) and dynamic Android 14 emulator smoke test (`scripts/emulator-smoke-test.sh`)
- `docs/` — Architecture plans and standalone GitHub Pages landing page (`docs/index.html`)
- `scripts/` — Release keystore setup helper (`setup-release-signing.sh`)
- `AGENTS.md` — Convention-first contributor and AI coding agent guide

## Build & Verify
```bash
./gradlew testDebugUnitTest lintRelease assembleDebug assembleRelease
```

On every push to `main`, [`.github/workflows/build.yml`](.github/workflows/build.yml) runs all **75 unit tests** (Phase 12 additions pending CI verification), `lintRelease`, R8 shrinking, release signing verification (`apksigner`), the 7-screenshot Android 14 emulator smoke test, and auto-publishes `Lume-v<versionName>.apk` + `SHA256SUMS.txt`.

## Optional: Enable Landing Page
The standalone showcase site lives at [`docs/index.html`](docs/index.html) (2.5D parallax hero, live SVG chronograph, 7-theme switcher, live GitHub Releases fetch). To publish it, enable **Settings → Pages → Deploy from a branch (`main` / `/docs`)**.
