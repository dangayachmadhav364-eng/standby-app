# Phase 3B — Efficiency, Auto-Fade HUD, Responsive Dials & Landscape/Overlay Plan (Lume v2.2)

**Date:** 2026-12-24
**Base Revision:** `lume-compose-v2.1.1` (`versionCode = 4`, `2.1.0-lume`)
**Target Revision:** `lume-compose-v2.2` (`versionCode = 5`, `2.2.0-lume`)
**Selected Architecture:** Option 3 — Pure-Compose Force Landscape in Screen Saver + Optional `TYPE_APPLICATION_OVERLAY` Charging Window

## Tasks
1. **Preferences & Version Foundation:**
   - Bump `app/build.gradle.kts` (`versionCode = 5`, `versionName = "2.2.0-lume"`).
   - Add `TimeFormatMode` (`SYSTEM`, `HOUR_12`, `HOUR_24`), `autoFadeHudEnabled` (default `true`), `forceLandscapeDreamEnabled` (default `true`), and `overlayLaunchEnabled` (default `false`) to `StandByPreferences.kt`.
2. **Adaptive Frame Pacing (`ClockTickPolicy.kt` + `ClockFaceRegistry.kt`):**
   - Implement pure JVM-testable `ClockTickPolicy` (`VSYNC` vs. `125ms` vs. boundary-aligned `1000ms` second ticks) respecting active page, face type, beat mode, chronograph running state, and Overheat Guard.
   - Replace unconditional 60/120Hz ticker in `StandByRootScreen.kt` with `rememberAdaptiveFrameTimeState(tickMode)`.
3. **12h/24h Time Formatting & Responsive Digital Dials:**
   - Add `TimeFormatHelper.kt` (pure JVM-testable 12h/24h formatter).
   - Upgrade `FlipClockFace.kt`, `LargeDigitalFace.kt`, `SolarDigitalFace.kt`, `PhotosPage.kt`, and `WorldTimeAnalogFace.kt` to scale cleanly from `BoxWithConstraints` and honor `use24Hour`.
4. **Auto-Fading Bedside HUD (`StandByRootScreen.kt`):**
   - Fade top-left tune trigger, page dots, and bottom pill bar after 4s of inactivity when enabled and no overlay/alarm is open; wake on single tap or page swipe; prevent accidental taps while faded.
5. **Option 3 — Landscape Screen Saver + Overlay Window Service:**
   - Add `LandscapeDreamWrapper.kt` rotating portrait `StandByDreamService` windows 90 degrees clockwise with swapped constraints so touch coordinates align pixel-for-pixel.
   - Add `overlay/LumeOverlayService.kt` (`TYPE_APPLICATION_OVERLAY`, `exported="false"`, `foregroundServiceType="specialUse"`) and `overlay/LumeLaunchRouter.kt`.
   - Update `AndroidManifest.xml`, `proguard-rules.pro`, `ChargingPromptNotifier.kt` (zero notification trampolines), `LiveClockWidgetProvider.kt`, and `SettingsActivity.kt` (with live **Appear on Top** `READY`/`SETUP` badge, Time Format segmented bar, Auto-Fade HUD, Force Landscape Screen Saver, and Overlay Mode toggles).
6. **Unit Tests:**
   - Add `LumePhase3BUnitTest.kt` covering `ClockTickPolicy`, `TimeFormatHelper`, and `LumeLaunchRouter`.
