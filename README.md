# Lume (Android) — v2.7.0

OLED-safe Android bedside StandBy clock built with **Jetpack Compose + Material 3**, unified on a WCAG 2.1 AA OLED design token system (`LumeColors`, `LumeTokens`, `LumeComponents`), modernized on **Gradle 9.9.4 / AGP 9.5.3 / Kotlin 2.5.0**, and distributed automatically via **GitHub Releases**.

## Highlights
- **9 Clock Faces & 3 Movement Modes (`1Hz` / `8Hz` / `Sweep`):** Including the **Tri-Compax Mechanical Chronograph** (ceramic tachymeter bezel, directly tappable 2/4 o'clock pushers, fluted crown, 1/5th-second track, recessed snailed 30M / 12H / SEC subdials, 4:30 date window, faceted lume hands, and lap splits).
- **Cohesive OLED UI/UX System:** Standardized spacing/radius/touch-target tokens (`>= 44–48dp`), WCAG AA verified text and accent contrast across every swatch and Night Mode, persistent stopwatch (`StopwatchStateHolder`), gradient-area charging power telemetry, animated bedside overlays, and an `X/8 READY` permissions summary in Settings.
- **Lock-Screen Activation & Unplug Killswitch:** Auto-launches directly over the lock screen on plug-in (plus a no-unlock notification action and BAL-opted-in Quick Settings tile). Unplugging kills Lume immediately across every mode, and re-plugging under 20 seconds auto-resumes silently.
- **Resilient GitHub Releases Updater & Auto-Release CI:** Checks `api.github.com` with an automatic `github.com/.../releases/latest` redirect fallback via `SafeNetworkGuard`, while `.github/workflows/build.yml` runs 31 unit tests, `lintRelease`, R8 shrinking, v2+v3 signing, Android 14 emulator smoke tests, and auto-publishes `Lume-v<version>.apk` + `SHA256SUMS.txt` on every `main` update.
