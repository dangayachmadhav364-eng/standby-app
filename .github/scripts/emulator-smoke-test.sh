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

# Compute dynamic landscape swipe coordinates from framebuffer size
WM_RAW="$(adb shell wm size | tail -n 1 | grep -oE '[0-9]+x[0-9]+' || echo '2400x1080')"
W_VAL="${WM_RAW%x*}"
H_VAL="${WM_RAW#*x}"
if [ "$H_VAL" -gt "$W_VAL" ]; then
  TMP="$W_VAL"; W_VAL="$H_VAL"; H_VAL="$TMP"
fi
X_RIGHT=$((W_VAL * 80 / 100))
X_LEFT=$((W_VAL * 18 / 100))
X_MID=$((W_VAL * 50 / 100))
Y_MID=$((H_VAL * 50 / 100))
Y_LOW=$((H_VAL * 78 / 100))
Y_HIGH=$((H_VAL * 22 / 100))

# 2b. Vertical swipe on Page 0 to exercise additional clock faces
adb shell input swipe "$X_MID" "$Y_LOW" "$X_MID" "$Y_HIGH" 280
sleep 1.5
adb exec-out screencap -p > screenshots/02b_lume_face_next.png
adb shell input swipe "$X_MID" "$Y_LOW" "$X_MID" "$Y_HIGH" 280
sleep 1.5
adb exec-out screencap -p > screenshots/02c_lume_face_alt.png

# 3. Swipe left to Page 1: Widgets (Independent vertical stacks)
adb shell input swipe "$X_RIGHT" "$Y_MID" "$X_LEFT" "$Y_MID" 300
sleep 2
adb exec-out screencap -p > screenshots/03_lume_widgets.png

# 4. Swipe left to Page 2: Dedicated Media Page
adb shell input swipe "$X_RIGHT" "$Y_MID" "$X_LEFT" "$Y_MID" 300
sleep 2
adb exec-out screencap -p > screenshots/04_lume_media.png

# 5. Swipe left to Page 3: Photos Page
adb shell input swipe "$X_RIGHT" "$Y_MID" "$X_LEFT" "$Y_MID" 300
sleep 2
adb exec-out screencap -p > screenshots/05_lume_photos.png

# 6. Capture logcat & fail on uncaught crash, ANR, or native signal
adb logcat -d > screenshots/logcat.txt
if grep -Eq "FATAL EXCEPTION|ANR in com\.personal\.standby|Fatal signal" screenshots/logcat.txt; then
  echo "CRASH / ANR DETECTED IN LOGCAT:"
  grep -EA 30 "FATAL EXCEPTION|ANR in com\.personal\.standby|Fatal signal" screenshots/logcat.txt
  exit 1
fi

# Verify all captured screenshots are non-empty valid PNGs (magic header 89504e470d0a1a0a)
for img in screenshots/01_settings.png screenshots/02_lume_clocks.png screenshots/02b_lume_face_next.png screenshots/02c_lume_face_alt.png screenshots/03_lume_widgets.png screenshots/04_lume_media.png screenshots/05_lume_photos.png; do
  if [ ! -s "$img" ]; then
    echo "ERROR: Missing or empty screenshot: $img"
    exit 1
  fi
  MAGIC="$(head -c 8 "$img" | od -An -tx1 | tr -d ' \n')"
  if [ "$MAGIC" != "89504e470d0a1a0a" ]; then
    echo "ERROR: Invalid PNG header in $img (got $MAGIC)"
    exit 1
  fi
done

echo "Emulator smoke test passed: 7 valid PNG screenshots captured and logcat clean."
