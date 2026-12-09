#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
TOOLS_DIR="${TOOLS_DIR:-/home/dursun/TV/tools_bin}"
ANDROID_JAR="$TOOLS_DIR/android.jar"
R8_JAR="$TOOLS_DIR/r8.jar"

BUILD_DIR="$ROOT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
KEYSTORE="$BUILD_DIR/atv-launcher.jks"
UNSIGNED_APK="$BUILD_DIR/atv-launcher-unsigned.apk"
ALIGNED_APK="$BUILD_DIR/atv-launcher-aligned.apk"
FINAL_APK="$BUILD_DIR/atv-launcher.apk"

rm -rf "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"

echo "[1/5] Generating R.java and packaging resources..."
aapt package -f -m \
    -J "$GEN_DIR" \
    -M "$ROOT_DIR/AndroidManifest.xml" \
    -S "$ROOT_DIR/res" \
    -I "$ANDROID_JAR" \
    -F "$UNSIGNED_APK"

echo "[2/5] Compiling Java sources with ecj..."
mapfile -t JAVA_FILES < <(find "$ROOT_DIR/src" "$GEN_DIR" -name "*.java")
ecj -proc:none -encoding UTF-8 -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" -d "$OBJ_DIR" "${JAVA_FILES[@]}"

echo "[3/5] Converting bytecode to DEX with r8..."
mapfile -t CLASS_FILES < <(find "$OBJ_DIR" -name "*.class")
java -cp "$R8_JAR" com.android.tools.r8.D8 \
    --min-api 26 \
    --lib "$ANDROID_JAR" \
    --output "$DEX_DIR" \
    "${CLASS_FILES[@]}"

echo "[4/5] Adding classes.dex and aligning APK..."
(cd "$DEX_DIR" && aapt add "$UNSIGNED_APK" classes.dex)
zipalign -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

echo "[5/5] Signing APK..."
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass android123 \
        -keypass android123 \
        -alias atvlauncher \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Dursun, OU=TV, O=Home, L=TR, S=TR, C=TR" >/dev/null 2>&1
fi

apksigner sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android123 \
    --key-pass pass:android123 \
    --ks-key-alias atvlauncher \
    --out "$FINAL_APK" \
    "$ALIGNED_APK"

apksigner verify "$FINAL_APK"
ls -lh "$FINAL_APK"
echo "Build succeeded: $FINAL_APK"
