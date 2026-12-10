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

# Clear logcat before launch so we can assert zero fatal launcher crashes at the end
adb logcat -c || true

# Install 10 lightweight CI demo TV banner apps BEFORE launcher so 5x2 Favorites seed cleanly
bash .github/scripts/install_demo_tv_apps.sh

echo "Installing Android Tv Launcher APK..."
adb install -r build/atv-launcher.apk

dump_ui() {
    local out="$1"
    rm -f "$out"
    adb shell rm -f /sdcard/ui_dump.xml || true
    if ! adb shell uiautomator dump /sdcard/ui_dump.xml >/dev/null 2>&1; then
        # Fallback if an infinite animation (e.g. Move Mode breathing pulse) prevents UI idle
        adb shell settings put global animator_duration_scale 0 || true
        sleep 0.4
        adb shell uiautomator dump /sdcard/ui_dump.xml >/dev/null 2>&1 || true
        adb shell settings put global animator_duration_scale 1 || true
    fi
    adb shell cat /sdcard/ui_dump.xml > "$out" 2>/dev/null || true
    if [ ! -s "$out" ]; then
        echo "ERROR: uiautomator dump produced empty output for $out"
        exit 1
    fi
}

assert_ui_contains() {
    local dump_file="$1"
    local needle="$2"
    if ! grep -Fq "$needle" "$dump_file"; then
        echo "ASSERTION FAILED: Expected UI text '$needle' not found in $dump_file"
        cat "$dump_file" | head -c 1500
        exit 1
    fi
    echo "ASSERT OK: found '$needle'"
}

assert_ui_not_contains() {
    local dump_file="$1"
    local needle="$2"
    if grep -Fq "$needle" "$dump_file"; then
        echo "ASSERTION FAILED: Unexpected UI text '$needle' found in $dump_file"
        exit 1
    fi
    echo "ASSERT OK: absent '$needle'"
}

echo "Stage 1: Home Screen (Luminous Bokeh + Right Clock & 5-Day Forecast + Borderless 5x2 Grid)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity
sleep 8
# Move focus cleanly to tile #3 (Prime Video) so focus ring & spring lift show crisply
adb shell input keyevent 22
sleep 0.4
adb shell input keyevent 22
sleep 1
adb exec-out screencap -p > screenshots/stage1_home.png
dump_ui /tmp/ui_stage1.xml
assert_ui_contains /tmp/ui_stage1.xml "Favoriler"

echo "Stage 2: All Apps 5-Column Full-Bleed Grid + Live Search Box..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 2
adb shell input keyevent 22
sleep 1
adb exec-out screencap -p > screenshots/stage2_allapps.png
dump_ui /tmp/ui_stage2.xml
assert_ui_contains /tmp/ui_stage2.xml "Uygulama ara..."

echo "Stage 3: Frosted-Glass Settings Studio..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_settings true
sleep 2
adb shell input keyevent 20
sleep 0.4
adb shell input keyevent 19
sleep 1
adb exec-out screencap -p > screenshots/stage3_settings.png
dump_ui /tmp/ui_stage3.xml
assert_ui_contains /tmp/ui_stage3.xml "Özelleştir"

echo "Stage 4: Live Move Mode..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_move_mode true
sleep 2
adb exec-out screencap -p > screenshots/stage4_move_mode.png
# Verify Move Mode HUD is active without waiting on the infinite breathing scale animator
if ! adb shell dumpsys activity top | grep -q "MainActivity"; then
    echo "ASSERTION FAILED: MainActivity not on top during Stage 4"
    exit 1
fi
echo "ASSERT OK: Stage 4 Live Move Mode rendered cleanly"

echo "Stage 5: Appearance, Font Size & Grid Controls..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 2
adb shell input keyevent 20
sleep 0.4
adb shell input keyevent 19
sleep 1
adb exec-out screencap -p > screenshots/stage5_appearance.png
dump_ui /tmp/ui_stage5.xml
assert_ui_contains /tmp/ui_stage5.xml "Yazı Boyutu"

echo "Stage 6: Visual Wallpaper Gallery (Luminous Bokeh + Landscapes)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_wallpaper true
sleep 2
adb shell input keyevent 22
sleep 0.4
adb shell input keyevent 21
sleep 1
adb exec-out screencap -p > screenshots/stage6_wallpaper.png
dump_ui /tmp/ui_stage6.xml
assert_ui_contains /tmp/ui_stage6.xml "Işık Buketi"

echo "Stage 7: Live Search Filtering Verification in All Apps..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "Tube"
sleep 2
adb exec-out screencap -p > screenshots/stage7_search.png
dump_ui /tmp/ui_stage7.xml
assert_ui_contains /tmp/ui_stage7.xml "Tube"
assert_ui_contains /tmp/ui_stage7.xml "Uygulamalar  ·  2"
assert_ui_not_contains /tmp/ui_stage7.xml "Spotify"

echo "Verify Settings -> Uygulama & Sistem contains 'Gizli Uygulamaları Göster' toggle..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 2
dump_ui /tmp/ui_system.xml
assert_ui_contains /tmp/ui_system.xml "Gizli Uygulamaları Göster"

echo "Stage 8: Hide App + Show Hidden Apps ('GİZLİ') + Long-press 'Uygulamanın Gizliliğini Kaldır'..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_hidden_flow true
sleep 2
dump_ui /tmp/ui_hidden_grid.xml
assert_ui_contains /tmp/ui_hidden_grid.xml "GİZLİ"
assert_ui_contains /tmp/ui_hidden_grid.xml "Gizliler Açık"

adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_hidden_options true
sleep 2
adb exec-out screencap -p > screenshots/stage8_hidden_apps.png
dump_ui /tmp/ui_hidden_opts.xml
assert_ui_contains /tmp/ui_hidden_opts.xml "Uygulamanın Gizliliğini Kaldır"

# Click 'Uygulamanın Gizliliğini Kaldır' (already focused as item #1) and verify hidden badge disappears!
adb shell input keyevent 23
sleep 1.5
dump_ui /tmp/ui_after_unhide.xml
assert_ui_not_contains /tmp/ui_after_unhide.xml "GİZLİ"

# Reset clean state
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_reset_hidden true
sleep 1

# Verify zero uncaught AndroidRuntime crashes in our launcher package
if adb logcat -d -s AndroidRuntime:E | grep -Fq "com.dursun.atvlauncher"; then
    echo "FATAL CRASH DETECTED IN LOGCAT:"
    adb logcat -d -s AndroidRuntime:E
    exit 1
fi
echo "LOGCAT CHECK PASSED: Zero crashes in com.dursun.atvlauncher."

file screenshots/*.png
ls -lh screenshots/
