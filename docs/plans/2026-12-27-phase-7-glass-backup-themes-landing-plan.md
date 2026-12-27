# Phase 7 — Glass Surfaces, OLED Themes, JSON Settings Backup, Agent Guide & Landing Page (Lume v2.8.0)

**Date:** 2026-12-27
**Base Revision:** `lume-compose-v2.7` (`versionCode = 10`, `2.7.0`)
**Target Revision:** `lume-compose-v2.8` (`versionCode = 11`, `2.8.0`)

## Planned Changes
1. **Glass Surface Layer (`LumeGlass.kt`):**
   - Introduce reusable translucent glass surface tokens/modifiers aligned with `LumeColors` and `LumeTokens`.
   - Enforce an automatic reduced-transparency opaque OLED fallback when **Night Mode** or **overheating** protection is active.
2. **Curated OLED Theme Presets (`LumeThemes.kt`):**
   - Add 7 curated OLED theme presets built on `#000000` primary background and verified with `LumeColors.onAccentColor(...)` and WCAG 2.1 AA (`>= 4.5:1`) contrast checks.
   - Surface preset selection inside Settings while preserving individual accent overrides.
3. **JSON Settings Backup & Restore (`SettingsBackupCodec.kt`):**
   - Add pure JVM-testable JSON export/import codec for `StandBySettings` so users can back up and restore configurations cleanly across `allowBackup="false"` installs and debug → signed-release uninstall migrations.
   - Validate schema/bounds strictly on import and expose Export/Import actions in `SettingsActivity.kt`.
4. **Convention-First Documentation & Landing Page (`AGENTS.md`, `README.md`, Landing Page):**
   - Add `AGENTS.md` documenting hard guardrails, AGP 9.5.3 / Kotlin 2.5.0 build constraints, OLED design tokens, real architecture map, signing contract, and verification commands.
   - Sync `README.md` to `v2.8.0` and add a lightweight product landing page highlighting the 9 clock faces, 3 bedside pages, signing verification, and GitHub Releases download.
5. **Verification & Unit Tests:**
   - Add JVM unit tests covering `LumeThemes` WCAG contrast across all 7 presets, `LumeGlass` reduced-transparency fallback logic, and `SettingsBackupCodec` round-trip/malformed-input handling.
   - Verify with `./gradlew testDebugUnitTest lintRelease assembleDebug assembleRelease` and CI emulator smoke test (`.github/scripts/emulator-smoke-test.sh`).
