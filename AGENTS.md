# AGENTS.md — Lume (`com.personal.standby`)

Convention-first guide for humans and AI coding agents working on **Lume**, an OLED-safe Android bedside StandBy clock built with Jetpack Compose + Material 3.

> **Current repo state:** `app/build.gradle.kts` is at `versionCode = 13`, `versionName = "2.9.5"`. `README.md` still displays `v2.7.0`. Phase 7 additions (`LumeGlass.kt`, `LumeThemes.kt`, `SettingsBackupCodec.kt`, `LumePhase7UnitTest.kt`, and `docs/index.html`) are implemented — see [`docs/plans/2026-12-27-phase-7-glass-backup-themes-landing-plan.md`](docs/plans/2026-12-27-phase-7-glass-backup-themes-landing-plan.md). In-app APK download/SHA-256 verification/install (`ApkUpdateInstaller.kt`, `update_file_paths.xml`, `LumePhase8UnitTest.kt`) is implemented.

---

## 1. Hard Guardrails

### Git & Safety
- Run **Git write commands** (`commit`, `push`, `tag`, `reset`, `rebase`, force operations) **only when explicitly requested by the user**.
- Never commit keystores, passwords, or signing secrets. Release keystores live outside the repo (`~/lume-signing/lume-release.jks`).

### Security Invariants (Do Not Weaken)
- **`android:allowBackup="false"`** in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml) — no unintended cloud/ADB backup of local state.
- **`android:usesCleartextTraffic="false"`** + [`app/src/main/res/xml/network_security_config.xml`](app/src/main/res/xml/network_security_config.xml) (`cleartextTrafficPermitted="false"`, trusts `system` CAs only).
- **Centralized outbound network guard:** Route all untrusted URIs, weather fetches, album art downloads, and GitHub release checks through [`SafeNetworkGuard.kt`](app/src/main/java/com/personal/standby/security/SafeNetworkGuard.kt) (HTTPS-only, port 443/default, no userinfo, SSRF IPv4/IPv6 CIDR filtering, manual validated redirects, host allowlisting, bounded byte reads, image-bomb dimension checks).
- **`LumeActivity` export boundary:** Must stay `android:exported="false"` in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml). Only [`app/src/debug/AndroidManifest.xml`](app/src/debug/AndroidManifest.xml) overrides it to `true` (`tools:replace="android:exported"`) for CI emulator smoke tests.
- **Internal components stay non-exported:** `LumeOverlayService`, `ChargingJobService`, `AlarmRingingService`, `DismissReceiver`, `LockScreenActivateReceiver`, and `AlarmReceiver` must remain `android:exported="false"`.
- **Signed release enforcement in CI:** The `publish-release` job in [`.github/workflows/build.yml`](.github/workflows/build.yml) must fail and refuse to publish if `release_signed != 'true'`. Never publish unsigned or debug APKs to GitHub Releases.

### Unplug Killswitch & 20s Reconnect Contract
- Unplugging while Lume is running **immediately terminates Lume** across every surface (`LumeActivity`, `LumeOverlayService`, `StandByDreamService`).
- Re-plugging within **`20_000L` ms** (`UnplugKillswitchPolicy.RECONNECT_GRACE_MS`) automatically resumes Lume silently without prompting.
- Single source of truth:
  - [`UnplugKillswitchPolicy.kt`](app/src/main/java/com/personal/standby/charging/UnplugKillswitchPolicy.kt) (`RECONNECT_GRACE_MS = 20_000L`, `shouldKillOnBatteryUpdate`, `shouldAutoResume`)
  - [`UnplugReconnectStore.kt`](app/src/main/java/com/personal/standby/charging/UnplugReconnectStore.kt) (volatile in-memory cache + `SharedPreferences` `lume_unplug_killswitch_v1`)
  - [`LockScreenLaunchPolicy.kt`](app/src/main/java/com/personal/standby/charging/LockScreenLaunchPolicy.kt) (pure JVM decision matrix prioritizing `AUTO_RESUME_20S` before locked/prompt branches)

---

## 2. Build Stack & Compiler Constraints

| Component | Version / Value | Source of Truth |
|---|---|---|
| Gradle | `9.9.4` | [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) |
| AGP | `9.5.3` (built-in Kotlin) | [`build.gradle.kts`](build.gradle.kts) |
| Kotlin / Compose Compiler Plugin | `2.5.0` | [`build.gradle.kts`](build.gradle.kts) |
| `compileSdk` | `37` | [`app/build.gradle.kts`](app/build.gradle.kts) |
| `targetSdk` | `36` | [`app/build.gradle.kts`](app/build.gradle.kts) |
| `minSdk` | `34` | [`app/build.gradle.kts`](app/build.gradle.kts) |
| Java / JVM Target | `17` | [`app/build.gradle.kts`](app/build.gradle.kts) |
| Compose BOM | `2026.09.00` | [`app/build.gradle.kts`](app/build.gradle.kts) |
| Build Features | `compose = true`, `buildConfig = true` | [`app/build.gradle.kts`](app/build.gradle.kts) |

### Compiler & Zero-Warning Rules
- **AGP 9 built-in Kotlin:** Do **not** add `org.jetbrains.kotlin.android` or legacy `kotlinOptions {}`. Configure JVM target via `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`.
- **Lint posture:** `abortOnError = true`, `warningsAsErrors = false`, `checkReleaseBuilds = true` (disabled checks in `app/build.gradle.kts`: `GradleDependency`, `AndroidGradlePluginVersion`, `UseExactAlarm`, `ExactAlarm`, `MissingTranslation`).
- **Locale access in Compose:** Use `LocalLocale.current.platformLocale` (see [`WidgetsPage.kt`](app/src/main/java/com/personal/standby/ui/pages/WidgetsPage.kt)).
- **No unused statement-position `runCatching`:** For fire-and-forget side effects, use explicit `try / catch` blocks instead of discarding a `Result` from `runCatching`.
- **Explicit `Modifier.padding` overloads:** Use unambiguous named arguments (e.g., `padding(horizontal = ..., vertical = ...)` or `padding(start = ..., end = ...)`), preferring `LumeSpace` tokens.
- **Compose draw-phase ticking:** Read `rememberAdaptiveFrameTimeState(...)` `.value` **only inside `Canvas` draw scopes** via lambda so recomposition is skipped.

---

## 3. OLED Design System & Accessibility

- **True OLED primary background:** `LumeColors.Background = Color(0xFF000000)` with layered surface hierarchy (`CardSurface #0E0E12`, `ElevatedSurface #18181F`, `SelectedSurface #22222E`, `ControlTrack #14141B`).
- **WCAG 2.1 AA (`>= 4.5:1`):** `TextPrimary` (`#F5F5F7`), `TextSecondary` (`#A6A6B4`), and `TextMuted` (`#8E8E9E`) must all pass `>= 4.5:1` contrast on `Background`, `CardSurface`, and `ElevatedSurface` (verified by [`LumePhase6DesignUnitTest.kt`](app/src/test/java/com/personal/standby/LumePhase6DesignUnitTest.kt)).
- **Dynamic on-accent contrast:** Never hardcode `Color.Black` on accent fills. Always use `LumeColors.onAccentColor(accentColor)` / `LumeColors.onAccentArgb(argb)` (WCAG relative luminance crossover `> 0.179`).
- **Tokens ([`LumeTokens.kt`](app/src/main/java/com/personal/standby/ui/theme/LumeTokens.kt)):**
  - `LumeSpace`: `Xs 4.dp`, `Sm 8.dp`, `Md 12.dp`, `Lg 16.dp`, `Xl 20.dp`, `Xxl 24.dp`
  - `LumeRadius`: `Control 11.dp`, `Chip 14.dp`, `Tile 16.dp`, `Card 20.dp`, `Overlay 24.dp`, `Pill 999.dp`
  - `LumeTouch`: `MinTarget 48.dp`, `CompactTarget 44.dp`, `PillHeight 46.dp`, `PrimaryCtaHeight 54.dp`, `RowMinHeight 52.dp`
- **Primitives ([`LumeComponents.kt`](app/src/main/java/com/personal/standby/ui/components/LumeComponents.kt)):**
  - `LumePrimaryPillButton`, `LumeSecondaryPillButton`, `LumeDangerPillButton`
  - `LumeSegmentedTabs`, `LumeStatusBadge`, `LumeEmptyStateCard`, `lumeSwitchColors`
- **Phase 7 Design Extensions:**
  - [`LumeGlass.kt`](app/src/main/java/com/personal/standby/ui/components/LumeGlass.kt) — pure-Compose translucent glass surface (`LumeGlassSurface`) with automatic **reduced-transparency fallback** to `#000000` in Night Mode and overheating states, plus snapping `LumeWheelPicker` drums.
  - [`LumeThemes.kt`](app/src/main/java/com/personal/standby/ui/theme/LumeThemes.kt) — 7 curated OLED theme presets (`Obsidian`, `Amber`, `Matcha`, `Slate`, `Crimson`, `Horology Gold`, `Mono`) built on `LumeColors` / `LumeTokens`.

---

## 4. Architecture Map

```text
app/src/main/java/com/personal/standby/
├── ui/
│   ├── SettingsActivity.kt              # LAUNCHER activity (exported=true), permissions X/8 summary, updater UI
│   ├── LumeActivity.kt                  # Fullscreen landscape bedside activity (exported=false in main)
│   ├── StandByRootScreen.kt             # HorizontalPager host: Page 0 Clocks + 3 bedside pages
│   ├── theme/
│   │   ├── LumeColors.kt                # OLED palette, 6 accent swatches, WCAG luminance/contrast helpers
│   │   └── LumeTokens.kt                # LumeSpace, LumeRadius, LumeTouch
│   │   └── LumeThemes.kt                # 7 curated OLED theme presets
│   ├── components/
│   │   ├── LumeComponents.kt            # Shared OLED buttons, tabs, badges, empty states, switch colors
│   │   ├── LumeGlass.kt                 # Pure-Compose frosted glass surface & snapping wheel picker
│   │   ├── LumeIcons.kt                 # Vector/drawn iconography
│   │   ├── AlarmsTimersOverlay.kt       # Alarm/timer sheet overlay
│   │   ├── ChargingPanelOverlay.kt      # Charging power telemetry & area-gradient curve
│   │   ├── StopwatchCard.kt             # Bedside stopwatch widget card
│   │   └── StopwatchStateHolder.kt      # Persistent stopwatch state & lap deltas
│   ├── faces/                           # 9 clock faces + registry & timing
│   │   ├── ClockFaceRegistry.kt         # StandByClockFaceHost + rememberAdaptiveFrameTimeState
│   │   ├── ClockTickPolicy.kt           # Adaptive tick-rate logic (VSync / 125ms / 1s)
│   │   ├── TimeFormatHelper.kt          # Pure JVM 12h/24h formatter
│   │   ├── WorldTimeCatalog.kt          # City catalog & CSV defaults (DEL,LON,NYC,TYO)
│   │   ├── ChronoStateHolder.kt         # Chronograph stopwatch/lap state
│   │   ├── ChronographAnalogFace.kt     # 1. Tri-Compax Mechanical Chronograph (default)
│   │   ├── ClassicAnalogFace.kt         # 2. Classic Analog
│   │   ├── MinimalAnalogFace.kt         # 3. Minimal Analog
│   │   ├── RomanAnalogFace.kt           # 4. Roman Analog
│   │   ├── RailwayAnalogFace.kt         # 5. Railway Analog
│   │   ├── WorldTimeAnalogFace.kt       # 6. World Time Analog
│   │   ├── LargeDigitalFace.kt          # 7. Large Digital
│   │   ├── FlipClockFace.kt             # 8. Flip Clock
│   │   └── SolarDigitalFace.kt          # 9. Solar Digital
│   └── pages/                           # 3 bedside pages (Pages 1–3)
│       ├── WidgetsPage.kt               # Page 1: Dual independent widget stacks (Clock/Calendar/Weather/Battery/Stopwatch/Media)
│       ├── MediaPage.kt                 # Page 2: Now Playing + sleep timer + album glow
│       ├── PhotosPage.kt                # Page 3: Local SAF photo frame slideshow
│       └── AlbumGlowExtractor.kt        # Dominant color extraction for ambient glow
├── dream/
│   ├── StandByDreamService.kt           # System Screensaver/DreamService entry point
│   ├── DreamComposeLifecycleOwner.kt    # Compose lifecycle bridge for DreamService
│   └── LandscapeDreamWrapper.kt         # Forced landscape wrapper
├── overlay/
│   ├── LumeOverlayService.kt            # specialUse foreground service overlay window (exported=false)
│   └── LumeLaunchRouter.kt              # Unified launch/auto-resume/BAL opt-in router
├── tile/
│   └── LumeTileService.kt               # One UI / Android Quick Settings tile
├── widget/
│   └── LiveClockWidgetProvider.kt       # Home screen live clock widget provider
├── charging/
│   ├── ChargingJobService.kt            # Scheduled charging trigger job
│   ├── ChargingPromptNotifier.kt        # Plug-in prompt & lock-screen full-screen intent notifier
│   ├── DismissReceiver.kt               # Notification dismiss handler
│   ├── LockScreenActivateReceiver.kt    # No-unlock Activate action receiver
│   ├── LockScreenLaunchPolicy.kt        # Pure JVM plug-in decision matrix
│   ├── UnplugKillswitchPolicy.kt        # Pure JVM killswitch & 20_000L ms window policy
│   └── UnplugReconnectStore.kt          # Volatile + SharedPreferences unplug timestamp store
├── prefs/
│   └── StandByPreferences.kt            # DataStore Preferences ("standby_prefs") & enums/defaults
│   └── SettingsBackupCodec.kt           # Schema v1 JSON export/import codec (JVM-testable)
├── data/
│   ├── AmbientLightMonitor.kt           # Lux sensor monitor for Night Mode
│   ├── BatteryMonitor.kt                # Charging state, wattage/current/temp telemetry
│   ├── BixbyLauncher.kt                 # Optional Bixby/voice assistant launcher
│   ├── CalendarRepository.kt            # READ_CALENDAR agenda loader
│   ├── ReleaseUpdateChecker.kt          # api.github.com + releases/latest redirect fallback
│   └── WeatherRepository.kt             # Weather fetch, reverse geocoding, °C/°F formatting
├── media/
│   ├── StandByNotificationListenerService.kt # Media session + plug-in wake listener
│   ├── MediaControllerBridge.kt         # Playback controls bridge
│   ├── MediaNotificationBridge.kt       # Notification media extraction
│   └── SleepTimerManager.kt             # Bedside media sleep timer
├── alarm/
│   ├── AlarmModels.kt                   # Alarm/timer data models
│   ├── AlarmReceiver.kt                 # Scheduled alarm broadcast receiver (exported=false)
│   ├── AlarmRingingService.kt           # mediaPlayback foreground service (exported=false)
│   ├── AlarmScheduler.kt                # Exact alarm scheduling
│   ├── AlarmStateBus.kt                 # In-process alarm state bus
│   └── BootReceiver.kt                  # BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED reschedule
└── security/
    ├── SafeNetworkGuard.kt              # HTTPS-only, SSRF CIDR filter, redirect & bitmap guards
    ├── KeyguardMonitor.kt               # Lock-screen state helper
    └── PrivacyRedactor.kt               # Lock-screen privacy redaction helpers
```

### Tests, CI & Config
- **Unit tests (31 `@Test` cases across 8 files):**
  - `app/src/test/java/com/personal/standby/LumeCoreUnitTest.kt` (3)
  - `app/src/test/java/com/personal/standby/LumePhase3BUnitTest.kt` (4)
  - `app/src/test/java/com/personal/standby/LumePhase3CUnitTest.kt` (4)
  - `app/src/test/java/com/personal/standby/LumePhase3DUnitTest.kt` (4)
  - `app/src/test/java/com/personal/standby/LumePhase4UnitTest.kt` (4)
  - `app/src/test/java/com/personal/standby/LumePhase5UnitTest.kt` (3)
  - `app/src/test/java/com/personal/standby/LumePhase6DesignUnitTest.kt` (3)
  - `app/src/test/java/com/personal/standby/LumeSecurityUnitTest.kt` (6)
- **CI & scripts:**
  - [`.github/workflows/build.yml`](.github/workflows/build.yml) — `build`, `remote-emulator-test`, `publish-release`
  - [`.github/scripts/emulator-smoke-test.sh`](.github/scripts/emulator-smoke-test.sh) — installs debug APK on API 34 `pixel_6`, captures 7 PNG screenshots (`01_settings.png` through `05_lume_photos.png`), validates PNG magic headers, and fails on `FATAL EXCEPTION` / `ANR` / `Fatal signal` in logcat
  - [`scripts/setup-release-signing.sh`](scripts/setup-release-signing.sh) — generates PKCS12 RSA-4096 keystore outside Git and prints `gh secret set` commands
- **Manifests & R8:**
  - [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml)
  - [`app/src/debug/AndroidManifest.xml`](app/src/debug/AndroidManifest.xml)
  - [`app/src/main/res/xml/network_security_config.xml`](app/src/main/res/xml/network_security_config.xml)
  - [`app/proguard-rules.pro`](app/proguard-rules.pro)

---

## 5. Release & Signing Contract

- **Release assets published by CI:**
  - `Lume-v<versionName>.apk` (renamed from `app/build/outputs/apk/release/app-release.apk`)
  - `SHA256SUMS.txt` (`sha256sum` of the release APK)
- **Signing configuration ([`app/build.gradle.kts`](app/build.gradle.kts)):**
  - `enableV1Signing = false`, `enableV2Signing = true`, `enableV3Signing = true` (APK Signature Scheme v2 + v3)
  - `isDebuggable = false`, `isMinifyEnabled = true`, `isShrinkResources = true`
  - Certificate DN generated by [`scripts/setup-release-signing.sh`](scripts/setup-release-signing.sh): `CN=Lume Release, O=Lume, C=IN` (RSA-4096, PKCS12, alias `lume-release`)
  - Required GitHub Actions secrets: `LUME_KEYSTORE_BASE64`, `LUME_KEYSTORE_PASSWORD`, `LUME_KEY_ALIAS`, `LUME_KEY_PASSWORD`
- **CI verification:** When secrets are present, `build.yml` runs `apksigner verify --verbose --print-certs` on `app-release.apk`. `publish-release` auto-publishes on `main` pushes, `v*` tags, and `workflow_dispatch`, and aborts if `release_signed != 'true'`.
- **Debug → Release migration:** Android refuses in-place upgrades when signing certificates differ (`CN=Android Debug` vs `CN=Lume Release`). Users migrating from a debug build to a signed release build must **uninstall the debug app first** and install `Lume-v<versionName>.apk`.
- **Preserving setup across reinstalls:** Use JSON Export/Import via [`SettingsBackupCodec.kt`](app/src/main/java/com/personal/standby/prefs/SettingsBackupCodec.kt) in `SettingsActivity` to export `StandBySettings` before uninstalling and re-import after installing the signed release APK (also mitigates `android:allowBackup="false"`).

---

## 6. Verification Command

Run the full local check before finalizing changes:

```bash
./gradlew testDebugUnitTest lintRelease assembleDebug assembleRelease
```

In CI ([`.github/workflows/build.yml`](.github/workflows/build.yml)):
1. **`build`:** Runs `gradle testDebugUnitTest lintRelease assembleDebug assembleRelease` on JDK 17 + Gradle `9.9.4` + Android SDK API 37 + Build Tools `36.0.0`, verifies signed release APK via `apksigner` when secrets are set, and uploads debug/release APKs (plus lint report on failure).
2. **`remote-emulator-test`:** Boots an Android 14 (`api-level: 34`, `x86_64`, `google_apis`, `pixel_6`) emulator and executes `bash .github/scripts/emulator-smoke-test.sh` (uploads `screenshots/` and `logcat.txt`).
3. **`publish-release`:** Enforces `release_signed == 'true'`, produces `Lume-v<versionName>.apk` and `SHA256SUMS.txt`, and creates/updates the GitHub Release.
