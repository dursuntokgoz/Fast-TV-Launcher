#!/usr/bin/env bash
set -euo pipefail

# CI-only helper: builds and installs 9 lightweight TV Leanback stub apps
# with crisp full-bleed 640x360 (16:9) PNG TV banners and icons so CI screenshots
# accurately demonstrate how rectangular TV banners fill the grid edge-to-edge.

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

# Tiny Java2D generator for crisp anti-aliased full-bleed 640x360 TV banners & 192x192 icons
cat > "$WORK_DIR/BannerGen.java" <<'JAVAEOF'
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class BannerGen {
    public static void main(String[] args) throws Exception {
        String outBanner = args[0];
        String outIcon = args[1];
        String title = args[2];
        String subtitle = args[3];
        Color c1 = Color.decode(args[4]);
        Color c2 = Color.decode(args[5]);
        Color fg = Color.decode(args[6]);
        Color badgeBg = Color.decode(args[7]);
        String style = args[8];

        renderBanner(outBanner, title, subtitle, c1, c2, fg, badgeBg, style);
        renderIcon(outIcon, title, c1, c2, fg, badgeBg, style);
    }

    private static void setupHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    private static void renderBanner(String path, String title, String sub,
            Color c1, Color c2, Color fg, Color badgeBg, String style) throws Exception {
        int w = 640, h = 360;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        setupHints(g);

        // Full-bleed rich brand gradient
        g.setPaint(new GradientPaint(0, 0, c1, w, h, c2));
        g.fillRect(0, 0, w, h);

        // Subtle studio diagonal light sheen
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 28), w * 0.6f, h, new Color(255, 255, 255, 0)));
        Polygon sheen = new Polygon(new int[]{0, w, w, 0}, new int[]{0, 0, h / 3, (int)(h * 0.65)}, 4);
        g.fill(sheen);

        if ("wordmark".equals(style)) {
            // Bold full-width wordmark (e.g., NETFLIX)
            g.setColor(fg);
            Font f = new Font("SansSerif", Font.BOLD, 96);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(title);
            int tx = (w - tw) / 2;
            int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
            g.drawString(title, tx, ty);
        } else if ("prime".equals(style)) {
            g.setColor(fg);
            Font f = new Font("SansSerif", Font.BOLD, 68);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            int tx = (w - fm.stringWidth(title)) / 2;
            g.drawString(title, tx, 178);
            g.setColor(badgeBg);
            g.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new QuadCurve2D.Float(175, 222, 320, 285, 465, 222));
        } else if ("disney".equals(style)) {
            g.setColor(badgeBg);
            g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new QuadCurve2D.Float(130, 145, 320, 52, 510, 145));
            g.setColor(fg);
            Font f = new Font("SansSerif", Font.BOLD, 82);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(title, (w - fm.stringWidth(title)) / 2, 240);
        } else {
            // Crisp left emblem + bold brand wordmark filling the tile (YouTube, Spotify, Canlı TV, etc.)
            int iconSize = 112;
            int gap = 28;
            Font f = new Font("SansSerif", Font.BOLD, title.length() > 9 ? 54 : 66);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            int textW = fm.stringWidth(title);
            int totalW = iconSize + gap + textW;
            int startX = Math.max(36, (w - totalW) / 2);
            int iconY = (h - iconSize) / 2;

            if ("play".equals(style)) {
                g.setColor(badgeBg);
                g.fillRoundRect(startX, iconY + 12, iconSize, iconSize - 24, 28, 28);
                g.setColor(Color.WHITE);
                Polygon tri = new Polygon(
                        new int[]{startX + 42, startX + 42, startX + 80},
                        new int[]{iconY + 34, iconY + 78, iconY + 56}, 3);
                g.fill(tri);
            } else if ("spotify".equals(style)) {
                g.setColor(badgeBg);
                g.fillOval(startX, iconY, iconSize, iconSize);
                g.setColor(c1);
                g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new QuadCurve2D.Float(startX + 24, iconY + 40, startX + 56, iconY + 28, startX + 88, iconY + 42));
                g.draw(new QuadCurve2D.Float(startX + 28, iconY + 60, startX + 56, iconY + 50, startX + 82, iconY + 62));
                g.draw(new QuadCurve2D.Float(startX + 34, iconY + 78, startX + 56, iconY + 70, startX + 76, iconY + 80));
            } else {
                g.setColor(badgeBg);
                g.fillRoundRect(startX, iconY, iconSize, iconSize, 28, 28);
                g.setColor(Color.WHITE);
                Polygon tri = new Polygon(
                        new int[]{startX + 40, startX + 40, startX + 80},
                        new int[]{iconY + 32, iconY + 80, iconY + 56}, 3);
                g.fill(tri);
            }

            g.setColor(fg);
            int textY = (h - fm.getHeight()) / 2 + fm.getAscent() - (sub.isEmpty() ? 0 : 12);
            g.drawString(title, startX + iconSize + gap, textY);
            if (!sub.isEmpty()) {
                g.setFont(new Font("SansSerif", Font.PLAIN, 26));
                g.setColor(new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 195));
                g.drawString(sub, startX + iconSize + gap + 2, textY + 36);
            }
        }

        g.dispose();
        ImageIO.write(img, "png", new File(path));
    }

    private static void renderIcon(String path, String title,
            Color c1, Color c2, Color fg, Color badgeBg, String style) throws Exception {
        int s = 192;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        setupHints(g);

        g.setPaint(new GradientPaint(0, 0, c1, s, s, c2));
        g.fillRoundRect(0, 0, s, s, 36, 36);

        if ("play".equals(style)) {
            g.setColor(badgeBg);
            g.fillRoundRect(28, 44, 136, 104, 30, 30);
            g.setColor(Color.WHITE);
            g.fill(new Polygon(new int[]{78, 78, 126}, new int[]{68, 124, 96}, 3));
        } else if ("spotify".equals(style)) {
            g.setColor(badgeBg);
            g.fillOval(30, 30, 132, 132);
            g.setColor(c1);
            g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new QuadCurve2D.Float(58, 76, 96, 62, 134, 78));
            g.draw(new QuadCurve2D.Float(64, 98, 96, 86, 128, 100));
            g.draw(new QuadCurve2D.Float(70, 120, 96, 110, 122, 122));
        } else if ("tv".equals(style)) {
            g.setColor(new Color(255, 255, 255, 36));
            g.fillRoundRect(26, 38, 140, 104, 24, 24);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawRoundRect(30, 42, 132, 96, 20, 20);
            g.fill(new Polygon(new int[]{82, 82, 120}, new int[]{70, 110, 90}, 3));
            g.fillRoundRect(68, 150, 56, 8, 4, 4);
        } else {
            g.setColor(fg);
            String mark = title.substring(0, 1).toUpperCase();
            Font f = new Font("SansSerif", Font.BOLD, 104);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(mark, (s - fm.stringWidth(mark)) / 2, (s - fm.getHeight()) / 2 + fm.getAscent());
        }

        g.dispose();
        ImageIO.write(img, "png", new File(path));
    }
}
JAVAEOF

javac "$WORK_DIR/BannerGen.java"

build_and_install_stub() {
    local pkg="$1"
    local label="$2"
    local banner_title="$3"
    local banner_sub="$4"
    local c1="$5"
    local c2="$6"
    local fg="$7"
    local badge="$8"
    local style="$9"

    local app_dir="$WORK_DIR/$pkg"
    local pkg_path="${pkg//./\/}"
    mkdir -p "$app_dir/src/$pkg_path" "$app_dir/res/drawable-xhdpi" "$app_dir/gen" "$app_dir/obj" "$app_dir/dex"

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

    java -Djava.awt.headless=true -cp "$WORK_DIR" BannerGen \
        "$app_dir/res/drawable-xhdpi/banner.png" \
        "$app_dir/res/drawable-xhdpi/icon.png" \
        "$banner_title" "$banner_sub" "$c1" "$c2" "$fg" "$badge" "$style"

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

# v12.0 Stage 23 Multi-OEM Regression Stubs:
# 1. com.demo.oemsettings: No icon (Android default green robot) + label "Settings"
#    -> Must be replaced by IconQualityInspector with crisp white gear on dark slate + LabelNormalizer "TV Ayarları"
# 2. com.demo.mediacenter: CamelCase label "MediaCenter"
#    -> Must be normalized by LabelNormalizer to "Medya Merkezi"
# 3. com.demo.sideload.setupwizard: User-installed (!FLAG_SYSTEM) non-Leanback APK with "setupwizard" & "TestActivity"
#    -> Must NEVER be filtered by OemAppFilter ("Sideload Tool" must remain visible!)
build_stage23_oem_stubs() {
    # Stub 1: Default robot icon + raw "Settings" label
    local pkg="com.demo.oemsettings"
    local app_dir="$WORK_DIR/$pkg"
    local pkg_path="${pkg//./\/}"
    mkdir -p "$app_dir/src/$pkg_path" "$app_dir/res" "$app_dir/gen" "$app_dir/obj" "$app_dir/dex"
    cat > "$app_dir/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg"
    android:versionCode="1"
    android:versionName="1.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30" />
    <application android:label="Settings">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:label="Settings">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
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
    "$AAPT" package -f -m -J "$app_dir/gen" -M "$app_dir/AndroidManifest.xml" -S "$app_dir/res" -I "$PLAT_JAR" -F "$app_dir/unsigned.apk"
    javac -source 1.8 -target 1.8 -classpath "$PLAT_JAR" -d "$app_dir/obj" "$app_dir/src/$pkg_path/MainActivity.java"
    "$D8_BIN" --min-api 26 --lib "$PLAT_JAR" --output "$app_dir/dex" "$app_dir/obj/$pkg_path/MainActivity.class"
    (cd "$app_dir/dex" && "$AAPT" add "$app_dir/unsigned.apk" classes.dex >/dev/null)
    "$ZIPALIGN" -f -p 4 "$app_dir/unsigned.apk" "$app_dir/aligned.apk"
    "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android123 --key-pass pass:android123 --ks-key-alias demo --out "$app_dir/signed.apk" "$app_dir/aligned.apk"
    adb install -r "$app_dir/signed.apk"

    # Stub 2: CamelCase "MediaCenter" with teal icon
    local pkg2="com.demo.mediacenter"
    local dir2="$WORK_DIR/$pkg2"
    local path2="${pkg2//./\/}"
    mkdir -p "$dir2/src/$path2" "$dir2/res/drawable-xhdpi" "$dir2/gen" "$dir2/obj" "$dir2/dex"
    java -Djava.awt.headless=true -cp "$WORK_DIR" BannerGen \
        "$dir2/res/drawable-xhdpi/unused_banner.png" \
        "$dir2/res/drawable-xhdpi/icon.png" \
        "MediaCenter" "" "#0F766E" "#115E59" "#FFFFFF" "#2DD4BF" "tv"
    rm -f "$dir2/res/drawable-xhdpi/unused_banner.png"
    cat > "$dir2/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg2"
    android:versionCode="1"
    android:versionName="1.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30" />
    <application android:icon="@drawable/icon" android:label="MediaCenter">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:label="MediaCenter">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
EOF
    cat > "$dir2/src/$path2/MainActivity.java" <<EOF
package $pkg2;
import android.app.Activity;
public class MainActivity extends Activity {}
EOF
    "$AAPT" package -f -m -J "$dir2/gen" -M "$dir2/AndroidManifest.xml" -S "$dir2/res" -I "$PLAT_JAR" -F "$dir2/unsigned.apk"
    javac -source 1.8 -target 1.8 -classpath "$PLAT_JAR" -d "$dir2/obj" "$dir2/src/$path2/MainActivity.java" "$dir2/gen/$path2/R.java"
    "$D8_BIN" --min-api 26 --lib "$PLAT_JAR" --output "$dir2/dex" "$dir2/obj/$path2/MainActivity.class"
    (cd "$dir2/dex" && "$AAPT" add "$dir2/unsigned.apk" classes.dex >/dev/null)
    "$ZIPALIGN" -f -p 4 "$dir2/unsigned.apk" "$dir2/aligned.apk"
    "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android123 --key-pass pass:android123 --ks-key-alias demo --out "$dir2/signed.apk" "$dir2/aligned.apk"
    adb install -r "$dir2/signed.apk"

    # Stub 3: User-installed sideload APK with setupwizard/TestActivity names -> NEVER filtered by OemAppFilter!
    local pkg3="com.demo.sideload.setupwizard"
    local dir3="$WORK_DIR/$pkg3"
    local path3="${pkg3//./\/}"
    mkdir -p "$dir3/src/$path3" "$dir3/res/drawable-xhdpi" "$dir3/gen" "$dir3/obj" "$dir3/dex"
    java -Djava.awt.headless=true -cp "$WORK_DIR" BannerGen \
        "$dir3/res/drawable-xhdpi/unused_banner.png" \
        "$dir3/res/drawable-xhdpi/icon.png" \
        "Sideload" "" "#4338CA" "#312E81" "#FFFFFF" "#818CF8" "play"
    rm -f "$dir3/res/drawable-xhdpi/unused_banner.png"
    cat > "$dir3/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg3"
    android:versionCode="1"
    android:versionName="1.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30" />
    <application android:icon="@drawable/icon" android:label="Sideload Tool">
        <activity
            android:name=".TestActivity"
            android:exported="true"
            android:label="Sideload Tool">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
EOF
    cat > "$dir3/src/$path3/TestActivity.java" <<EOF
package $pkg3;
import android.app.Activity;
public class TestActivity extends Activity {}
EOF
    "$AAPT" package -f -m -J "$dir3/gen" -M "$dir3/AndroidManifest.xml" -S "$dir3/res" -I "$PLAT_JAR" -F "$dir3/unsigned.apk"
    javac -source 1.8 -target 1.8 -classpath "$PLAT_JAR" -d "$dir3/obj" "$dir3/src/$path3/TestActivity.java" "$dir3/gen/$path3/R.java"
    "$D8_BIN" --min-api 26 --lib "$PLAT_JAR" --output "$dir3/dex" "$dir3/obj/$path3/TestActivity.class"
    (cd "$dir3/dex" && "$AAPT" add "$dir3/unsigned.apk" classes.dex >/dev/null)
    "$ZIPALIGN" -f -p 4 "$dir3/unsigned.apk" "$dir3/aligned.apk"
    "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android123 --key-pass pass:android123 --ks-key-alias demo --out "$dir3/signed.apk" "$dir3/aligned.apk"
    adb install -r "$dir3/signed.apk"
}

if [ "${1:-}" = "--stage23-only" ]; then
    echo "Installing Stage 23 v12.0 Multi-OEM regression stubs..."
    build_stage23_oem_stubs
    echo "3 Stage 23 Multi-OEM regression stubs installed."
    exit 0
fi

echo "Installing 10 CI TV demo apps with full-bleed 640x360 banners..."
build_and_install_stub "com.google.android.youtube.tv" "YouTube" "YouTube" "" "#F3F4F6" "#E2E6EE" "#18181B" "#FF0000" "play"
build_and_install_stub "com.netflix.ninja" "Netflix" "NETFLIX" "" "#F2F4F8" "#E2E6EE" "#D91E18" "#D91E18" "wordmark"
build_and_install_stub "com.amazon.amazonvideo.livingroom" "Prime Video" "prime video" "" "#0275B8" "#00467A" "#FFFFFF" "#38BDF8" "prime"
build_and_install_stub "com.disney.disneyplus" "Disney+" "Disney+" "" "#14348A" "#0B1D52" "#FFFFFF" "#38BDF8" "disney"
build_and_install_stub "com.spotify.tv.android" "Spotify" "Spotify" "" "#1DB954" "#117A37" "#FFFFFF" "#FFFFFF" "spotify"
build_and_install_stub "org.smarttube.stable" "SmartTube" "SmartTube" "Reklamsız TV" "#DC2626" "#991B1B" "#FFFFFF" "#FB7185" "play"
build_and_install_stub "com.livetuner" "Canlı TV" "CANLI TV" "HD Yayın" "#0284C7" "#0369A1" "#FFFFFF" "#38BDF8" "tv"
build_and_install_stub "com.lagradost.cloudstream3" "CloudStream" "CloudStream" "Film & Dizi" "#4F46E5" "#312E81" "#FFFFFF" "#818CF8" "tv"
build_and_install_stub "com.bp.box" "IPTV Box" "IPTV Box" "Canlı Kanallar" "#7C3AED" "#5B21B6" "#FFFFFF" "#C084FC" "play"
build_and_install_stub "com.tabii.tv" "tabii" "tabii" "TRT Dijital" "#EA580C" "#C2410C" "#FFFFFF" "#FDBA74" "tv"

# v6.1 Regression Stub #1: Pure white monochrome gear icon on transparent background (no banner)
# Simulates Android TV Settings (com.android.tv.settings) to prove dark-slate contrast (never white-on-white).
build_white_gear_icon_stub() {
    local pkg="com.demo.tvsettings"
    local label="TV Ayarlar"
    local app_dir="$WORK_DIR/$pkg"
    local pkg_path="${pkg//./\/}"
    mkdir -p "$app_dir/src/$pkg_path" "$app_dir/res/drawable-xhdpi" "$app_dir/gen" "$app_dir/obj" "$app_dir/dex"

    cat > "$WORK_DIR/WhiteGearGen.java" <<'WGEOF'
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class WhiteGearGen {
    public static void main(String[] args) throws Exception {
        int s = 192;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        double cx = s / 2.0, cy = s / 2.0;
        for (int i = 0; i < 8; i++) {
            AffineTransform old = g.getTransform();
            g.rotate(i * Math.PI / 4.0, cx, cy);
            g.fillRoundRect((int)(cx - 14), 18, 28, 38, 10, 10);
            g.setTransform(old);
        }
        Area ring = new Area(new Ellipse2D.Double(cx - 56, cy - 56, 112, 112));
        ring.subtract(new Area(new Ellipse2D.Double(cx - 26, cy - 26, 52, 52)));
        g.fill(ring);
        g.dispose();
        ImageIO.write(img, "png", new File(args[0]));
    }
}
WGEOF
    javac "$WORK_DIR/WhiteGearGen.java"
    java -Djava.awt.headless=true -cp "$WORK_DIR" WhiteGearGen "$app_dir/res/drawable-xhdpi/icon.png"

    cat > "$app_dir/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg"
    android:versionCode="1"
    android:versionName="1.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30" />
    <application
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

    "$AAPT" package -f -m -J "$app_dir/gen" -M "$app_dir/AndroidManifest.xml" -S "$app_dir/res" -I "$PLAT_JAR" -F "$app_dir/unsigned.apk"
    javac -source 1.8 -target 1.8 -classpath "$PLAT_JAR" -d "$app_dir/obj" "$app_dir/src/$pkg_path/MainActivity.java" "$app_dir/gen/$pkg_path/R.java"
    "$D8_BIN" --min-api 26 --lib "$PLAT_JAR" --output "$app_dir/dex" "$app_dir/obj/$pkg_path/MainActivity.class"
    (cd "$app_dir/dex" && "$AAPT" add "$app_dir/unsigned.apk" classes.dex >/dev/null)
    "$ZIPALIGN" -f -p 4 "$app_dir/unsigned.apk" "$app_dir/aligned.apk"
    "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android123 --key-pass pass:android123 --ks-key-alias demo --out "$app_dir/signed.apk" "$app_dir/aligned.apk"
    adb install -r "$app_dir/signed.apk"
}

# v6.1 Regression Stub #2: Multi-activity package where a secondary launcher activity has a raw class name label
# Proves selectPrimaryResolveInfo + resolveBestLabel + resolveBestIcon never pick the broken sub-activity.
build_multi_activity_stub() {
    local pkg="com.demo.multiactivity"
    local app_dir="$WORK_DIR/$pkg"
    local pkg_path="${pkg//./\/}"
    mkdir -p "$app_dir/src/$pkg_path" "$app_dir/res/drawable-xhdpi" "$app_dir/gen" "$app_dir/obj" "$app_dir/dex"

    java -Djava.awt.headless=true -cp "$WORK_DIR" BannerGen \
        "$app_dir/res/drawable-xhdpi/unused_banner.png" \
        "$app_dir/res/drawable-xhdpi/icon.png" \
        "TV Rehberi" "" "#0E7C7B" "#08575A" "#FFFFFF" "#38BDF8" "tv"
    rm -f "$app_dir/res/drawable-xhdpi/unused_banner.png"

    cat > "$app_dir/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg"
    android:versionCode="1"
    android:versionName="1.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="30" />
    <application
        android:icon="@drawable/icon"
        android:label="TV Rehberi">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:icon="@drawable/icon"
            android:label="TV Rehberi">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity
            android:name=".SubSettingsActivity"
            android:exported="true"
            android:label="com.demo.multiactivity.SubSettingsActivity">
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
    cat > "$app_dir/src/$pkg_path/SubSettingsActivity.java" <<EOF
package $pkg;
import android.app.Activity;
public class SubSettingsActivity extends Activity {}
EOF

    "$AAPT" package -f -m -J "$app_dir/gen" -M "$app_dir/AndroidManifest.xml" -S "$app_dir/res" -I "$PLAT_JAR" -F "$app_dir/unsigned.apk"
    javac -source 1.8 -target 1.8 -classpath "$PLAT_JAR" -d "$app_dir/obj" \
        "$app_dir/src/$pkg_path/MainActivity.java" \
        "$app_dir/src/$pkg_path/SubSettingsActivity.java" \
        "$app_dir/gen/$pkg_path/R.java"
    "$D8_BIN" --min-api 26 --lib "$PLAT_JAR" --output "$app_dir/dex" \
        "$app_dir/obj/$pkg_path/MainActivity.class" \
        "$app_dir/obj/$pkg_path/SubSettingsActivity.class"
    (cd "$app_dir/dex" && "$AAPT" add "$app_dir/unsigned.apk" classes.dex >/dev/null)
    "$ZIPALIGN" -f -p 4 "$app_dir/unsigned.apk" "$app_dir/aligned.apk"
    "$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android123 --key-pass pass:android123 --ks-key-alias demo --out "$app_dir/signed.apk" "$app_dir/aligned.apk"
    adb install -r "$app_dir/signed.apk"
}

echo "Installing v6.1 regression test stubs (white-icon TV Settings + multi-activity package)..."
build_white_gear_icon_stub
build_multi_activity_stub

echo "12 CI demo TV apps installed (10 banner apps + 2 v6.1 icon/label regression apps)."
