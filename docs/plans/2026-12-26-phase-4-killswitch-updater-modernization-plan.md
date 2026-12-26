# Phase 4 — Unplug Killswitch, 20s Reconnect Resume, GitHub Releases Updater, QS Tile, Sleep Timer & Stack Upgrade (Lume v2.5.0)

**Date:** 2026-12-26
**Base Revision:** `lume-compose-v2.4` (`versionCode = 7`, `2.4.0`) + commit `31a7ab5`
**Target Revision:** `lume-compose-v2.5` (`versionCode = 8`, `2.5.0`)

## Tasks
1. **Build Stack & Toolchain Modernization:**
   - Upgrade Gradle to `9.9.4`, AGP to `9.5.3` (migrated to AGP 9 built-in Kotlin; removed `org.jetbrains.kotlin.android` and legacy `kotlinOptions`), Kotlin / Compose compiler plugin to `2.5.0`, `compileSdk = 37`, `targetSdk = 36`.
   - Upgrade AndroidX & Compose libraries to verified Dec 2026 stable releases (`compose-bom:2026.09.00`, `core-ktx:1.19.1`, `activity-compose:1.13.1`, `lifecycle:2.11.0`, `savedstate-ktx:1.5.0`, `datastore-preferences:1.3.0`, `documentfile:1.1.0`, `kotlinx-coroutines-android:1.11.0`) and enable `BuildConfig`.
2. **Immediate Unplug Killswitch + 20-Second Silent Reconnect Resume:**
   - Add `UnplugKillswitchPolicy.kt` (pure JVM-testable) & `UnplugReconnectStore.kt`.
   - Wire immediate disconnect exit across `LumeActivity`, `LumeOverlayService` (in every launch circumstance), and `StandByDreamService`.
   - Wire `StandByNotificationListenerService` + `LumeLaunchRouter.launchForAutoResume(...)` so plugging back in under 20 seconds (`< 20_000L` ms) automatically resumes Lume without showing the permission/activation prompt.
3. **GitHub Releases Update Checker + Auto-Release on Every `main` Update:**
   - Add `ReleaseUpdateChecker.kt` querying `https://api.github.com/repos/dangayachmadhav364-eng/standby-app/releases/latest` via `SafeNetworkGuard`.
   - Surface update banner + manual check row in `SettingsActivity.kt` using `BuildConfig.VERSION_NAME`.
   - Update `.github/workflows/build.yml` so `publish-release` runs automatically on every `main` push (creating or updating `v<versionName>`) as well as `v*` tags and `workflow_dispatch`.
4. **Bedside Polish — Quick Settings Tile, Media Sleep Timer & Weather `°C / °F`:**
   - Add `tile/LumeTileService.kt` for one-tap One UI Quick Settings toggling.
   - Add `media/SleepTimerManager.kt` + `MediaControllerBridge.pause()` + Sleep Timer pill on `MediaPage.kt`.
   - Add `useFahrenheit` preference + `WeatherRepository.formatTemp(...)` + Settings toggle.
5. **Unit Tests (`LumePhase4UnitTest.kt`):**
   - Full JVM tests for `UnplugKillswitchPolicy`, `ReleaseUpdateChecker`, `SleepTimerManager`, and `WeatherRepository.formatTemp`.
