#!/usr/bin/env bash
set -euo pipefail

# CI-only helper: builds and installs 9 lightweight TV Leanback stub apps
# with crisp 16:9 vector banners and icons so CI screenshots demonstrate real
# Android TV / Google TV visuals without modifying the launcher APK.

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
BT_DIR="$(ls -d "$SDK_ROOT"/build-tools/* | sort -V | tail -n 1)"
PLAT_JAR="$(ls -d "$SDK_ROOT"/platforms/android-*/android.jar | sort -V | tail -n 1)"
AAPT="$BT_DIR/aapt"
D8_BIN="$BT_DIR/d8"
ZIPALIGN="$BT_DIR/zipalign"
APKSIGNER="$BT_DIR/apksigner"

WORK_DIR="/tmp/ci_demo_apps"
rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR"
KEYSTORE="$WORK_DIR/demo.jks"

keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass android123 \
    -keypass android123 \
    -alias demo \
    -keyalg RSA -keysize 2048 -validity 3650 \
    -dname "CN=CI, OU=TV, O=CI, L=CI, S=CI, C=US" >/dev/null 2>&1

build_and_install_stub() {
    local pkg="$1"
    local label="$2"
    local bg1="$3"
    local bg2="$4"
    local accent="$5"
    local glyph_path="$6"
    local glyph2_path="${7:-}"
    local glyph2_color="${8:-#FFFFFFFF}"

    local app_dir="$WORK_DIR/$pkg"
    local pkg_path="${pkg//./\/}"
    mkdir -p "$app_dir/src/$pkg_path" "$app_dir/res/drawable" "$app_dir/gen" "$app_dir/obj" "$app_dir/dex"

    cat > "$app_dir/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg"
    android:versionCode="1"
    android:versionName="1.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30" />
    <application
        android:banner="@drawable/banner"
        android:icon="@drawable/icon"
        android:label="$label">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:label="$label">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
EOF

    cat > "$app_dir/src/$pkg_path/MainActivity.java" <<EOF
package $pkg;
import android.app.Activity;
public class MainActivity extends Activity {}
EOF

    local g2_tag=""
    if [ -n "$glyph2_path" ]; then
        g2_tag="<path android:fillColor=\"$glyph2_color\" android:pathData=\"$glyph2_path\" />"
    fi

    # Crisp 16:9 Leanback TV Banner (320dp x 180dp)
    cat > "$app_dir/res/drawable/banner.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="320dp"
    android:height="180dp"
    android:viewportWidth="320"
    android:viewportHeight="180">
    <path android:fillColor="$bg1" android:pathData="M0,0h320v180h-320z" />
    <path android:fillColor="$bg2" android:pathData="M0,78L320,18L320,180L0,180z" />
    <path android:fillColor="#18FFFFFF" android:pathData="M160,90m-44,0a44,44 0,1 1,88 0a44,44 0,1 1,-88 0" />
    <group android:translateX="112" android:translateY="42">
        <path android:fillColor="$accent" android:pathData="$glyph_path" />
        $g2_tag
    </group>
</vector>
EOF

    # Matching crisp 96dp Icon
    cat > "$app_dir/res/drawable/icon.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="96dp"
    android:height="96dp"
    android:viewportWidth="96"
    android:viewportHeight="96">
    <path android:fillColor="$bg1" android:pathData="M0,0h96v96h-96z" />
    <path android:fillColor="$bg2" android:pathData="M0,48L96,12L96,96L0,96z" />
    <path android:fillColor="$accent" android:pathData="$glyph_path" />
    $g2_tag
</vector>
EOF

    "$AAPT" package -f -m \
        -J "$app_dir/gen" \
        -M "$app_dir/AndroidManifest.xml" \
        -S "$app_dir/res" \
        -I "$PLAT_JAR" \
        -F "$app_dir/unsigned.apk"

    javac -source 1.8 -target 1.8 -classpath "$PLAT_JAR" \
        -d "$app_dir/obj" \
        "$app_dir/src/$pkg_path/MainActivity.java" \
        "$app_dir/gen/$pkg_path/R.java"

    "$D8_BIN" --min-api 26 --lib "$PLAT_JAR" --output "$app_dir/dex" "$app_dir/obj/$pkg_path/MainActivity.class"
    (cd "$app_dir/dex" && "$AAPT" add "$app_dir/unsigned.apk" classes.dex >/dev/null)
    "$ZIPALIGN" -f -p 4 "$app_dir/unsigned.apk" "$app_dir/aligned.apk"
    "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android123 --key-pass pass:android123 \
        --ks-key-alias demo --out "$app_dir/signed.apk" "$app_dir/aligned.apk"
    adb install -r "$app_dir/signed.apk"
}

echo "Installing clean CI TV demo banner apps..."
build_and_install_stub "com.livetuner" "Canlı TV" "#0B1E2E" "#112E46" "#38BDF8" \
    "M20,26h56c3.3,0 6,2.7 6,6v30c0,3.3 -2.7,6 -6,6H20c-3.3,0 -6,-2.7 -6,-6V32c0,-3.3 2.7,-6 6,-6zM36,74h24v4H36zM42,38v20l18,-10z" \
    ""

build_and_install_stub "com.lagradost.cloudstream3" "CloudStream" "#15192E" "#1E2646" "#818CF8" \
    "M32,64c-8.8,0 -16,-7.2 -16,-16 0,-8.1 6,-14.8 13.8,-15.8C33,24.8 40.2,20 48.5,20 59.8,20 69,29.2 69,40.5c0,0.6 0,1.2 -0.1,1.8C75.2,43.5 80,49.1 80,55.8 80,63.6 73.6,70 65.8,70H32z" \
    ""

build_and_install_stub "com.bp.box" "IPTV Box" "#1A1429" "#2A1F42" "#C084FC" \
    "M20,26h56c2.2,0 4,1.8 4,4v36c0,2.2 -1.8,4 -4,4H20c-2.2,0 -4,-1.8 -4,-4V30c0,-2.2 1.8,-4 4,-4z" \
    "M40,36v24l20,-12z" "#FFFFFF"

build_and_install_stub "org.smarttube.stable" "SmartTube" "#1E1418" "#311B24" "#FB7185" \
    "M18,32c0,-4.4 3.6,-8 8,-8h44c4.4,0 8,3.6 8,8v32c0,4.4 -3.6,8 -8,8H26c-4.4,0 -8,-3.6 -8,-8V32z" \
    "M42,38v20l18,-10z" "#FFFFFF"

build_and_install_stub "com.google.android.youtube.tv" "YouTube" "#240C10" "#401119" "#EF4444" \
    "M18,30c0,-4.4 3.6,-8 8,-8h44c4.4,0 8,3.6 8,8v36c0,4.4 -3.6,8 -8,8H26c-4.4,0 -8,-3.6 -8,-8V30z" \
    "M41,37v22l19,-11z" "#FFFFFF"

build_and_install_stub "com.netflix.ninja" "Netflix" "#180A0D" "#2B0D14" "#B91C1C" \
    "M28,20h10v56H28zM58,20h10v56H58z" \
    "M28,20h10l30,56H58z" "#EF4444"

build_and_install_stub "com.amazon.amazonvideo.livingroom" "Prime Video" "#0A1B2E" "#0E2D4C" "#38BDF8" \
    "M24,40h48c2.2,0 4,1.8 4,4v12c0,2.2 -1.8,4 -4,4H24c-2.2,0 -4,-1.8 -4,-4V44c0,-2.2 1.8,-4 4,-4z" \
    "M28,66c12,7 28,7 40,0l4,4c-14,9 -34,9 -48,0z" "#F8FAFC"

build_and_install_stub "com.disney.disneyplus" "Disney+" "#08142E" "#0D2452" "#38BDF8" \
    "M20,58c10,-16 32,-24 56,-14 -18,-4 -36,4 -46,18z" \
    "M62,24h6v14h-6zM55,31h20v6h-20z" "#E0F2FE"

build_and_install_stub "com.spotify.tv.android" "Spotify" "#0B1F16" "#103223" "#1DB954" \
    "M48,18c16.6,0 30,13.4 30,30S64.6,78 48,78 18,64.6 18,48 31.4,18 48,18z" \
    "M28,39c12,-3.4 28,-2.8 40,2.6l-2.4,4.8c-10.5,-4.6 -24.5,-5.2 -35,-2.2zM31,50c10,-2.8 23,-2.2 33,2.2l-2,4.4c-8.8,-3.8 -20,-4.4 -29,-1.8z" "#0B1F16"

echo "9 CI demo TV apps installed."
