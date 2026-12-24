#!/usr/bin/env bash
set -euo pipefail

mkdir -p screenshots
APK_PATH="$(find apk -name '*.apk' | head -n 1)"
if [ -z "$APK_PATH" ]; then
  echo "ERROR: No APK found under apk/"
  exit 1
fi

echo "Installing APK: $APK_PATH"
adb install -r "$APK_PATH"
adb shell pm grant com.personal.standby android.permission.POST_NOTIFICATIONS || true
adb shell pm grant com.personal.standby android.permission.READ_CALENDAR || true
adb shell pm grant com.personal.standby android.permission.ACCESS_COARSE_LOCATION || true
adb logcat -c

# 1. Settings screen (Portrait)
adb shell am start -W -n com.personal.standby/.ui.SettingsActivity
sleep 3
adb exec-out screencap -p > screenshots/01_settings.png

# 2. LumeActivity (Landscape - Page 0: Clocks / Chronograph)
adb shell am start -W -n com.personal.standby/.ui.LumeActivity
sleep 3
adb exec-out screencap -p > screenshots/02_lume_clocks.png

# 3. Swipe left to Page 1: Widgets (Independent vertical stacks)
adb shell input swipe 1800 540 400 540 300
sleep 2
adb exec-out screencap -p > screenshots/03_lume_widgets.png

# 4. Swipe left to Page 2: Dedicated Media Page
adb shell input swipe 1800 540 400 540 300
sleep 2
adb exec-out screencap -p > screenshots/04_lume_media.png

# 5. Swipe left to Page 3: Photos Page
adb shell input swipe 1800 540 400 540 300
sleep 2
adb exec-out screencap -p > screenshots/05_lume_photos.png

# 6. Capture logcat & fail on any uncaught crash
adb logcat -d > screenshots/logcat.txt
if grep -q "FATAL EXCEPTION" screenshots/logcat.txt; then
  echo "CRASH DETECTED IN LOGCAT:"
  grep -A 30 "FATAL EXCEPTION" screenshots/logcat.txt
  exit 1
fi

# Verify all 5 screenshots are non-empty PNGs
for img in screenshots/01_settings.png screenshots/02_lume_clocks.png screenshots/03_lume_widgets.png screenshots/04_lume_media.png screenshots/05_lume_photos.png; do
  if [ ! -s "$img" ]; then
    echo "ERROR: Missing or empty screenshot: $img"
    exit 1
  fi
done

echo "Emulator smoke test passed: 5 screenshots captured and logcat clean."
