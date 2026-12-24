# Phase 3C — Interactive Depth & Visual Craft Plan (Lume v2.3)

**Date:** 2026-12-24
**Base Revision:** `lume-compose-v2.2` (`versionCode = 5`, `2.2.0-lume`)
**Target Revision:** `lume-compose-v2.3` (`versionCode = 6`, `2.3.0-lume`)
**Selected Architecture:** Option 1 — Full Interactive Craft Pack (zero new Gradle dependencies, pure JVM-testable math)

## Tasks
1. **Preferences & Version Bump:**
   - Bump `app/build.gradle.kts` (`versionCode = 6`, `versionName = "2.3.0-lume"`).
   - Add `ambientAlbumGlowEnabled` (default `true`) and `worldTimeCitiesCsv` (default `"DEL,LON,NYC,TYO"`) to `StandByPreferences.kt`.
2. **Independent Vertical Widget Stacks & Active-Face Clock Slot:**
   - Upgrade `WidgetsPage.kt` so left and right slots each use an independent `VerticalPager` over `WidgetType.entries` with vertical stack indicator dots and compact tap-to-cycle fallback.
   - Render the user's currently selected `ClockFaceId` inside `WidgetType.CLOCK` (respecting compact layout and `use24Hour`).
   - Update `ClockTickPolicy.kt` so `WidgetsPage` only ticks at VSync/8Hz when the selected face is analog.
3. **Pure-Kotlin Ambient Album-Art Glow (`AlbumGlowExtractor.kt` + `MediaPage.kt`):**
   - Extract a muted, saturation-tuned ARGB background tint from album artwork on `Dispatchers.Default` with zero extra dependencies.
   - Animate smoothly in `MediaPage.kt` (`animateColorAsState(600ms)`) and drop cleanly to pure `#000000` in Night Mode, Overheat Guard, or when disabled.
4. **Photo Crossfades, Contrast Scrim & Night Dimming (`PhotosPage.kt`):**
   - Smooth `Crossfade(tween(900))` transitions, top-right dark gradient scrim behind the clock readout, and `0.38f` alpha dimming during Night Mode.
5. **Horology Craft — Chronograph Tachymeter/Splits & Customizable World Time:**
   - Upgrade `ChronoStateHolder.kt` with `LAP` split recording (up to 5 splits with delta) and pure tachymeter calculation (`3600 / seconds` for `7.2s..60s`).
   - Upgrade `ChronographAnalogFace.kt` with outer tachymeter bezel ticks/labels, live units/hr readout, and `LAP` (while running) / `RESET` (when paused) 4 o'clock pusher.
   - Add `WorldTimeCatalog.kt` (12 horology cities) with CSV persistence, tap-to-cycle rows on `WorldTimeAnalogFace.kt`, UTC offsets, and day/night dots.
6. **Unit Tests (`LumePhase3CUnitTest.kt`):**
   - Test `AlbumGlowExtractor`, Chronograph tachymeter + lap splits, `WorldTimeCatalog` CSV parsing/cycling, and updated `ClockTickPolicy`.
