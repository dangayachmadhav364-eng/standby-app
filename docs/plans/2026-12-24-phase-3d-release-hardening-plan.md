# Phase 3D — Release & CI Hardening Plan (Lume v2.4.0)

**Date:** 2026-12-24
**Base Revision:** `lume-compose-v2.3` (`versionCode = 6`, `2.3.0-lume`)
**Target Revision:** `lume-compose-v2.4` (`versionCode = 7`, `2.4.0`)
**Distribution Target:** Public GitHub Releases (APK sideloading, not Google Play)

## Tasks
1. **R8 Minification, Resource Shrinking & Release Signing (`app/build.gradle.kts`, `app/proguard-rules.pro`, `res/raw/keep.xml`):**
   - Bump to `versionCode = 7`, `versionName = "2.4.0"` (clean stable release version).
   - Enable `isMinifyEnabled = true` and `isShrinkResources = true` for `release`.
   - Configure env-var-backed `signingConfigs.release` (`LUME_KEYSTORE_PATH`, `LUME_KEYSTORE_PASSWORD`, `LUME_KEY_ALIAS`, `LUME_KEY_PASSWORD`) with APK Signature Scheme v2 + v3 enabled (`v1 = false`).
   - Add `res/raw/keep.xml` so resource shrinking preserves all 1x1 widget dial/hand drawables and launcher/notification vectors.
   - Configure `lint` block (`abortOnError = true`, `checkReleaseBuilds = true`) and add targeted `@SuppressLint("MissingPermission")` annotations where permissions are verified by helper guards (`ChargingPromptNotifier.kt`, `WeatherRepository.kt`).
2. **Manifest & Direct Boot Hardening (`AndroidManifest.xml`, `BootReceiver.kt`, `LumeSecurityUnitTest.kt`):**
   - Remove `LOCKED_BOOT_COMPLETED` from `BootReceiver` (DataStore uses credential-encrypted storage; `BOOT_COMPLETED` reschedules immediately after unlock) and add `UserManager.isUserUnlocked` + `runCatching` guard.
   - Add `<uses-feature android:name="android.hardware.location" android:required="false" />` and `<uses-feature android:name="android.hardware.location.network" android:required="false" />`.
   - Keep `USE_EXACT_ALARM` + `SCHEDULE_EXACT_ALARM` for reliable out-of-the-box alarms on sideloaded public GitHub Releases.
3. **CI & Release Pipeline Hardening (`.github/scripts/emulator-smoke-test.sh`, `.github/workflows/build.yml`, `scripts/setup-release-signing.sh`):**
   - Extract emulator smoke test to `.github/scripts/emulator-smoke-test.sh` so `APK_PATH` persists across commands, remove `continue-on-error: true`, and verify 5 screenshots + clean `logcat.txt`.
   - Upgrade all actions to Node 24-native majors (`checkout@v7`, `setup-java@v6`, `setup-gradle@v6`, `upload-artifact@v7`, `download-artifact@v8`).
   - Run `testDebugUnitTest lintRelease assembleDebug assembleRelease` on every push/PR; verify signed release APK with `apksigner` when secrets exist.
   - Gate `publish-release` on both `build` and `remote-emulator-test`, requiring release signing secrets and uploading both `Lume-<tag>.apk` and `SHA256SUMS.txt`.
4. **Expanded Unit Tests (`LumePhase3DUnitTest.kt`):**
   - Add JUnit coverage for `AlarmJsonCodec`, `AlarmScheduler.computeNextTriggerMillis`, `WeatherRepository.wmoDescription`, and `BootReceiver.shouldProcessBootBroadcast`.
