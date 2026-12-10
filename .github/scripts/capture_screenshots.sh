#!/usr/bin/env bash
set -euo pipefail

mkdir -p screenshots

echo "Checking display geometry..."
adb shell wm size
adb shell wm density

PHYS_SIZE="$(adb shell wm size | tr -d '\r' | awk '/Physical size:/ {print $3}')"
PHYS_W="${PHYS_SIZE%x*}"
PHYS_H="${PHYS_SIZE#*x}"
if [ -n "$PHYS_W" ] && [ -n "$PHYS_H" ] && [ "$PHYS_H" -gt "$PHYS_W" ]; then
    adb shell wm size 1080x1920
    adb shell wm density 320
    adb shell settings put system accelerometer_rotation 0
    adb shell settings put system user_rotation 1
else
    adb shell wm size 1920x1080
    adb shell wm density 320
    adb shell settings put system accelerometer_rotation 0
    adb shell settings put system user_rotation 0
fi

adb shell input keyevent 82 || true
sleep 2
adb shell wm size

# Install lightweight CI demo TV banner apps BEFORE launcher so Favorites/OTT seed cleanly
bash .github/scripts/install_demo_tv_apps.sh

echo "Installing Android Tv Launcher APK..."
adb install -r build/atv-launcher.apk

echo "Stage 1: Home Screen (Hero Clock + Weather + OTT + Favorites)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity
sleep 7
# Step down from top bar through OTT onto Favorites card #2 so card focus & lift show cleanly
adb shell input keyevent 20
sleep 0.4
adb shell input keyevent 20
sleep 0.4
adb shell input keyevent 20
sleep 0.4
adb shell input keyevent 22
sleep 1
adb exec-out screencap -p > screenshots/stage1_home.png

echo "Stage 2: All Apps 2D Grid..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 2
adb shell input keyevent 22
sleep 1
adb exec-out screencap -p > screenshots/stage2_allapps.png

echo "Stage 3: Floating Smoked-Glass Settings Studio..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_settings true
sleep 2
adb shell input keyevent 20
sleep 0.5
adb shell input keyevent 19
sleep 1
adb exec-out screencap -p > screenshots/stage3_settings.png

echo "Stage 4: Live Move Mode..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_move_mode true
sleep 2
adb exec-out screencap -p > screenshots/stage4_move_mode.png

echo "Stage 5: Appearance & Grid Controls..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 2
adb shell input keyevent 20
sleep 0.5
adb shell input keyevent 19
sleep 1
adb exec-out screencap -p > screenshots/stage5_appearance.png

echo "Stage 6: Visual Wallpaper Gallery & Effects..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_wallpaper true
sleep 2
adb shell input keyevent 22
sleep 0.4
adb shell input keyevent 21
sleep 1
adb exec-out screencap -p > screenshots/stage6_wallpaper.png

file screenshots/*.png
ls -lh screenshots/
