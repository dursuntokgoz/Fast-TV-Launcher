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

echo "Installing Fast TV Launcher APK..."
adb install -r build/atv-launcher.apk

# Prevent stock Quickstep launcher ANR dialogs from overlaying CI screenshots after batch APK installs
adb shell settings put secure anr_show_background 0 || true
adb shell am force-stop com.android.launcher3 || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true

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
        cat "$dump_file" | head -c 1800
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

log_focused_node() {
    local dump_file="$1"
    python3 - "$dump_file" <<'PYEOF'
import sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
root = tree.getroot()
focused = [el for el in root.iter('node') if el.attrib.get('focused') == 'true']
if not focused:
    print("FOCUS INFO: none")
else:
    for f in focused:
        texts = [c.attrib.get('text') for c in f.iter('node') if c.attrib.get('text')]
        print(f"FOCUS INFO: class={f.attrib.get('class')} bounds={f.attrib.get('bounds')} texts={texts[:4]}")
PYEOF
}

assert_focused_contains() {
    local dump_file="$1"
    local needle="$2"
    python3 - "$dump_file" "$needle" <<'PYEOF'
import sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
needle = sys.argv[2]
for el in tree.getroot().iter('node'):
    if el.attrib.get('focused') == 'true':
        texts = [c.attrib.get('text', '') for c in el.iter('node')]
        if any(needle in t for t in texts):
            print(f"ASSERT FOCUS OK: focused node contains '{needle}'")
            sys.exit(0)
        print(f"ASSERT FOCUS FAILED: focused node texts={texts}, expected '{needle}'")
        sys.exit(1)
print(f"ASSERT FOCUS FAILED: no focused node found, expected '{needle}'")
sys.exit(1)
PYEOF
}

echo "Stage 1: Home Screen (Luminous Bokeh + Right Clock & 5-Day Forecast + Borderless 5x2 Grid)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity
sleep 8
# Move focus cleanly on Home Favorites row so focus ring & spring lift show crisply
adb shell input keyevent 22
sleep 0.4
adb shell input keyevent 22
sleep 1
adb exec-out screencap -p > screenshots/stage1_home.png
dump_ui /tmp/ui_stage1.xml
assert_ui_contains /tmp/ui_stage1.xml "Favoriler"
log_focused_node /tmp/ui_stage1.xml

echo "Stage 2: All Apps 5-Column Full-Bleed Grid + Live Search Box..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 2
dump_ui /tmp/ui_stage2_before.xml
log_focused_node /tmp/ui_stage2_before.xml
adb shell input keyevent 22
sleep 1
adb exec-out screencap -p > screenshots/stage2_allapps.png
dump_ui /tmp/ui_stage2.xml
assert_ui_contains /tmp/ui_stage2.xml "Uygulama ara..."
log_focused_node /tmp/ui_stage2.xml
assert_focused_contains /tmp/ui_stage2.xml "Camera"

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
assert_focused_contains /tmp/ui_stage3.xml "Görünüm ve Grid"

echo "Stage 4: Live Move Mode..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_move_mode true
sleep 2
adb exec-out screencap -p > screenshots/stage4_move_mode.png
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
assert_focused_contains /tmp/ui_stage5.xml "Ana Ekran Düzeni"

echo "Stage 6: Visual Wallpaper Gallery (Luminous Bokeh + Landscapes) & Focus Preservation..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_wallpaper true
sleep 2
adb shell input keyevent 22
sleep 0.4
adb shell input keyevent 21
sleep 1
adb exec-out screencap -p > screenshots/stage6_wallpaper.png
dump_ui /tmp/ui_stage6.xml
assert_ui_contains /tmp/ui_stage6.xml "Işık Buketi"
assert_focused_contains /tmp/ui_stage6.xml "Işık Buketi"

# Verify clicking a non-first wallpaper keeps focus on THAT wallpaper (regression check!)
adb shell input keyevent 22
sleep 0.3
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage6_select.xml
assert_focused_contains /tmp/ui_stage6_select.xml "Dağ Manzarası"
# Restore default Luminous Bokeh wallpaper
adb shell input keyevent 21
sleep 0.3
adb shell input keyevent 23
sleep 0.6

echo "Stage 7: Live Search Filtering + Empty-State Clear + BACK Recovery..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "Tube"
sleep 2
adb exec-out screencap -p > screenshots/stage7_search.png
dump_ui /tmp/ui_stage7.xml
assert_ui_contains /tmp/ui_stage7.xml "Tube"
assert_ui_contains /tmp/ui_stage7.xml "Uygulamalar  ·  2"
assert_ui_not_contains /tmp/ui_stage7.xml "Spotify"

# Verify BACK clears search query without exiting All Apps
adb shell input keyevent 4
sleep 1
dump_ui /tmp/ui_stage7_back.xml
assert_ui_contains /tmp/ui_stage7_back.xml "Uygulamalar  ·  24"
assert_ui_contains /tmp/ui_stage7_back.xml "Uygulama ara..."

# Verify 0-result query shows 'Aramayı Temizle' with focus & restores all apps on click
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "zzzzz"
sleep 1.5
dump_ui /tmp/ui_stage7_empty.xml
assert_ui_contains /tmp/ui_stage7_empty.xml "eşleşen uygulama bulunamadı"
assert_ui_contains /tmp/ui_stage7_empty.xml "Aramayı Temizle"
assert_focused_contains /tmp/ui_stage7_empty.xml "Aramayı Temizle"
adb shell input keyevent 23
sleep 1
dump_ui /tmp/ui_stage7_cleared.xml
assert_ui_contains /tmp/ui_stage7_cleared.xml "Uygulamalar  ·  24"

# Verify clicking a filter chip preserves focus on that chip (no focus drop on rebuildFilterChips)
adb shell input keyevent 22
sleep 0.2
adb shell input keyevent 22
sleep 0.2
adb shell input keyevent 22
sleep 0.2
adb shell input keyevent 22
sleep 0.2
adb shell input keyevent 19
sleep 0.4
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage7_chip.xml
python3 - /tmp/ui_stage7_chip.xml <<'PYEOF'
import sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
for el in tree.getroot().iter('node'):
    if el.attrib.get('focused') == 'true':
        t = el.attrib.get('text', '')
        print(f"FILTER CHIP FOCUS CHECK: focused='{t}'")
        if t in ("Favoriler", "Medya & TV", "Tümü", "Oyunlar", "Araçlar"):
            sys.exit(0)
        print(f"ASSERT CHIP FOCUS FAILED: focus escaped to '{t}'")
        sys.exit(1)
print("ASSERT CHIP FOCUS FAILED: focus lost completely after clicking filter chip")
sys.exit(1)
PYEOF

echo "Stage 8: Real Long-Press Hide -> Settings 'Gizli Uygulamaları Göster' -> Long-Press Unhide..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.5
dump_ui /tmp/ui_stage8_start.xml
assert_focused_contains /tmp/ui_stage8_start.xml "Calendar"

# Real D-Pad long-press on Calendar (item #0) to open App Options dialog
adb shell input keyevent --longpress 23
sleep 1.2
dump_ui /tmp/ui_stage8_menu.xml
assert_ui_contains /tmp/ui_stage8_menu.xml "Uygulamayı Gizle"

# Navigate to 'Uygulamayı Gizle' (index 2: Taşı -> Favorilere Ekle -> Uygulamayı Gizle) and click
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 23
sleep 1.2
dump_ui /tmp/ui_stage8_after_hide.xml
assert_ui_contains /tmp/ui_stage8_after_hide.xml "Uygulamalar  ·  23"
assert_ui_not_contains /tmp/ui_stage8_after_hide.xml "Calendar"

# Open Settings -> Uygulama & Sistem, assert 'Gizli Uygulamaları Göster' & '1 gizli', and toggle ON
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.5
dump_ui /tmp/ui_system.xml
assert_ui_contains /tmp/ui_system.xml "Gizli Uygulamaları Göster"
assert_ui_contains /tmp/ui_system.xml "1 gizli"
assert_focused_contains /tmp/ui_system.xml "Gizli Uygulamaları Göster"
adb shell input keyevent 23
sleep 1

# Close Settings Drawer (BACK -> root -> BACK -> All Apps)
adb shell input keyevent 4
sleep 0.5
adb shell input keyevent 4
sleep 1.2
dump_ui /tmp/ui_hidden_grid.xml
assert_ui_contains /tmp/ui_hidden_grid.xml "GİZLİ"
assert_ui_contains /tmp/ui_hidden_grid.xml "Gizliler Açık (1)"
assert_focused_contains /tmp/ui_hidden_grid.xml "Calendar"

# Real D-Pad long-press on hidden Calendar -> assert 'Uygulamanın Gizliliğini Kaldır' & capture screenshot
adb shell input keyevent --longpress 23
sleep 1.2
adb exec-out screencap -p > screenshots/stage8_hidden_apps.png
dump_ui /tmp/ui_hidden_opts.xml
assert_ui_contains /tmp/ui_hidden_opts.xml "Uygulamanın Gizliliğini Kaldır"
assert_focused_contains /tmp/ui_hidden_opts.xml "Uygulamanın Gizliliğini Kaldır"

# Click 'Uygulamanın Gizliliğini Kaldır' and verify hidden badge disappears & Calendar returns
adb shell input keyevent 23
sleep 1.5
dump_ui /tmp/ui_after_unhide.xml
assert_ui_not_contains /tmp/ui_after_unhide.xml "GİZLİ"
assert_ui_contains /tmp/ui_after_unhide.xml "Uygulamalar  ·  24"

echo "Stage 9: Worst-Case Layout Stress Test (OTT=ON + FONT_XLARGE + LABEL_ALWAYS + Square Check)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_reset_hidden true
sleep 1
# Open Settings -> Widget Yönetimi -> toggle OTT & TV Kanalları ON (row index 5)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_settings true
sleep 1
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
# Inside Widget Yönetimi: focus is at row 1 (Saat Widget'ı); move down 4 to row 5 (OTT & TV Kanalları)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 23
sleep 0.8

# Open Appearance -> Yazı Boyutu = Çok Büyük (row 2, click 2x) & Uygulama İsimleri = Her Zaman (row 8, click 1x)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 23
sleep 0.3
for _ in 1 2 3 4 5 6; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 0.5
dump_ui /tmp/ui_stress_settings.xml
assert_ui_contains /tmp/ui_stress_settings.xml "Çok Büyük"
assert_ui_contains /tmp/ui_stress_settings.xml "Her Zaman"

# Close Settings Drawer to inspect Home under worst-case stress
adb shell input keyevent 4
sleep 0.4
adb shell input keyevent 4
sleep 1.2
dump_ui /tmp/ui_stress_home.xml
assert_ui_contains /tmp/ui_stress_home.xml "Canlı TV &amp; Yayınlar"
assert_ui_contains /tmp/ui_stress_home.xml "Favoriler"
assert_ui_contains /tmp/ui_stress_home.xml "YouTube"
python3 - /tmp/ui_stress_home.xml <<'PYEOF'
import re, sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
max_bottom = 0
overflow_nodes = []
found_labels = {}
for el in tree.getroot().iter('node'):
    b = el.attrib.get('bounds', '')
    t = el.attrib.get('text', '')
    m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
    if m:
        x1, y1, x2, y2 = map(int, m.groups())
        if y2 > max_bottom:
            max_bottom = y2
        if y2 > 1080:
            overflow_nodes.append((t, b))
        for key in ("Canlı TV & Yayınlar", "Favoriler", "YouTube"):
            if key in t and (y2 - y1) > 0 and y2 <= 1080:
                found_labels[key] = b
print(f"STRESS BOUNDS CHECK: max_bottom={max_bottom}px, overflow_count={len(overflow_nodes)}, labels={found_labels}")
if overflow_nodes:
    print("VERTICAL OVERFLOW DETECTED:", overflow_nodes[:8])
    sys.exit(1)
for key in ("Canlı TV & Yayınlar", "Favoriler", "YouTube"):
    if key not in found_labels:
        print(f"MISSING OR CLIPPED ELEMENT ON STRESS HOME: {key}")
        sys.exit(1)
PYEOF

# Verify Square card aspect ('Kare') actually produces square-ish Home tiles (not wide rectangles!)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1
# Row 4 = Kart Biçimi (from row 1: down 3)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.5
dump_ui /tmp/ui_square_settings.xml
assert_ui_contains /tmp/ui_square_settings.xml "Kare"
adb shell input keyevent 4
sleep 0.4
adb shell input keyevent 4
sleep 1
dump_ui /tmp/ui_square_home.xml
python3 - /tmp/ui_square_home.xml <<'PYEOF'
import re, sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
# Find YouTube text label inside Favorites and check its parent card wrapper width vs height
for el in tree.getroot().iter('node'):
    if el.attrib.get('focused') == 'true':
        b = el.attrib.get('bounds', '')
        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            w, h = x2 - x1, y2 - y1
            ratio = w / max(1, h)
            print(f"SQUARE ASPECT CHECK: focused card bounds={b} w={w} h={h} ratio={ratio:.2f}")
            if ratio > 1.25:
                print(f"ASSERT SQUARE FAILED: card too wide (ratio={ratio:.2f})")
                sys.exit(1)
            sys.exit(0)
print("SQUARE ASPECT CHECK: warning - no focused card found")
PYEOF

# Restore Dikdörtgen aspect & Normal font after Stage 9 stress test
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1
# Row 2 = Yazı Boyutu (currently Çok Büyük -> click 2x -> Küçük -> Normal)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.2
adb shell input keyevent 23
sleep 0.2
# Row 4 = Kart Biçimi (down 2 -> click 1x -> Dikdörtgen)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.4
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.8

echo "Stage 10: Per-App Tile Customization Studio (Custom Name + Color Preset + Reset)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.5
dump_ui /tmp/ui_stage10_start.xml
assert_focused_contains /tmp/ui_stage10_start.xml "Camera"

# Long-press Camera -> index 3 is 'Kartı Özelleştir'
adb shell input keyevent --longpress 23
sleep 1.2
dump_ui /tmp/ui_stage10_opts.xml
assert_ui_contains /tmp/ui_stage10_opts.xml "Kartı Özelleştir"
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 23
sleep 1.0
adb exec-out screencap -p > screenshots/stage10_tile_custom.png
dump_ui /tmp/ui_stage10_studio.xml
assert_ui_contains /tmp/ui_stage10_studio.xml "Uygulama Adını Değiştir"
assert_ui_contains /tmp/ui_stage10_studio.xml "Kart Rengini Seç"

# Rename Camera -> CameraPro
adb shell input keyevent 23
sleep 0.8
adb shell input text "Pro"
sleep 0.4
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 23
sleep 1.2
dump_ui /tmp/ui_stage10_renamed.xml
assert_ui_contains /tmp/ui_stage10_renamed.xml "CameraPro"

# Apply custom color preset 'Zümrüt'
adb shell input keyevent --longpress 23
sleep 1.0
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
# Row 1 = Kart Rengini Seç
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage10_colors.xml
assert_ui_contains /tmp/ui_stage10_colors.xml "Zümrüt"
# Select Zümrüt (index 2: Otomatik -> Saf İnci -> Zümrüt)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 1.0
dump_ui /tmp/ui_stage10_colored.xml
assert_ui_contains /tmp/ui_stage10_colored.xml "CameraPro"

echo "Stage 11: JSON Backup & Restore End-to-End Verification..."
# Open Uygulama & Sistem -> Row 5 = Ayarları Yedekle / Geri Yükle (from Row 1: down 4)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
for _ in 1 2 3 4; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage11_backup_menu.xml
assert_ui_contains /tmp/ui_stage11_backup_menu.xml "Yedekle (Yerel JSON Dosyası)"
assert_ui_contains /tmp/ui_stage11_backup_menu.xml "Geri Yükle (Yerel JSON Yedeği)"
# Export JSON backup (index 0)
adb shell input keyevent 23
sleep 1.0

# Reset CameraPro customization back to Camera
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
adb shell input keyevent --longpress 23
sleep 1.0
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage11_studio_reset.xml
assert_ui_contains /tmp/ui_stage11_studio_reset.xml "Kart Görünümünü Sıfırla"
# Index 4 = Kart Görünümünü Sıfırla
for _ in 1 2 3 4; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 1.2
dump_ui /tmp/ui_stage11_after_reset.xml
assert_ui_not_contains /tmp/ui_stage11_after_reset.xml "CameraPro"
assert_ui_contains /tmp/ui_stage11_after_reset.xml "Camera"

# Restore from JSON backup -> CameraPro must come back!
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
for _ in 1 2 3 4; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 0.8
# Index 1 = Geri Yükle (Yerel JSON Yedeği)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 1.5
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
dump_ui /tmp/ui_stage11_restored.xml
assert_ui_contains /tmp/ui_stage11_restored.xml "CameraPro"

# Cleanly reset CameraPro back to Camera
adb shell input keyevent --longpress 23
sleep 1.0
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
for _ in 1 2 3 4; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 1.0

echo "Stage 12: RAM Boost, v6.0 System Panel, Smart Category Filters (Oyunlar/Araçlar) & Zero-Crash Check..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
dump_ui /tmp/ui_stage12_system.xml
assert_ui_contains /tmp/ui_stage12_system.xml "Belleği Rahatlat (RAM Temizle)"
assert_ui_contains /tmp/ui_stage12_system.xml "Varsayılan Başlatıcı"
assert_ui_contains /tmp/ui_stage12_system.xml "Ayarları Yedekle / Geri Yükle"
assert_ui_contains /tmp/ui_stage12_system.xml "Ayar &amp; Gizli Uygulama PIN Kilidi"
# Focus Row 3 = Belleği Rahatlat (from Row 1: down 2) and capture screenshot + trigger boost
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.4
adb exec-out screencap -p > screenshots/stage12_system_v6.png
dump_ui /tmp/ui_stage12_ram_focus.xml
assert_focused_contains /tmp/ui_stage12_ram_focus.xml "Belleği Rahatlat"
adb shell input keyevent 23
sleep 1.2
dump_ui /tmp/ui_stage12_after_boost.xml
assert_ui_contains /tmp/ui_stage12_after_boost.xml "Boş:"

# Verify Oyunlar & Araçlar category chips in All Apps
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
dump_ui /tmp/ui_stage12_cats.xml
assert_ui_contains /tmp/ui_stage12_cats.xml "Oyunlar"
assert_ui_contains /tmp/ui_stage12_cats.xml "Araçlar"

echo "Stage 13: 4-Digit PIN Lock, Optional 2nd Home Section Bounds & Custom 16:9 Banner File..."
# 13A: 4-digit PIN lock end-to-end (set 1234 -> KEYCODE_SETTINGS -> wrong PIN 9999 rejected -> 1234 accepted -> toggle close -> disable)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
for _ in 1 2 3 4 5; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage13_pin_set.xml
assert_ui_contains /tmp/ui_stage13_pin_set.xml "4 Haneli PIN Belirle"
adb shell input keyevent 8 9 10 11
sleep 1.0
dump_ui /tmp/ui_stage13_pin_active.xml
assert_ui_contains /tmp/ui_stage13_pin_active.xml "Aktif (4 Hane)"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.8

# Trigger Settings via KEYCODE_SETTINGS (176) -> PIN modal must appear; wrong PIN 9999 must fail
adb shell input keyevent 176
sleep 0.8
dump_ui /tmp/ui_stage13_pin_prompt.xml
assert_ui_contains /tmp/ui_stage13_pin_prompt.xml "PIN Kilidi"
adb shell input keyevent 16 16 16 16
sleep 0.8
dump_ui /tmp/ui_stage13_pin_wrong.xml
assert_ui_not_contains /tmp/ui_stage13_pin_wrong.xml "Görünüm ve Grid"

# Trigger Settings again -> enter 1234 -> Settings must open; KEYCODE_SETTINGS again must close without re-prompting PIN
adb shell input keyevent 176
sleep 0.8
adb shell input keyevent 8 9 10 11
sleep 1.0
dump_ui /tmp/ui_stage13_pin_ok.xml
assert_ui_contains /tmp/ui_stage13_pin_ok.xml "Görünüm ve Grid"
adb shell input keyevent 176
sleep 0.8
dump_ui /tmp/ui_stage13_pin_toggle_close.xml
assert_ui_not_contains /tmp/ui_stage13_pin_toggle_close.xml "PIN Kilidi"
assert_ui_not_contains /tmp/ui_stage13_pin_toggle_close.xml "Görünüm ve Grid"

# Verify exported open_system intent cannot bypass PIN lock, then unlock and disable PIN (1234)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
dump_ui /tmp/ui_stage13_intent_pin_guard.xml
assert_ui_contains /tmp/ui_stage13_intent_pin_guard.xml "PIN Kilidi"
adb shell input keyevent 8 9 10 11
sleep 1.2
for _ in 1 2 3 4 5; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 0.8
adb shell input keyevent 8 9 10 11
sleep 1.0
dump_ui /tmp/ui_stage13_pin_off.xml
assert_ui_contains /tmp/ui_stage13_pin_off.xml "Kapalı"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.6

# 13B: Enable optional 2nd Home Section (Medya & TV) with OTT=ON + LABEL_ALWAYS -> verify zero vertical clipping
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1.2
for _ in 1 2 3 4 5 6 7 8 9 10; do
    adb shell input keyevent 20
    sleep 0.18
done
# Kapalı -> Oyunlar -> Medya & TV
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 23
sleep 0.5
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 1.0
dump_ui /tmp/ui_stage13_second_sec.xml
assert_ui_contains /tmp/ui_stage13_second_sec.xml "Medya &amp; TV"
python3 - << 'PYEOF'
import xml.etree.ElementTree as ET, re, sys
tree = ET.parse('/tmp/ui_stage13_second_sec.xml')
max_bottom = 0
for el in tree.getroot().iter('node'):
    b = el.attrib.get('bounds', '')
    m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
    if not m:
        continue
    top, bottom = int(m.group(2)), int(m.group(4))
    if el.attrib.get('focusable') == 'true' and bottom > max_bottom:
        max_bottom = bottom
print(f"2ND HOME SECTION BOUNDS CHECK: max_focusable_bottom={max_bottom} (screen=1080)")
if max_bottom > 1080:
    print(f"ASSERT 2ND SECTION FAILED: clipped past 1080px ({max_bottom})")
    sys.exit(1)
PYEOF
# Restore 2nd Home Section back to Kapalı (Medya & TV -> Özel Grup -> Kapalı)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1.0
for _ in 1 2 3 4 5 6 7 8 9 10; do
    adb shell input keyevent 20
    sleep 0.18
done
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 23
sleep 0.4
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.6

# 13C: Custom 16:9 tile banner from local storage (TV & USB) + reset cleanup
adb shell pm grant com.dursun.atvlauncher android.permission.READ_EXTERNAL_STORAGE 2>/dev/null || true
adb push screenshots/stage1_home.png /sdcard/Download/test_banner.png >/dev/null
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
adb shell input keyevent --longpress 23
sleep 1.0
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
# Row 3 = Özel 16:9 Banner Seç (TV & USB)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 1.0
dump_ui /tmp/ui_stage13_banner_picker.xml
assert_ui_contains /tmp/ui_stage13_banner_picker.xml "test_banner.png"
adb shell input keyevent 23
sleep 1.2
# Re-open Kartı Özelleştir -> Kart Görünümünü Sıfırla must now be visible (proving custom banner file exists)
adb shell input keyevent --longpress 23
sleep 1.0
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage13_banner_applied.xml
assert_ui_contains /tmp/ui_stage13_banner_applied.xml "Kart Görünümünü Sıfırla"
for _ in 1 2 3 4; do
    adb shell input keyevent 20
    sleep 0.2
done
adb shell input keyevent 23
sleep 1.0
adb shell rm -f /sdcard/Download/test_banner.png

echo "Stage 14: v6.1 White-Icon Contrast, Multi-Activity Resolution & Real Uninstall Auto-Disappearance..."
# 14A: Search for 'TV ' so TV Ayarlar (white gear icon) & TV Rehberi (multi-activity) appear at top of All Apps
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "TV "
sleep 1.8
adb exec-out screencap -p > screenshots/stage14_v61_icons_labels.png
dump_ui /tmp/ui_stage14_v61.xml
assert_ui_contains /tmp/ui_stage14_v61.xml "TV Ayarlar"
assert_ui_contains /tmp/ui_stage14_v61.xml "TV Rehberi"
assert_ui_not_contains /tmp/ui_stage14_v61.xml "SubSettingsActivity"

# Verify pixel-level contrast of 'TV Ayarlar' tile in screenshots/stage14_v61_icons_labels.png:
# Background MUST be dark slate (not pearl-silver #F0F3F7), and white gear icon pixels MUST be crisp & bright!
python3 - /tmp/ui_stage14_v61.xml screenshots/stage14_v61_icons_labels.png <<'PYEOF'
import re, struct, sys, zlib, xml.etree.ElementTree as ET

def decode_png_rgba(path):
    with open(path, 'rb') as f:
        data = f.read()
    assert data[:8] == b'\x89PNG\r\n\x1a\n', "Invalid PNG"
    pos = 8
    idat = bytearray()
    w = h = bit_depth = color_type = 0
    while pos < len(data):
        length = struct.unpack('>I', data[pos:pos+4])[0]
        ctype = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+length]
        pos += 12 + length
        if ctype == b'IHDR':
            w, h, bit_depth, color_type = struct.unpack('>IIBB', chunk[:10])
        elif ctype == b'IDAT':
            idat.extend(chunk)
        elif ctype == b'IEND':
            break
    assert bit_depth == 8 and color_type in (2, 6), f"Unsupported PNG format: bd={bit_depth} ct={color_type}"
    bpp = 4 if color_type == 6 else 3
    raw = zlib.decompress(bytes(idat))
    stride = w * bpp
    out = bytearray(h * stride)
    for y in range(h):
        ftype = raw[y * (stride + 1)]
        row_start = y * (stride + 1) + 1
        out_start = y * stride
        for x in range(stride):
            v = raw[row_start + x]
            a = out[out_start + x - bpp] if x >= bpp else 0
            b = out[out_start - stride + x] if y > 0 else 0
            c = out[out_start - stride + x - bpp] if (x >= bpp and y > 0) else 0
            if ftype == 0:
                recon = v
            elif ftype == 1:
                recon = (v + a) & 0xFF
            elif ftype == 2:
                recon = (v + b) & 0xFF
            elif ftype == 3:
                recon = (v + ((a + b) >> 1)) & 0xFF
            elif ftype == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                recon = (v + pr) & 0xFF
            else:
                raise ValueError(f"Unknown filter {ftype}")
            out[out_start + x] = recon
    return w, h, bpp, out

tree = ET.parse(sys.argv[1])
tile_bounds = None
for el in tree.getroot().iter('node'):
    if el.attrib.get('focusable') == 'true':
        texts = [c.attrib.get('text', '') for c in el.iter('node')]
        if any('TV Ayarlar' in t for t in texts):
            m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', el.attrib.get('bounds', ''))
            if m:
                tile_bounds = tuple(map(int, m.groups()))
                break

if not tile_bounds:
    print("ASSERT FAILED: Could not locate focusable 'TV Ayarlar' tile bounds")
    sys.exit(1)

x1, y1, x2, y2 = tile_bounds
# Restrict to the top 72% of the card wrapper (the tile surface itself, excluding external text label below)
tile_h = int((y2 - y1) * 0.72)
w, h, bpp, pixels = decode_png_rgba(sys.argv[2])

dark_bg_count = 0
bright_fg_count = 0
total = 0
for py in range(max(0, y1 + 12), min(h, y1 + tile_h - 12), 2):
    for px in range(max(0, x1 + 12), min(w, x2 - 12), 2):
        idx = (py * w + px) * bpp
        r, g, b = pixels[idx], pixels[idx + 1], pixels[idx + 2]
        lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        total += 1
        if lum < 0.35:
            dark_bg_count += 1
        elif lum > 0.85:
            bright_fg_count += 1

dark_ratio = dark_bg_count / max(1, total)
print(f"WHITE-ICON CONTRAST CHECK (TV Ayarlar): bounds={tile_bounds} sampled={total} dark_bg={dark_bg_count} ({dark_ratio:.2%}) bright_white_fg={bright_fg_count}")
if dark_ratio < 0.45:
    print(f"ASSERT CONTRAST FAILED: TV Ayarlar tile surface is NOT dark slate (dark_ratio={dark_ratio:.2%}); white icon would vanish!")
    sys.exit(1)
if bright_fg_count < 40:
    print(f"ASSERT CONTRAST FAILED: TV Ayarlar white icon/text pixels missing (bright_fg_count={bright_fg_count})")
    sys.exit(1)
print("ASSERT CONTRAST OK: White monochrome gear icon sits cleanly on high-contrast dark slate tile!")
PYEOF

# 14B: Real package uninstall while Launcher is LIVE in All Apps (NO restart!)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.5
dump_ui /tmp/ui_stage14_before_uninstall_all.xml
assert_ui_contains /tmp/ui_stage14_before_uninstall_all.xml "Uygulamalar  ·  24"
TV_SETTINGS_VISIBLE=0
for step in 0 1 2 3; do
    if grep -Fq "TV Ayarlar" /tmp/ui_stage14_before_uninstall_all.xml; then
        TV_SETTINGS_VISIBLE=1
        break
    fi
    adb shell input keyevent 20
    sleep 0.5
    dump_ui /tmp/ui_stage14_before_uninstall_all.xml
done
if [ "$TV_SETTINGS_VISIBLE" -ne 1 ]; then
    echo "ASSERTION FAILED: Expected UI text 'TV Ayarlar' not found in /tmp/ui_stage14_before_uninstall_all.xml"
    exit 1
fi

echo "Uninstalling com.demo.tvsettings while Launcher is live (expect instant auto-disappearance)..."
adb uninstall com.demo.tvsettings
sleep 2.5
dump_ui /tmp/ui_stage14_after_uninstall_all.xml
assert_ui_not_contains /tmp/ui_stage14_after_uninstall_all.xml "TV Ayarlar"
assert_ui_contains /tmp/ui_stage14_after_uninstall_all.xml "Uygulamalar  ·  23"

# 14C: Real package upgrade (EXTRA_REPLACING=true) MUST preserve Favorite, then real uninstall MUST remove it!
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_reset_hidden true
sleep 1.5
dump_ui /tmp/ui_stage14_before_uninstall_fav.xml
assert_ui_contains /tmp/ui_stage14_before_uninstall_fav.xml "Favoriler"
assert_ui_contains /tmp/ui_stage14_before_uninstall_fav.xml "tabii"

echo "Upgrading favorite app com.tabii.tv in-place (adb install -r -> EXTRA_REPLACING=true must preserve Favorite)..."
TABII_APK_PATH=$(adb shell pm path com.tabii.tv | head -n1 | sed 's/package://g' | tr -d '\r')
adb pull "$TABII_APK_PATH" /tmp/tabii_upgrade.apk >/dev/null
adb install -r /tmp/tabii_upgrade.apk
rm -f /tmp/tabii_upgrade.apk
sleep 2.0
dump_ui /tmp/ui_stage14_after_upgrade_fav.xml
assert_ui_contains /tmp/ui_stage14_after_upgrade_fav.xml "Favoriler"
assert_ui_contains /tmp/ui_stage14_after_upgrade_fav.xml "tabii"

echo "Uninstalling favorite app com.tabii.tv while on Home Screen (expect instant auto-disappearance)..."
adb uninstall com.tabii.tv
sleep 2.5
adb exec-out screencap -p > screenshots/stage14_after_uninstall.png
dump_ui /tmp/ui_stage14_after_uninstall_fav.xml
assert_ui_not_contains /tmp/ui_stage14_after_uninstall_fav.xml "tabii"
assert_ui_contains /tmp/ui_stage14_after_uninstall_fav.xml "Favoriler"

# 14D: Real package uninstall while Launcher is PAUSED/BACKGROUNDED (e.g. inside Android TV Settings / PackageInstaller)
echo "Pausing Launcher (opening Settings) and uninstalling com.demo.multiactivity in background..."
adb shell am start -a android.settings.SETTINGS >/dev/null 2>&1 || true
sleep 1.5
adb uninstall com.demo.multiactivity
sleep 1.5
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.8
dump_ui /tmp/ui_stage14_after_paused_uninstall.xml
assert_ui_not_contains /tmp/ui_stage14_after_paused_uninstall.xml "TV Rehberi"
assert_ui_contains /tmp/ui_stage14_after_paused_uninstall.xml "Uygulamalar  ·  21"

# Verify zero uncaught AndroidRuntime crashes in our launcher package across Stages 1-14 before v7-v10 stages
echo "Stage 15: v7.0 Global Multi-Language (English), °F & 12h Clock Live Switch..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
# Row 9 = Dil (from Row 1: down 8)
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.18
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage15_lang.xml
assert_ui_contains /tmp/ui_stage15_lang.xml "English"

# Switch to °F and 12h clock in Widgets (Root -> index 2 Widgets -> row 9 Temp Unit, row 10 Clock Format)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_settings true
sleep 1.0
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.18
done
adb shell input keyevent 23
sleep 0.4
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.5
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 1.2
adb exec-out screencap -p > screenshots/stage15_global_en.png
dump_ui /tmp/ui_stage15_home_en.xml
assert_ui_contains /tmp/ui_stage15_home_en.xml "Favorites"
assert_ui_contains /tmp/ui_stage15_home_en.xml "Live TV &amp; Streams"
assert_ui_contains /tmp/ui_stage15_home_en.xml "°F"

# Verify Settings drawer AND subpage are localized in English
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_settings true
sleep 1.0
dump_ui /tmp/ui_stage15_settings_en.xml
assert_ui_contains /tmp/ui_stage15_settings_en.xml "Customize"
assert_ui_contains /tmp/ui_stage15_settings_en.xml "Appearance &amp; Grid"
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage15_appearance_en.xml
assert_ui_contains /tmp/ui_stage15_appearance_en.xml "Home Layout"
assert_ui_contains /tmp/ui_stage15_appearance_en.xml "Font Size"

# Restore Turkish + °C + 24h
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.18
done
# English -> Deutsch -> Auto -> Türkçe
adb shell input keyevent 23
sleep 0.25
adb shell input keyevent 23
sleep 0.25
adb shell input keyevent 23
sleep 0.6
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_settings true
sleep 0.8
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.6
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.18
done
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.8

echo "Stage 16: v7.0 Smart Sort Chip & Turbo Performance Mode Verification..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
dump_ui /tmp/ui_stage16_allapps.xml
assert_ui_contains /tmp/ui_stage16_allapps.xml "↕ Özel"

adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
# Row 10 = Performans (Turbo) Modu (from Row 1: down 9)
for _ in 1 2 3 4 5 6 7 8 9; do
    adb shell input keyevent 20
    sleep 0.18
done
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 23
sleep 0.6
dump_ui /tmp/ui_stage16_turbo.xml
assert_ui_contains /tmp/ui_stage16_turbo.xml "Ultra Hızlı"
# Restore Auto performance mode
adb shell input keyevent 23
sleep 0.4

echo "Stage 17: v8-v10 System Controls (HDMI, Folders, Shortcuts, Kids Mode & Diagnostics)..."
# Scroll down to the bottom of System page so all v7-v11 controls are visible
for _ in 1 2 3 4 5 6 7; do
    adb shell input keyevent 20
    sleep 0.18
done
sleep 0.6
adb exec-out screencap -p > screenshots/stage17_v10_system.png
dump_ui /tmp/ui_stage17_system.xml
assert_ui_contains /tmp/ui_stage17_system.xml "Performans Modu"
assert_ui_contains /tmp/ui_stage17_system.xml "HDMI / TV Girişleri"
assert_ui_contains /tmp/ui_stage17_system.xml "Özel Klasörler"
assert_ui_contains /tmp/ui_stage17_system.xml "Kumanda Kısayol Tuşları"
assert_ui_contains /tmp/ui_stage17_system.xml "Çocuk Modu (Profil)"
assert_ui_contains /tmp/ui_stage17_system.xml "Telefondan Yönet (Web)"
assert_ui_contains /tmp/ui_stage17_system.xml "Performans &amp; Tanılama"

# 17B: Interactive Custom Folder create -> add app -> verify -> delete
# Focus is currently on Row 17 (Performans & Tanılama); UP 4 -> Row 13 (Özel Klasörler)
for _ in 1 2 3 4; do
    adb shell input keyevent 19
    sleep 0.2
done
sleep 0.1
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage17_folders_empty.xml
assert_ui_contains /tmp/ui_stage17_folders_empty.xml "+ Yeni Klasör Oluştur"
# Click '+ Yeni Klasör Oluştur' -> enter 'Sinema' -> confirm
adb shell input keyevent 23
sleep 0.8
adb shell input text "Sinema"
sleep 0.4
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 23
sleep 1.0
dump_ui /tmp/ui_stage17_folder_created.xml
assert_ui_contains /tmp/ui_stage17_folder_created.xml "Sinema (0)"
# Open 'Sinema (0)' (index 1: DOWN 1 -> OK)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage17_folder_detail.xml
assert_ui_contains /tmp/ui_stage17_folder_detail.xml "Uygulama Ekle / Çıkar"
# Add first app (index 0 -> OK -> index 0 -> OK)
adb shell input keyevent 23
sleep 0.8
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage17_folder_1app.xml
assert_ui_contains /tmp/ui_stage17_folder_1app.xml "1 uygulama"
assert_ui_contains /tmp/ui_stage17_folder_1app.xml "Klasörü Sil"
# In visual folder grid dialog: focus is on app0 -> DOWN to actionRow (Uygulama Ekle/Çıkar) -> RIGHT to Klasörü Sil -> OK
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 22
sleep 0.2
adb shell input keyevent 23
sleep 0.8

# 17C: Interactive Kids Mode enable -> verify strict filtering -> disable
# Focus is back on Row 13 (Özel Klasörler); DOWN 2 -> Row 15 (Çocuk Modu (Profil))
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.3
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage17_kids_dialog.xml
assert_ui_contains /tmp/ui_stage17_kids_dialog.xml "Çocuk Modunu Aç"
adb shell input keyevent 23
sleep 1.0
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
dump_ui /tmp/ui_stage17_kids_apps.xml
assert_ui_contains /tmp/ui_stage17_kids_apps.xml "Uygulamalar  ·  6"
# Turn Kids Mode back OFF and verify all 21 apps return
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14; do
    adb shell input keyevent 20
    sleep 0.16
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage17_kids_off_dialog.xml
assert_ui_contains /tmp/ui_stage17_kids_off_dialog.xml "Çocuk Modunu Kapat"
adb shell input keyevent 23
sleep 1.0
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.2
dump_ui /tmp/ui_stage17_kids_restored.xml
assert_ui_contains /tmp/ui_stage17_kids_restored.xml "Uygulamalar  ·  21"
adb shell input keyevent 4
sleep 0.6

echo "Stage 18: v9-v10 OLED Ambient Screensaver & Performance Diagnostics Dialog..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_screensaver true
sleep 1.2
adb exec-out screencap -p > screenshots/stage18_ambient.png
# Press BACK to wake from Ambient Screensaver immediately
adb shell input keyevent 4
sleep 0.8
dump_ui /tmp/ui_stage18_wake.xml
assert_ui_contains /tmp/ui_stage18_wake.xml "Favoriler"

# Verify Performance & Diagnostics dialog
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_diagnostics true
sleep 1.0
dump_ui /tmp/ui_stage18_diag.xml
assert_ui_contains /tmp/ui_stage18_diag.xml "Fast TV Launcher (FTL)"
assert_ui_contains /tmp/ui_stage18_diag.xml "Soğuk Açılış:"
assert_ui_contains /tmp/ui_stage18_diag.xml "Turbo Motor:"
adb shell input keyevent 4
sleep 0.5

echo "Stage 19: v11.0 Visual 2x2 Folder Tile & Frosted-Glass Folder Grid Dialog..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_visual_folder true --ez open_folder_dialog true
sleep 1.4
adb exec-out screencap -p > screenshots/stage19_visual_folder.png
dump_ui /tmp/ui_stage19_folder.xml
assert_ui_contains /tmp/ui_stage19_folder.xml "Sinema"
assert_ui_contains /tmp/ui_stage19_folder.xml "4 uygulama"
assert_ui_contains /tmp/ui_stage19_folder.xml "Klasörü Sil"
# Clean up demo folder via Klasörü Sil button (DOWN past 2 rows -> RIGHT -> OK)
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 20
sleep 0.2
adb shell input keyevent 22
sleep 0.2
adb shell input keyevent 23
sleep 0.8

echo "Stage 20: v11.0 Companion Web Studio (On-Demand LAN HTTP + 4-Digit PIN + Cleanup)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_web_studio true
sleep 1.2
adb exec-out screencap -p > screenshots/stage20_web_studio.png
dump_ui /tmp/ui_stage20_web.xml
assert_ui_contains /tmp/ui_stage20_web.xml "Telefondan Yönet (Web)"
assert_ui_contains /tmp/ui_stage20_web.xml "Oturum PIN Kodu:"
adb forward tcp:8787 tcp:8787
python3 - /tmp/ui_stage20_web.xml <<'PYEOF'
import json, re, sys, urllib.request, urllib.error, xml.etree.ElementTree as ET

tree = ET.parse(sys.argv[1])
pin = None
for el in tree.getroot().iter('node'):
    txt = el.attrib.get('text', '')
    m = re.search(r'Oturum PIN Kodu:\s+(\d{4})', txt + ' ' + el.attrib.get('content-desc', ''))
    if m:
        pin = m.group(1)
        break
assert pin, "Could not extract 4-digit Web Studio PIN from UI dump"
print(f"WEB STUDIO PIN EXTRACTED: {pin}")

# 1. Verify unauthorized request without PIN is rejected with 401
try:
    urllib.request.urlopen("http://127.0.0.1:8787/api/status", timeout=4)
    print("ASSERT FAILED: /api/status succeeded without PIN!")
    sys.exit(1)
except urllib.error.HTTPError as e:
    assert e.code == 401, f"Expected 401 without PIN, got {e.code}"
    print("WEB STUDIO 401 GUARD OK")

# 2. Verify /api/status with valid PIN
req = urllib.request.Request("http://127.0.0.1:8787/api/status", headers={"X-Pin": pin})
with urllib.request.urlopen(req, timeout=4) as resp:
    data = json.loads(resp.read().decode("utf-8"))
    assert data.get("ok") is True and bool(data.get("version")), f"Bad status payload: {data}"
    assert len(data.get("apps", [])) > 0, "Empty apps list from Web Studio"
    print(f"WEB STUDIO /api/status OK: version={data['version']} apps={len(data['apps'])}")

# 3. Verify /api/backup returns v11 JSON
req_b = urllib.request.Request("http://127.0.0.1:8787/api/backup", headers={"X-Pin": pin})
with urllib.request.urlopen(req_b, timeout=4) as resp:
    bdata = json.loads(resp.read().decode("utf-8"))
    assert bdata.get("version") == 11 and "prefs" in bdata, "Invalid v11 backup JSON"
    print("WEB STUDIO /api/backup OK (v11)")
PYEOF
# Dismiss Web Studio dialog -> socket MUST stop cleanly
adb shell input keyevent 23
sleep 0.8
adb forward --remove tcp:8787 || true

echo "Stage 21: v11.0 Cinema Bokeh Ambient Screensaver Style..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_cinema_ambient true
sleep 1.2
adb exec-out screencap -p > screenshots/stage21_cinema_ambient.png
adb shell input keyevent 4
sleep 0.8
dump_ui /tmp/ui_stage21_wake.xml
assert_ui_contains /tmp/ui_stage21_wake.xml "Favoriler"

echo "Stage 22: v11.0 GPU-Native OpenGL ES 2.0 Live Shader Wallpapers..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ei demo_live_shader 1
sleep 1.8
adb exec-out screencap -p > screenshots/stage22_live_shader.png
dump_ui /tmp/ui_stage22_shader.xml
assert_ui_contains /tmp/ui_stage22_shader.xml "Favoriler"
# Switch to Aurora (2) briefly then restore static wallpaper (0)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ei demo_live_shader 2
sleep 1.0
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ei demo_live_shader 0
sleep 0.8

echo "Stage 23: v12.0 Universal TV Compatibility & Multi-OEM Regression Suite..."
bash .github/scripts/install_demo_tv_apps.sh --stage23-only
sleep 2.5

# 23A: Verify Settings -> Uygulama & Sistem exposes 'Sistem Sihirbazlarını Göster' toggle (Row 18)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18; do
    adb shell input keyevent 20
    sleep 0.14
done
sleep 0.5
dump_ui /tmp/ui_stage23_system.xml
assert_ui_contains /tmp/ui_stage23_system.xml "Sistem Sihirbazlarını Göster"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.5

# 23B: Verify LabelNormalizer ('Settings' -> 'TV Ayarları', 'MediaCenter' -> 'Medya Merkezi')
#      and OemAppFilter sideload safety ('Sideload Tool' NEVER hidden even with setupwizard/TestActivity!)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "Medya Merkezi"
sleep 1.5
dump_ui /tmp/ui_stage23_media.xml
assert_ui_contains /tmp/ui_stage23_media.xml "Medya Merkezi"

adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "Sideload Tool"
sleep 1.5
dump_ui /tmp/ui_stage23_sideload.xml
assert_ui_contains /tmp/ui_stage23_sideload.xml "Sideload Tool"

# 23C: Verify IconQualityInspector replaced default green Android robot on com.demo.oemsettings
#      with crisp white gear on Dark Slate (#2B3B4E -> #1A2533) and ZERO green background!
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "TV Ayarları"
sleep 1.8
adb exec-out screencap -p > screenshots/stage23_universal_tv.png
dump_ui /tmp/ui_stage23_oem.xml
assert_ui_contains /tmp/ui_stage23_oem.xml "TV Ayarları"

python3 - /tmp/ui_stage23_oem.xml screenshots/stage23_universal_tv.png <<'PYEOF'
import re, struct, sys, zlib, xml.etree.ElementTree as ET

def decode_png_rgba(path):
    with open(path, 'rb') as f:
        data = f.read()
    assert data[:8] == b'\x89PNG\r\n\x1a\n', "Invalid PNG"
    pos = 8
    idat = bytearray()
    w = h = bit_depth = color_type = 0
    while pos < len(data):
        length = struct.unpack('>I', data[pos:pos+4])[0]
        ctype = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+length]
        pos += 12 + length
        if ctype == b'IHDR':
            w, h, bit_depth, color_type = struct.unpack('>IIBB', chunk[:10])
        elif ctype == b'IDAT':
            idat.extend(chunk)
        elif ctype == b'IEND':
            break
    bpp = 4 if color_type == 6 else 3
    raw = zlib.decompress(bytes(idat))
    stride = w * bpp
    out = bytearray(h * stride)
    for y in range(h):
        ftype = raw[y * (stride + 1)]
        row_start = y * (stride + 1) + 1
        out_start = y * stride
        for x in range(stride):
            v = raw[row_start + x]
            a = out[out_start + x - bpp] if x >= bpp else 0
            b = out[out_start - stride + x] if y > 0 else 0
            c = out[out_start - stride + x - bpp] if (x >= bpp and y > 0) else 0
            if ftype == 0:
                recon = v
            elif ftype == 1:
                recon = (v + a) & 0xFF
            elif ftype == 2:
                recon = (v + b) & 0xFF
            elif ftype == 3:
                recon = (v + ((a + b) >> 1)) & 0xFF
            elif ftype == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                recon = (v + pr) & 0xFF
            else:
                raise ValueError(f"Unknown filter {ftype}")
            out[out_start + x] = recon
    return w, h, bpp, out

tree = ET.parse(sys.argv[1])
tile_bounds = None
for el in tree.getroot().iter('node'):
    if el.attrib.get('focusable') == 'true':
        texts = [c.attrib.get('text', '') for c in el.iter('node')]
        if any('TV Ayarları' in t for t in texts):
            m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', el.attrib.get('bounds', ''))
            if m:
                tile_bounds = tuple(map(int, m.groups()))
                break

if not tile_bounds:
    print("ASSERT FAILED: Could not locate focusable 'TV Ayarları' tile bounds")
    sys.exit(1)

x1, y1, x2, y2 = tile_bounds
tile_h = int((y2 - y1) * 0.72)
w, h, bpp, pixels = decode_png_rgba(sys.argv[2])

dark_bg_count = 0
bright_fg_count = 0
green_robot_count = 0
total = 0
for py in range(max(0, y1 + 12), min(h, y1 + tile_h - 12), 2):
    for px in range(max(0, x1 + 12), min(w, x2 - 12), 2):
        idx = (py * w + px) * bpp
        r, g, b = pixels[idx], pixels[idx + 1], pixels[idx + 2]
        lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        total += 1
        if lum < 0.35:
            dark_bg_count += 1
        elif lum > 0.85:
            bright_fg_count += 1
        if g > 110 and (g - r) > 35 and (g - b) > 35:
            green_robot_count += 1

dark_ratio = dark_bg_count / max(1, total)
green_ratio = green_robot_count / max(1, total)
print(f"STAGE 23 OEM SETTINGS CHECK: bounds={tile_bounds} dark={dark_ratio:.2%} bright_fg={bright_fg_count} green={green_ratio:.2%}")
if dark_ratio < 0.45:
    print(f"ASSERT FAILED: OEM Settings tile is NOT dark slate (dark_ratio={dark_ratio:.2%})")
    sys.exit(1)
if bright_fg_count < 30:
    print(f"ASSERT FAILED: OEM Settings white gear/text pixels missing (bright_fg_count={bright_fg_count})")
    sys.exit(1)
if green_ratio >= 0.08:
    print(f"ASSERT FAILED: Green default Android robot pixels leaked onto tile (green_ratio={green_ratio:.2%})")
    sys.exit(1)
print("ASSERT STAGE 23 OK: Default robot replaced with crisp white gear on Dark Slate + 'TV Ayarları'!")
PYEOF

# Clean up Stage 23 stubs
adb uninstall com.demo.oemsettings >/dev/null 2>&1 || true
adb uninstall com.demo.mediacenter >/dev/null 2>&1 || true
adb uninstall com.demo.sideload.setupwizard >/dev/null 2>&1 || true

echo "Stage 24: v12.2 CompanionWebServer Security Hardening (401/?pin= reject, 413, 400 invalid pkg/img, XSS-safe UI, 429 lockout)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_web_studio true
sleep 1.2
dump_ui /tmp/ui_stage24_web.xml
assert_ui_contains /tmp/ui_stage24_web.xml "Oturum PIN Kodu:"
adb forward tcp:8787 tcp:8787
python3 - /tmp/ui_stage24_web.xml <<'PYEOF'
import http.client, json, re, sys, urllib.request, urllib.error, xml.etree.ElementTree as ET

tree = ET.parse(sys.argv[1])
pin = None
for el in tree.getroot().iter('node'):
    txt = el.attrib.get('text', '')
    m = re.search(r'Oturum PIN Kodu:\s+(\d{4})', txt + ' ' + el.attrib.get('content-desc', ''))
    if m:
        pin = m.group(1)
        break
assert pin, "Stage 24: Could not extract 4-digit Web Studio PIN"

# 1. Verify Web UI HTML uses safe DOM APIs (no innerHTML / no ?pin= leak)
with urllib.request.urlopen("http://127.0.0.1:8787/", timeout=4) as resp:
    html = resp.read().decode("utf-8")
    assert "innerHTML" not in html, "Stage 24 FAILED: innerHTML found in Web Studio HTML"
    assert "?pin=" not in html, "Stage 24 FAILED: ?pin= query leak found in Web Studio HTML"
    assert "textContent" in html and "createElement" in html, "Stage 24 FAILED: safe DOM APIs missing"
print("STAGE 24.1 XSS-SAFE WEB UI OK")

# 2. Verify ?pin= query parameter is rejected (401)
try:
    urllib.request.urlopen(f"http://127.0.0.1:8787/api/status?pin={pin}", timeout=4)
    print("STAGE 24 FAILED: ?pin= query param was accepted!")
    sys.exit(1)
except urllib.error.HTTPError as e:
    assert e.code == 401, f"Expected 401 for ?pin= query, got {e.code}"
print("STAGE 24.2 QUERY ?pin= REJECTED (401) OK")

# 3. Verify DNS rebinding Host header is rejected (403)
conn = http.client.HTTPConnection("127.0.0.1", 8787, timeout=4)
conn.putrequest("GET", "/api/status", skip_host=True)
conn.putheader("Host", "evil.example.com:8787")
conn.putheader("X-Pin", pin)
conn.endheaders()
resp = conn.getresponse()
resp.read()
conn.close()
assert resp.status == 403, f"Expected 403 for external Host header, got {resp.status}"
print("STAGE 24.3 DNS REBINDING HOST REJECTED (403) OK")

# 4. Verify >8 MB Content-Length returns 413 Payload Too Large
conn = http.client.HTTPConnection("127.0.0.1", 8787, timeout=4)
conn.putrequest("POST", "/api/upload/wallpaper")
conn.putheader("X-Pin", pin)
conn.putheader("Content-Length", str(9 * 1024 * 1024))
conn.endheaders()
resp = conn.getresponse()
resp.read()
conn.close()
assert resp.status == 413, f"Expected 413 for >8MB upload, got {resp.status}"
print("STAGE 24.4 OVERSIZED UPLOAD REJECTED (413) OK")

# 5. Verify invalid package names (path traversal / CSV injection / unknown) return 400
for bad_pkg in ["../evil", "com.a,com.b", "com.nonexistent.fakeapp"]:
    req = urllib.request.Request(
        f"http://127.0.0.1:8787/api/app/favorite?pkg={urllib.request.quote(bad_pkg)}",
        method="POST",
        headers={"X-Pin": pin},
    )
    try:
        urllib.request.urlopen(req, timeout=4)
        print(f"STAGE 24 FAILED: invalid pkg '{bad_pkg}' was accepted!")
        sys.exit(1)
    except urllib.error.HTTPError as e:
        assert e.code == 400, f"Expected 400 for invalid pkg '{bad_pkg}', got {e.code}"
print("STAGE 24.5 INVALID PACKAGE NAMES REJECTED (400) OK")

# 6. Verify non-image magic bytes upload returns 400
req_img = urllib.request.Request(
    "http://127.0.0.1:8787/api/upload/wallpaper",
    data=b"<html>not-an-image-payload</html>",
    method="POST",
    headers={"X-Pin": pin},
)
try:
    urllib.request.urlopen(req_img, timeout=4)
    print("STAGE 24 FAILED: non-image upload was accepted!")
    sys.exit(1)
except urllib.error.HTTPError as e:
    assert e.code == 400, f"Expected 400 for non-image upload, got {e.code}"
print("STAGE 24.6 INVALID IMAGE MAGIC REJECTED (400) OK")

# 7. Verify 5 consecutive wrong PIN attempts trigger 429 Too Many Requests lockout
wrong_pin = "0000" if pin != "0000" else "9999"
codes = []
for i in range(6):
    req_w = urllib.request.Request("http://127.0.0.1:8787/api/status", headers={"X-Pin": wrong_pin})
    try:
        urllib.request.urlopen(req_w, timeout=4)
        print("STAGE 24 FAILED: wrong PIN accepted!")
        sys.exit(1)
    except urllib.error.HTTPError as e:
        codes.append(e.code)
assert 429 in codes, f"Expected 429 lockout after 5 wrong PINs, got {codes}"
print(f"STAGE 24.7 BRUTE-FORCE LOCKOUT (429) OK: codes={codes}")
PYEOF
# Dismiss Web Studio dialog -> socket stops cleanly
adb shell input keyevent 23
sleep 0.8
adb forward --remove tcp:8787 || true

echo "Stage 25: v12.2/v12.3 In-App Update Checker UI & Dynamic Version Verification..."
MANIFEST_VER="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml | head -n 1)"
MANIFEST_VER="${MANIFEST_VER:-12.3}"
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.2
for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19; do
    adb shell input keyevent 20
    sleep 0.14
done
sleep 0.5
dump_ui /tmp/ui_stage25_system.xml
assert_ui_contains /tmp/ui_stage25_system.xml "Güncellemeleri Denetle"
assert_ui_contains /tmp/ui_stage25_system.xml "v${MANIFEST_VER}"
assert_ui_not_contains /tmp/ui_stage25_system.xml "v12.0"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.5

adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_update_check true
sleep 1.0
dump_ui /tmp/ui_stage25_update.xml
assert_ui_contains /tmp/ui_stage25_update.xml "Güncellemeleri Denetle"
assert_ui_contains /tmp/ui_stage25_update.xml "En güncel sürümü kullanıyorsunuz"
assert_ui_contains /tmp/ui_stage25_update.xml "GitHub Sürüm Sayfasını Aç"
assert_ui_contains /tmp/ui_stage25_update.xml "Tekrar Denetle"
adb shell input keyevent 4
sleep 0.5

echo "Stage 26: v12.3 In-App OTA Update UI, OtaApkFileProvider Security & Complete EN/DE i18n Verification..."
# 26A: Verify REQUEST_INSTALL_PACKAGES permission & non-exported OtaApkFileProvider in installed package
adb shell dumpsys package com.dursun.atvlauncher > /tmp/stage26_pkg_dump.txt
python3 - /tmp/stage26_pkg_dump.txt <<'PYEOF'
import sys
txt = open(sys.argv[1], encoding="utf-8", errors="ignore").read()
assert "android.permission.REQUEST_INSTALL_PACKAGES" in txt, "Missing REQUEST_INSTALL_PACKAGES permission"
assert "com.dursun.atvlauncher/.OtaApkFileProvider" in txt or "com.dursun.atvlauncher.OtaApkFileProvider" in txt, "Missing OtaApkFileProvider registration"
assert "com.dursun.atvlauncher.ota.provider" in txt, "Missing OtaApkFileProvider authority"
print("STAGE 26A MANIFEST PERMISSION & OTA PROVIDER REGISTRATION OK")
PYEOF

# 26A2: Verify Android TV resolves our PackageInstaller & Unknown Sources/Settings fallback intents
VIEW_APK_RESOLVE="$(adb shell cmd package resolve-activity -a android.intent.action.VIEW -d content://com.dursun.atvlauncher.ota.provider/apk/ftl-update.apk -t application/vnd.android.package-archive 2>&1 || true)"
INSTALL_APK_RESOLVE="$(adb shell cmd package resolve-activity -a android.intent.action.INSTALL_PACKAGE -d content://com.dursun.atvlauncher.ota.provider/apk/ftl-update.apk 2>&1 || true)"
UNKNOWN_SRC_RESOLVE="$(adb shell cmd package resolve-activity -a android.settings.MANAGE_UNKNOWN_APP_SOURCES -d package:com.dursun.atvlauncher 2>&1 || true)"
SEC_SETTINGS_RESOLVE="$(adb shell cmd package resolve-activity -a android.settings.SECURITY_SETTINGS 2>&1 || true)"
echo "STAGE 26A2 VIEW_APK: $(printf '%s' "$VIEW_APK_RESOLVE" | tr '\n' ' ' | head -c 160)"
echo "STAGE 26A2 INSTALL_APK: $(printf '%s' "$INSTALL_APK_RESOLVE" | tr '\n' ' ' | head -c 160)"
echo "STAGE 26A2 UNKNOWN_SRC: $(printf '%s' "$UNKNOWN_SRC_RESOLVE" | tr '\n' ' ' | head -c 160)"
if ! printf '%s\n%s' "$VIEW_APK_RESOLVE" "$INSTALL_APK_RESOLVE" | grep -Eqi "packageinstaller|InstallStart"; then
    echo "ASSERTION FAILED: Android TV did not resolve PackageInstaller intent!"
    exit 1
fi
if ! printf '%s\n%s' "$UNKNOWN_SRC_RESOLVE" "$SEC_SETTINGS_RESOLVE" | grep -Eqi "settings|Activity"; then
    echo "ASSERTION FAILED: Android TV did not resolve Unknown Sources / Security Settings fallback!"
    exit 1
fi
echo "STAGE 26A2 PACKAGE INSTALLER & SETTINGS INTENT RESOLUTION OK"

# 26B: Verify exported=false blocks direct third-party/shell reads of OtaApkFileProvider
PROVIDER_OUT="$(adb shell content read --uri content://com.dursun.atvlauncher.ota.provider/apk/ftl-update.apk 2>&1 || true)"
echo "STAGE 26B PROVIDER PROBE: $(printf '%s' "$PROVIDER_OUT" | head -c 220)"
if ! printf '%s' "$PROVIDER_OUT" | grep -Eqi "Permission Denial|SecurityException|not exported"; then
    echo "ASSERTION FAILED: Non-exported OtaApkFileProvider did not reject direct shell access!"
    exit 1
fi
echo "STAGE 26B NON-EXPORTED OTA PROVIDER SECURITY GUARD OK"

# 26C: Verify UPDATE_AVAILABLE dialog displays In-App OTA Download & Install action cleanly
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_update_available true
sleep 1.2
adb exec-out screencap -p > screenshots/stage26_ota_update.png
dump_ui /tmp/ui_stage26_ota_tr.xml
assert_ui_contains /tmp/ui_stage26_ota_tr.xml "Yeni sürüm mevcut"
assert_ui_contains /tmp/ui_stage26_ota_tr.xml "Güncellemeyi İndir ve Kur"
assert_ui_contains /tmp/ui_stage26_ota_tr.xml "APK Paketi"
assert_ui_contains /tmp/ui_stage26_ota_tr.xml "GitHub Sürüm Sayfasını Aç"
assert_ui_contains /tmp/ui_stage26_ota_tr.xml "Tekrar Denetle"

# 26C2: Click "Güncellemeyi İndir ve Kur" (Row 4) to exercise live showOtaDownloadDialog(),
# TrackingSSLSocketFactory + Android Conscrypt TLS/SNI, error recovery UI, and BACK cleanup.
for _ in 1 2 3 4; do
    adb shell input keyevent 20
    sleep 0.18
done
adb shell input keyevent 23
OTA_MODAL_READY=0
for _ in 1 2 3 4 5 6 7 8; do
    sleep 1.0
    dump_ui /tmp/ui_stage26_ota_modal.xml
    if grep -Fq "Tekrar Dene" /tmp/ui_stage26_ota_modal.xml; then
        OTA_MODAL_READY=1
        break
    fi
done
if [ "$OTA_MODAL_READY" -ne 1 ]; then
    echo "ASSERTION FAILED: Live OTA download modal did not reach error/recovery state!"
    cat /tmp/ui_stage26_ota_modal.xml
    exit 1
fi
assert_ui_contains /tmp/ui_stage26_ota_modal.xml "Uygulama İçi Güncelleme (OTA)"
assert_ui_contains /tmp/ui_stage26_ota_modal.xml "Tekrar Dene"
assert_ui_contains /tmp/ui_stage26_ota_modal.xml "Kapat"
adb shell input keyevent 4
sleep 0.6
echo "STAGE 26C2 LIVE OTA DOWNLOAD MODAL + TLS + RECOVERY + BACK CLEANUP OK"

# 26D: Complete EN & DE i18n verification (zero Turkish leaks in Appearance, System, Backup & OTA dialogs)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.16
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage26_sys_en.xml
assert_ui_contains /tmp/ui_stage26_sys_en.xml "English"
assert_ui_contains /tmp/ui_stage26_sys_en.xml "Free:"
assert_ui_not_contains /tmp/ui_stage26_sys_en.xml "Boş:"

# Open Backup dialog in English (from Row 9 Language -> UP 4 -> Row 5 Backup)
for _ in 1 2 3 4; do
    adb shell input keyevent 19
    sleep 0.16
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage26_backup_en.xml
assert_ui_contains /tmp/ui_stage26_backup_en.xml "Backup (Local JSON File)"
assert_ui_contains /tmp/ui_stage26_backup_en.xml "Restore (Local JSON Backup)"
assert_ui_not_contains /tmp/ui_stage26_backup_en.xml "Yedekle"
adb shell input keyevent 4
sleep 0.4

# Verify Appearance options in English (zero Turkish option names)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1.0
dump_ui /tmp/ui_stage26_app_en.xml
assert_ui_contains /tmp/ui_stage26_app_en.xml "Clean Grid"
assert_ui_contains /tmp/ui_stage26_app_en.xml "Sharp"
assert_ui_contains /tmp/ui_stage26_app_en.xml "Widescreen"
assert_ui_contains /tmp/ui_stage26_app_en.xml "Vibrant Tile"
assert_ui_not_contains /tmp/ui_stage26_app_en.xml "Temiz Düzen"
assert_ui_not_contains /tmp/ui_stage26_app_en.xml "Dikdörtgen"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.4

# Verify OTA Update dialog in English
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_update_available true
sleep 1.0
dump_ui /tmp/ui_stage26_ota_en.xml
assert_ui_contains /tmp/ui_stage26_ota_en.xml "New version available"
assert_ui_contains /tmp/ui_stage26_ota_en.xml "Download &amp; Install Update"
assert_ui_not_contains /tmp/ui_stage26_ota_en.xml "Güncellemeyi İndir ve Kur"
adb shell input keyevent 4
sleep 0.4

# Switch EN -> DE and verify German Appearance & OTA Update dialog
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.16
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage26_sys_de.xml
assert_ui_contains /tmp/ui_stage26_sys_de.xml "Deutsch"
assert_ui_contains /tmp/ui_stage26_sys_de.xml "Frei:"
assert_ui_not_contains /tmp/ui_stage26_sys_de.xml "Boş:"

# Verify German PIN dialog renders localized Delete/Cancel keys cleanly (Row 9 Language -> UP 3 -> Row 6 PIN Lock)
for _ in 1 2 3; do
    adb shell input keyevent 19
    sleep 0.16
done
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage26_pin_de.xml
assert_ui_contains /tmp/ui_stage26_pin_de.xml "4-stellige PIN festlegen"
assert_ui_contains /tmp/ui_stage26_pin_de.xml "Lösch"
assert_ui_contains /tmp/ui_stage26_pin_de.xml "Abbrechen"
adb shell input keyevent 4
sleep 0.4

adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_appearance true
sleep 1.0
dump_ui /tmp/ui_stage26_app_de.xml
assert_ui_contains /tmp/ui_stage26_app_de.xml "Klares Raster"
assert_ui_contains /tmp/ui_stage26_app_de.xml "Kantig"
assert_ui_contains /tmp/ui_stage26_app_de.xml "Breitbild"
assert_ui_contains /tmp/ui_stage26_app_de.xml "Farbkachel"
assert_ui_not_contains /tmp/ui_stage26_app_de.xml "Temiz Düzen"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.4

adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_update_available true
sleep 1.0
dump_ui /tmp/ui_stage26_ota_de.xml
assert_ui_contains /tmp/ui_stage26_ota_de.xml "Neue Version verfügbar"
assert_ui_contains /tmp/ui_stage26_ota_de.xml "Update herunterladen &amp; installieren"
assert_ui_not_contains /tmp/ui_stage26_ota_de.xml "Güncellemeyi İndir ve Kur"
adb shell input keyevent 4
sleep 0.4

# Restore Turkish (DE -> Auto -> TR)
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_system true
sleep 1.0
for _ in 1 2 3 4 5 6 7 8; do
    adb shell input keyevent 20
    sleep 0.16
done
adb shell input keyevent 23
sleep 0.3
adb shell input keyevent 23
sleep 0.6
dump_ui /tmp/ui_stage26_sys_tr_restored.xml
assert_ui_contains /tmp/ui_stage26_sys_tr_restored.xml "Türkçe"
adb shell input keyevent 4
sleep 0.3
adb shell input keyevent 4
sleep 0.5

echo "Stage 27: v13.0 Visual Excellence (Jewel-Toned Monograms, Unclipped Halo & Web Studio Keycaps)..."
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.5
CAMERA_FOCUSED=0
for step in 0 1 2 3 4; do
    dump_ui /tmp/ui_stage27_allapps.xml
    if python3 - /tmp/ui_stage27_allapps.xml <<'PYEOF'
import sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
for el in tree.getroot().iter('node'):
    if el.attrib.get('focused') == 'true':
        texts = [c.attrib.get('text', '') for c in el.iter('node')]
        if any('Camera' in t for t in texts):
            sys.exit(0)
sys.exit(1)
PYEOF
    then
        CAMERA_FOCUSED=1
        break
    fi
    adb shell input keyevent 22
    sleep 0.5
done
if [ "$CAMERA_FOCUSED" -ne 1 ]; then
    echo "ASSERTION FAILED: Could not focus 'Camera' tile in Stage 27"
    log_focused_node /tmp/ui_stage27_allapps.xml
    exit 1
fi
sleep 0.6
adb exec-out screencap -p > screenshots/stage27_visual_polish.png
dump_ui /tmp/ui_stage27_allapps.xml
assert_focused_contains /tmp/ui_stage27_allapps.xml "Camera"

python3 - /tmp/ui_stage27_allapps.xml screenshots/stage27_visual_polish.png <<'PYEOF'
import re, struct, sys, zlib, xml.etree.ElementTree as ET

def decode_png_rgba(path):
    with open(path, 'rb') as f:
        data = f.read()
    assert data[:8] == b'\x89PNG\r\n\x1a\n', "Invalid PNG"
    pos = 8
    idat = bytearray()
    w = h = bit_depth = color_type = 0
    while pos < len(data):
        length = struct.unpack('>I', data[pos:pos+4])[0]
        ctype = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+length]
        pos += 12 + length
        if ctype == b'IHDR':
            w, h, bit_depth, color_type = struct.unpack('>IIBB', chunk[:10])
        elif ctype == b'IDAT':
            idat.extend(chunk)
        elif ctype == b'IEND':
            break
    bpp = 4 if color_type == 6 else 3
    raw = zlib.decompress(bytes(idat))
    stride = w * bpp
    out = bytearray(h * stride)
    for y in range(h):
        ftype = raw[y * (stride + 1)]
        row_start = y * (stride + 1) + 1
        out_start = y * stride
        for x in range(stride):
            v = raw[row_start + x]
            a = out[out_start + x - bpp] if x >= bpp else 0
            b = out[out_start - stride + x] if y > 0 else 0
            c = out[out_start - stride + x - bpp] if (x >= bpp and y > 0) else 0
            if ftype == 0:
                recon = v
            elif ftype == 1:
                recon = (v + a) & 0xFF
            elif ftype == 2:
                recon = (v + b) & 0xFF
            elif ftype == 3:
                recon = (v + ((a + b) >> 1)) & 0xFF
            elif ftype == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                recon = (v + pr) & 0xFF
            else:
                raise ValueError(f"Unknown filter {ftype}")
            out[out_start + x] = recon
    return w, h, bpp, out

tree = ET.parse(sys.argv[1])
tile_bounds = None
for el in tree.getroot().iter('node'):
    if el.attrib.get('focused') == 'true':
        texts = [c.attrib.get('text', '') for c in el.iter('node')]
        if any('Camera' in t for t in texts):
            m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', el.attrib.get('bounds', ''))
            if m:
                tile_bounds = tuple(map(int, m.groups()))
                break

assert tile_bounds, "Stage 27 FAILED: Could not locate focused 'Camera' tile bounds"
x1, y1, x2, y2 = tile_bounds
w, h, bpp, pixels = decode_png_rgba(sys.argv[2])

chroma_sum = 0.0
bright_fg_count = 0
total = 0
for py in range(max(0, y1 + 14), min(h, y2 - 14), 2):
    for px in range(max(0, x1 + 14), min(w, x2 - 14), 2):
        idx = (py * w + px) * bpp
        r, g, b = pixels[idx], pixels[idx + 1], pixels[idx + 2]
        chroma = max(r, g, b) - min(r, g, b)
        lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        chroma_sum += chroma
        if lum > 0.78:
            bright_fg_count += 1
        total += 1

avg_chroma = chroma_sum / max(1, total)
print(f"STAGE 27 CAMERA JEWEL CHECK: bounds={tile_bounds} avg_chroma={avg_chroma:.2f} bright_fg={bright_fg_count} samples={total}")
assert avg_chroma >= 18.0, f"Stage 27 FAILED: Camera tile lacks jewel-tone chroma (avg_chroma={avg_chroma:.2f})"
assert bright_fg_count >= 30, f"Stage 27 FAILED: Camera monogram/label bright foreground missing (bright_fg={bright_fg_count})"
print("STAGE 27A CAMERA JEWEL-TONE & MONOGRAM PIXEL CHECK OK")
PYEOF

# 27B: Verify Web Studio status badge, PIN regex, 4 keycap digit nodes & single-click dismissal
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_web_studio true
sleep 1.2
dump_ui /tmp/ui_stage27_web.xml
assert_ui_contains /tmp/ui_stage27_web.xml "Yerel Ağ HTTP Aktif"
assert_ui_contains /tmp/ui_stage27_web.xml "Oturum PIN Kodu:"
python3 - /tmp/ui_stage27_web.xml <<'PYEOF'
import re, sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
pin = None
single_digits = []
for el in tree.getroot().iter('node'):
    txt = el.attrib.get('text', '')
    m = re.search(r'Oturum PIN Kodu:\s+(\d{4})', txt + ' ' + el.attrib.get('content-desc', ''))
    if m:
        pin = m.group(1)
    if re.fullmatch(r'\d', txt) and el.attrib.get('focusable') == 'false':
        single_digits.append(txt)
assert pin, "Stage 27B FAILED: Could not extract 4-digit PIN from Web Studio dialog"
assert len(single_digits) >= 4, f"Stage 27B FAILED: Expected 4 non-focusable PIN keycap nodes, found {single_digits}"
assert "".join(single_digits[:4]) == pin, f"Stage 27B FAILED: Keycap digits {single_digits[:4]} != PIN {pin}"
print(f"STAGE 27B WEB STUDIO BADGE + 4 AMBER KEYCAPS OK: pin={pin} keycaps={single_digits[:4]}")
PYEOF
adb shell input keyevent 23
sleep 0.8
dump_ui /tmp/ui_stage27_after_dismiss.xml
assert_ui_not_contains /tmp/ui_stage27_after_dismiss.xml "Yerel Ağ HTTP Aktif"
assert_ui_contains /tmp/ui_stage27_after_dismiss.xml "Favoriler"
echo "STAGE 27B WEB STUDIO SINGLE-CLICK DISMISS & HOME RETURN OK"

echo "Stage 28: v14.0 Built-in IPTV (M3U8 & Xtream Codes, Web Studio API & Fullscreen Player)..."
# 28A: Verify IptvPlayerActivity is registered with exported=false in built APK manifest
AAPT_BIN="$(command -v aapt || ls -d "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"/build-tools/*/aapt 2>/dev/null | sort -V | tail -n 1)"
IPTV_MANIFEST_BLOCK=$("$AAPT_BIN" dump xmltree build/atv-launcher.apk AndroidManifest.xml | grep -A 4 'IptvPlayerActivity' || true)
if ! echo "$IPTV_MANIFEST_BLOCK" | grep -Fq 'IptvPlayerActivity'; then
    echo "ASSERTION FAILED: IptvPlayerActivity not registered in AndroidManifest!"
    exit 1
fi
if ! echo "$IPTV_MANIFEST_BLOCK" | grep -Fq 'android:exported(0x01010010)=(type 0x12)0x0'; then
    echo "ASSERTION FAILED: IptvPlayerActivity must have exported=false!"
    echo "$IPTV_MANIFEST_BLOCK"
    exit 1
fi
echo "STAGE 28A: IptvPlayerActivity (exported=false) manifest verification OK."

# 28B: Start local mock M3U8 + Xtream HTTP server on port 18080 and reverse-forward to emulator
python3 - <<'PYEOF' >/tmp/iptv_mock.log 2>&1 &
import http.server, json, socketserver, urllib.parse

M3U_BODY = """#EXTM3U
#EXTINF:-1 tvg-id="trt1.tr" group-title="Ulusal" tvg-chno="1",TRT 1 HD
http://127.0.0.1:18080/live/1.m3u8
#EXTINF:-1 tvg-id="trthaber.tr" group-title="Haber" tvg-chno="2",TRT Haber HD
http://127.0.0.1:18080/live/2.m3u8
#EXTINF:-1 tvg-id="ntvspor.tr" group-title="Spor" tvg-chno="3",NTV Spor HD
http://127.0.0.1:18080/live/3.m3u8
#EXTINF:-1 tvg-id="beinhaber.tr" group-title="Spor" tvg-chno="4",beIN Sports Haber
http://127.0.0.1:18080/live/4.m3u8
#EXTINF:-1 tvg-id="sinema.tr" group-title="Sinema" tvg-chno="5",Sinema TV
http://127.0.0.1:18080/live/5.m3u8
#EXTINF:-1 tvg-id="belgesel.tr" group-title="Belgesel" tvg-chno="6",Belgesel TV
http://127.0.0.1:18080/live/6.m3u8
"""

class MockIptvHandler(http.server.BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        pass
    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        qs = urllib.parse.parse_qs(parsed.query)
        if parsed.path == "/playlist.m3u8":
            data = M3U_BODY.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/vnd.apple.mpegurl")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        elif parsed.path == "/player_api.php":
            action = qs.get("action", [""])[0]
            if action == "get_live_categories":
                payload = [{"category_id": "10", "category_name": "Xtream Ulusal"}]
            else:
                payload = [{"num": 1, "name": "Xtream Test TV", "stream_id": 101, "category_id": "10"}]
            data = json.dumps(payload).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        else:
            self.send_response(404)
            self.end_headers()

socketserver.TCPServer.allow_reuse_address = True
with socketserver.TCPServer(("127.0.0.1", 18080), MockIptvHandler) as httpd:
    httpd.serve_forever()
PYEOF
IPTV_MOCK_PID=$!
sleep 0.6
adb reverse tcp:18080 tcp:18080

# 28C: Open Web Studio and test /api/iptv/config security (401, 400) + Xtream + M3U8 sync
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_web_studio true
sleep 1.2
dump_ui /tmp/ui_stage28_web.xml
adb forward tcp:8787 tcp:8787
python3 - /tmp/ui_stage28_web.xml <<'PYEOF'
import json, re, sys, urllib.request, urllib.error, xml.etree.ElementTree as ET

tree = ET.parse(sys.argv[1])
pin = None
for el in tree.getroot().iter('node'):
    m = re.search(r'Oturum PIN Kodu:\s+(\d{4})', el.attrib.get('text', '') + ' ' + el.attrib.get('content-desc', ''))
    if m:
        pin = m.group(1)
        break
assert pin, "Stage 28C FAILED: Could not extract Web Studio PIN"

def post_iptv(payload, headers=None):
    data = json.dumps(payload).encode("utf-8")
    h = {"Content-Type": "application/json"}
    if headers:
        h.update(headers)
    req = urllib.request.Request("http://127.0.0.1:8787/api/iptv/config", data=data, headers=h, method="POST")
    return urllib.request.urlopen(req, timeout=8)

# 1. No PIN -> 401
try:
    post_iptv({"mode": "m3u", "url": "http://127.0.0.1:18080/playlist.m3u8"})
    sys.exit("Stage 28C FAILED: /api/iptv/config succeeded without PIN!")
except urllib.error.HTTPError as e:
    assert e.code == 401, f"Expected 401, got {e.code}"
print("STAGE 28C: /api/iptv/config 401 guard OK")

# 2. Invalid file:// scheme -> 400
try:
    post_iptv({"mode": "m3u", "url": "file:///etc/passwd"}, {"X-Pin": pin})
    sys.exit("Stage 28C FAILED: file:// URL was accepted!")
except urllib.error.HTTPError as e:
    assert e.code == 400, f"Expected 400 for file://, got {e.code}"
print("STAGE 28C: /api/iptv/config file:// 400 rejection OK")

# 3. Valid Xtream Codes sync -> 200 & password never leaked in /api/iptv/status
with post_iptv({"mode": "xtream", "server": "http://127.0.0.1:18080", "username": "demo", "password": "secret_pass_99", "useHls": True}, {"X-Pin": pin}) as resp:
    d = json.loads(resp.read().decode("utf-8"))
    assert d.get("ok") is True and d.get("channelCount") == 1, f"Bad Xtream response: {d}"
req_st = urllib.request.Request("http://127.0.0.1:8787/api/iptv/status", headers={"X-Pin": pin})
with urllib.request.urlopen(req_st, timeout=5) as resp:
    raw_st = resp.read().decode("utf-8")
    assert "secret_pass_99" not in raw_st, "Stage 28C FAILED: Xtream password leaked in /api/iptv/status!"
    st = json.loads(raw_st)
    assert st.get("mode") == "xtream" and st.get("channelCount") == 1, f"Bad status: {st}"
print("STAGE 28C: Xtream sync & secret redaction OK")

# 4. Valid M3U8 sync -> 200, channelCount == 6
with post_iptv({"mode": "m3u", "url": "http://127.0.0.1:18080/playlist.m3u8"}, {"X-Pin": pin}) as resp:
    d = json.loads(resp.read().decode("utf-8"))
    assert d.get("ok") is True and d.get("channelCount") == 6, f"Expected 6 M3U channels, got {d}"
with open("/tmp/stage28_web_pin.txt", "w", encoding="utf-8") as f:
    f.write(pin)
print("STAGE 28C: M3U8 sync OK (6 sample channels)")
PYEOF

# 28C1: Capture mobile viewport (390x844 @2x) screenshots of the live Web Studio UI (:8787)
python3 .github/scripts/capture_mobile_web.py "$(cat /tmp/stage28_web_pin.txt)" "http://127.0.0.1:8787/" "screenshots"
echo "STAGE 28C1: Mobile Web Studio UI screenshots (PIN, IPTV, Apps, Tools) captured OK."

# Dismiss Web Studio dialog
adb shell input keyevent 23
sleep 1.0
adb forward --remove tcp:8787 || true

# 28C1b: Capture Home screen with sample IPTV channels loaded in the OTT & TV Kanalları strip
dump_ui /tmp/ui_stage28_home_iptv.xml
assert_ui_contains /tmp/ui_stage28_home_iptv.xml "TRT 1 HD"
adb exec-out screencap -p > screenshots/stage28_home_iptv.png
echo "STAGE 28C1b: Home screen with sample IPTV channels strip captured OK."

# 28C1c: Capture All Apps screen showing the virtual "IPTV Kanalları" tile alongside TV apps
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez open_all_apps true
sleep 1.4
IPTV_TILE_VISIBLE=0
for step in 0 1 2 3 4; do
    dump_ui /tmp/ui_stage28_allapps_iptv.xml
    if grep -Fq "IPTV Kanalları" /tmp/ui_stage28_allapps_iptv.xml; then
        IPTV_TILE_VISIBLE=1
        break
    fi
    adb shell input keyevent 20
    sleep 0.6
done
if [ "$IPTV_TILE_VISIBLE" -ne 1 ]; then
    echo "ASSERTION FAILED: Expected UI text 'IPTV Kanalları' not found in All Apps after scrolling"
    cat /tmp/ui_stage28_allapps_iptv.xml
    exit 1
fi
adb exec-out screencap -p > screenshots/stage28_allapps_iptv.png
echo "STAGE 28C1c: All Apps screen with virtual 'IPTV Kanalları' tile captured OK."

# 28C2: Verify virtual "IPTV Kanalları" app tile appears in All Apps when channels > 0
#       and clicking it launches IptvPlayerActivity with Channel List overlay open!
adb shell am start -n com.dursun.atvlauncher/.MainActivity --es demo_search_query "Kanalları"
sleep 1.4
dump_ui /tmp/ui_stage28_virtual_tile.xml
assert_ui_contains /tmp/ui_stage28_virtual_tile.xml "IPTV Kanalları"
adb shell input keyevent 23
sleep 1.6
dump_ui /tmp/ui_stage28_virtual_launch.xml
assert_ui_contains /tmp/ui_stage28_virtual_launch.xml "Kanallar"
assert_ui_contains /tmp/ui_stage28_virtual_launch.xml "TRT 1 HD"
adb shell input keyevent 4
sleep 0.5
adb shell input keyevent 4
sleep 0.8
echo "STAGE 28C2: Virtual 'IPTV Kanalları' All Apps tile -> auto Channel List launch OK"

# 28D: Launch IptvPlayerActivity via demo_iptv_player, open Channel List overlay, capture screenshot, return Home
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_iptv_player true
sleep 1.4
adb shell input keyevent 23
sleep 1.0
adb exec-out screencap -p > screenshots/stage28_iptv_player.png
dump_ui /tmp/ui_stage28_player.xml
assert_ui_contains /tmp/ui_stage28_player.xml "TRT 1 HD"
assert_ui_contains /tmp/ui_stage28_player.xml "NTV Spor HD"
assert_ui_contains /tmp/ui_stage28_player.xml "Sinema TV"
assert_ui_contains /tmp/ui_stage28_player.xml "Ulusal"
echo "STAGE 28D: IptvPlayerActivity Channel List overlay & groups verified."

# Press BACK twice (close overlay -> exit player back to Launcher Home)
adb shell input keyevent 4
sleep 0.6
adb shell input keyevent 4
sleep 1.0
dump_ui /tmp/ui_stage28_home.xml
assert_ui_contains /tmp/ui_stage28_home.xml "Favoriler"
echo "STAGE 28D: Clean return to Home verified."

# Clean up mock IPTV config & stop mock HTTP server
adb shell am start -n com.dursun.atvlauncher/.MainActivity --ez demo_web_studio true
sleep 1.0
dump_ui /tmp/ui_stage28_cleanup_web.xml
adb forward tcp:8787 tcp:8787
python3 - /tmp/ui_stage28_cleanup_web.xml <<'PYEOF'
import json, re, sys, urllib.request, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
pin = None
for el in tree.getroot().iter('node'):
    m = re.search(r'Oturum PIN Kodu:\s+(\d{4})', el.attrib.get('text', '') + ' ' + el.attrib.get('content-desc', ''))
    if m:
        pin = m.group(1)
        break
if pin:
    data = json.dumps({"mode": "off"}).encode("utf-8")
    req = urllib.request.Request("http://127.0.0.1:8787/api/iptv/config", data=data,
        headers={"Content-Type": "application/json", "X-Pin": pin}, method="POST")
    urllib.request.urlopen(req, timeout=5).read()
PYEOF
adb shell input keyevent 23
sleep 0.6
adb forward --remove tcp:8787 || true
adb reverse --remove tcp:18080 || true
kill "$IPTV_MOCK_PID" 2>/dev/null || true

# Verify zero uncaught AndroidRuntime crashes in our launcher package across all 28 stages
if adb logcat -d -s AndroidRuntime:E | grep -Fq "com.dursun.atvlauncher"; then
    echo "FATAL CRASH DETECTED IN LOGCAT:"
    adb logcat -d -s AndroidRuntime:E
    exit 1
fi
echo "LOGCAT CHECK PASSED: Zero crashes in com.dursun.atvlauncher across all 28 stages."

file screenshots/*.png
ls -lh screenshots/
