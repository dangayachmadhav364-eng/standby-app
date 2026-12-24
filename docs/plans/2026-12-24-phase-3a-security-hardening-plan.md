# Phase 3A — Security & Privacy Hardening Plan (Lume v2.1)

**Date:** 2026-12-24
**Base Revision:** `lume-compose-v2` (`versionCode = 3`, `2.0.0-lume`)
**Target Revision:** `lume-compose-v2.1` (`versionCode = 4`, `2.1.0-lume`)
**Selected Architecture:** Option 2 — Centralized Safe Network/URI Gate + Lock-Screen Privacy Boundary

## Tasks
1. **Network Security Config & Manifest Export Isolation:**
   - Add `app/src/main/res/xml/network_security_config.xml` blocking cleartext traffic globally.
   - Set `android:usesCleartextTraffic="false"`, `android:networkSecurityConfig="@xml/network_security_config"`, and `LumeActivity` `android:exported="false"` in `app/src/main/AndroidManifest.xml`.
   - Add `app/src/debug/AndroidManifest.xml` overriding `LumeActivity` to `android:exported="true"` strictly for debug CI `adb` launches.
   - Add `app/proguard-rules.pro` and bump `versionCode = 4` / `versionName = "2.1.0-lume"`.
2. **Centralized `SafeNetworkGuard`:**
   - Implement `security/SafeNetworkGuard.kt` enforcing HTTPS-only remote fetches (port 443), DNS/IP SSRF blocking (loopback, private IPv4, CGNAT, link-local/metadata, multicast, IPv6 ULA `fc00::/7`, IPv4-mapped IPv6), validated redirect hops (`<= 2`), bounded stream reads, and image-bomb dimension caps.
   - Route `MediaControllerBridge.kt` (2 MB cap, 320px downsample) and `WeatherRepository.kt` (64 KB cap, `api.open-meteo.com` host lock, 0 redirects) through `SafeNetworkGuard`.
3. **Broadcast Defense-in-Depth:**
   - Validate `intent.action` against an explicit allowlist in `BootReceiver.kt`.
   - Fix leftover `"StandBy Alarm"` label in `AlarmReceiver.kt`.
4. **Lock-Screen Privacy Mode:**
   - Add `lockScreenPrivacyEnabled` (default `true`) in `StandByPreferences.kt` and toggle in `SettingsActivity.kt`.
   - Add `security/KeyguardMonitor.kt` and `security/PrivacyRedactor.kt`.
   - Wire `isDeviceLocked` in `LumeActivity.kt` and `StandByDreamService.kt` into `StandByRootScreen.kt`, masking Calendar event titles, pausing/hiding `PhotosPage`, and blocking Bixby while locked.
5. **Security Unit Tests:**
   - Add `app/src/test/java/com/personal/standby/LumeSecurityUnitTest.kt` verifying URI classification, SSRF IP blocking (IPv4 & IPv6), bounded stream caps, BootReceiver allowlist, and Lock-Screen Privacy redaction.
