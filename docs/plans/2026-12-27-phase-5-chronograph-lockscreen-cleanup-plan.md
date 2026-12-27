# Phase 5 — Tri-Compax Mechanical Chronograph, Lock-Screen Activation & Zero-Warning Kotlin 2.5 Cleanup (Lume v2.6.0)

**Date:** 2026-12-27
**Base Revision:** `lume-compose-v2.5` (`versionCode = 8`, `2.5.0`) + commit `9c6c600`
**Target Revision:** `lume-compose-v2.6` (`versionCode = 9`, `2.6.0`)

## Tasks
1. **Collector-Grade Tri-Compax Chronograph (`ChronographAnalogFace.kt`, `ChronoStateHolder.kt`):**
   - Stepped dark ceramic tachymeter bezel with engraved `TACHY` + full dot/numeral scale, sculpted 2/4 o'clock piston pushers (now directly tappable on the dial), and fluted 3 o'clock winding crown with crown guards.
   - Charcoal radial sunburst dial, 1/5th-second precision chapter ring (300 micro-ticks), applied beveled baton indices (double baton at 12), `LUME · CHRONOGRAPH` + live movement cadence engraving (`36,000 VPH` / `28,800 VPH` / `QUARTZ · 1HZ`), and framed 4:30 date aperture.
   - Three recessed snailed (`azurage`) subdials: 30-minute counter (9 o'clock), 12-hour chronograph totalizer (6 o'clock), and running seconds (3 o'clock), paired with faceted luminous hands and a counterweighted central chronograph sweep hand.
2. **Full Lock-Screen Activation Architecture (`LockScreenLaunchPolicy.kt`, `LockScreenActivateReceiver.kt`, `LumeLaunchRouter.kt`, `ChargingPromptNotifier.kt`, `StandByNotificationListenerService.kt`, `ChargingJobService.kt`, `LumeTileService.kt`, `SettingsActivity.kt`):**
   - Add `USE_FULL_SCREEN_INTENT` + `showOnLockScreen="true"` + Android 14–16 `ActivityOptions.setPendingIntentCreatorBackgroundActivityStartMode(...)` creator BAL opt-in on all Activity `PendingIntent`s.
   - Enable `Auto-Launch on Plug-In (When Locked)` (default ON) so plugging in while locked wakes straight into Lume over the lock screen without unlocking.
   - Back the lock-screen notification's `Activate` button with `LockScreenActivateReceiver` (`setAuthenticationRequired(false)`) and add a **Full-Screen Lock Launch** permission row + **Test Lock-Screen Launch (5s)** helper in Settings.
3. **Zero-Warning Kotlin 2.5 Cleanup + Updater & Weather Polish:**
   - Replace all statement-position unused `runCatching` calls across 13 files with explicit `try / catch` blocks.
   - Fold in commit `9c6c600` (`LocalLocale.current.platformLocale` in `WidgetsPage.kt`).
   - Add non-API `github.com/.../releases/latest` redirect fallback in `ReleaseUpdateChecker.kt` and reverse-geocoded city labels in `WeatherRepository.kt`.
4. **Unit Tests (`LumePhase5UnitTest.kt`):**
   - Add JVM coverage for `LockScreenLaunchPolicy`, 12-hour totalizer & cadence labels, and GitHub redirect fallback parsing.
