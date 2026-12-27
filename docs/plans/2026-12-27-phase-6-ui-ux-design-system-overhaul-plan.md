# Phase 6 — Design-Critique & Design-QA UI/UX System Overhaul (Lume v2.7.0)

**Date:** 2026-12-27
**Base Revision:** `lume-compose-v2.6` (`versionCode = 9`, `2.6.0`)
**Target Revision:** `lume-compose-v2.7` (`versionCode = 10`, `2.7.0`)

## Summary of Design Critique & QA Fixes
1. **WCAG 2.1 AA Accessibility & Color System (`LumeColors.kt`, `LumeTokens.kt`):**
   - Raised `TextMuted` from `#787886` (`4.43:1` / `4.06:1` AA fail) to `#8E8E9E` (`5.97:1` / `5.48:1` AA pass) and introduced structured `LumeSpace`, `LumeRadius`, and `LumeTouch` tokens.
   - Eliminated hardcoded `Color.Black` on accent buttons across `AlarmsTimersOverlay` and `StopwatchCard` (all now use `LumeColors.onAccentColor(accentColor)`).
2. **Unified OLED Component Primitives (`LumeComponents.kt`):**
   - Built `LumePrimaryPillButton`, `LumeSecondaryPillButton`, `LumeDangerPillButton`, `LumeSegmentedTabs`, `LumeStatusBadge`, `LumeEmptyStateCard`, and `lumeSwitchColors`.
3. **Overlay & Bedside Surface Polish:**
   - Overhauled `AlarmsTimersOverlay` (accent-matched switches, `44.dp` day chips & stepper pills, empty-state cards, live timer progress bars), `ChargingPanelOverlay` (area-gradient power curve, peak/0W axis labels, empty state), `StopwatchCard` (persistent `StopwatchStateHolder` + lap deltas), and `StandByRootScreen` (larger bedside HUD targets, smooth `AnimatedVisibility` overlay transitions, haptics).
4. **Settings Hierarchy & Compile Fix (`SettingsActivity.kt`):**
   - Fixed the 8-argument `PermissionStatus(..., fsi, battery)` constructor call, split Settings into cleaner **DIAL & APPEARANCE** and **BEDSIDE & CHARGING** cards, added an `X/8 READY` badge to **ACTIVATION & PERMISSIONS**, and paired `Test Prompt` + `Test Lock (5s)` side by side.
