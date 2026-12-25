#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
BUILD_DIR="$ROOT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
KEYSTORE="${FTL_KEYSTORE_PATH:-$BUILD_DIR/atv-launcher.jks}"
KEYSTORE_PASS="${FTL_KEYSTORE_PASS:-android123}"
KEY_PASS="${FTL_KEY_PASS:-$KEYSTORE_PASS}"
KEY_ALIAS="${FTL_KEY_ALIAS:-atvlauncher}"
UNSIGNED_APK="$BUILD_DIR/atv-launcher-unsigned.apk"
ALIGNED_APK="$BUILD_DIR/atv-launcher-aligned.apk"
FINAL_APK="$BUILD_DIR/atv-launcher.apk"

# Auto-detect Android SDK (GitHub Actions / standard SDK) vs local Pi 5 toolchain
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT/build-tools" ]; then
    BT_DIR="$(ls -d "$SDK_ROOT"/build-tools/* | sort -V | tail -n 1)"
    PLAT_JAR="$(ls -d "$SDK_ROOT"/platforms/android-*/android.jar | sort -V | tail -n 1)"
    AAPT="$BT_DIR/aapt"
    ZIPALIGN="$BT_DIR/zipalign"
    APKSIGNER="$BT_DIR/apksigner"
    D8_BIN="$BT_DIR/d8"
    ANDROID_JAR="$PLAT_JAR"
    USE_JAVAC=1
else
    TOOLS_DIR="${TOOLS_DIR:-/home/dursun/TV/tools_bin}"
    ANDROID_JAR="$TOOLS_DIR/android.jar"
    R8_JAR="$TOOLS_DIR/r8.jar"
    AAPT="aapt"
    ZIPALIGN="zipalign"
    APKSIGNER="apksigner"
    D8_BIN=""
    USE_JAVAC=0
fi

DEPS_JARS_DIR="$BUILD_DIR/deps/jars"
DEPS_DEX_DIR="$BUILD_DIR/deps/dex"
DEPS_DEX_ZIP="$DEPS_DEX_DIR/deps-dex.zip"
DEPS_DEX_STAMP="$DEPS_DEX_DIR/.dex-stamp"

bash "$ROOT_DIR/scripts/fetch_media3_deps.sh"

DEPS_JARS=()
D8_CP_ARGS=()
DEPS_CP=""
for j in "$DEPS_JARS_DIR"/*.jar; do
    DEPS_JARS+=("$j")
    D8_CP_ARGS+=(--classpath "$j")
    if [ -z "$DEPS_CP" ]; then
        DEPS_CP="$j"
    else
        DEPS_CP="$DEPS_CP:$j"
    fi
done

rm -rf "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$DEPS_DEX_DIR"

echo "[1/5] Generating R.java and packaging resources..."
"$AAPT" package -f -m \
    -J "$GEN_DIR" \
    -M "$ROOT_DIR/AndroidManifest.xml" \
    -S "$ROOT_DIR/res" \
    -I "$ANDROID_JAR" \
    -F "$UNSIGNED_APK"

echo "[2/5] Compiling Java sources..."
JAVA_FILES=()
while IFS= read -r f; do JAVA_FILES+=("$f"); done < <(find "$ROOT_DIR/src" "$GEN_DIR" -name "*.java")
if [ "$USE_JAVAC" -eq 1 ]; then
    javac -encoding UTF-8 -source 1.8 -target 1.8 -classpath "$ANDROID_JAR:$DEPS_CP" -d "$OBJ_DIR" "${JAVA_FILES[@]}"
else
    ecj -proc:none -encoding UTF-8 -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" -classpath "$DEPS_CP" -d "$OBJ_DIR" "${JAVA_FILES[@]}"
fi

echo "[3/5] Converting bytecode to DEX..."
CUR_DEPS_STAMP="$(cat "$DEPS_JARS_DIR/.deps-stamp")"
if [ ! -f "$DEPS_DEX_ZIP" ] || [ ! -f "$DEPS_DEX_STAMP" ] || [ "$(cat "$DEPS_DEX_STAMP")" != "$CUR_DEPS_STAMP" ]; then
    echo "  Pre-dexing Media3 ExoPlayer dependencies (cached)..."
    rm -f "$DEPS_DEX_ZIP" "$DEPS_DEX_STAMP"
    if [ -n "$D8_BIN" ]; then
        "$D8_BIN" --release --min-api 26 --lib "$ANDROID_JAR" --output "$DEPS_DEX_ZIP" "${DEPS_JARS[@]}"
    else
        java -cp "$R8_JAR" com.android.tools.r8.D8 \
            --release \
            --min-api 26 \
            --lib "$ANDROID_JAR" \
            --output "$DEPS_DEX_ZIP" \
            "${DEPS_JARS[@]}"
    fi
    printf '%s\n' "$CUR_DEPS_STAMP" > "$DEPS_DEX_STAMP"
fi

CLASS_FILES=()
while IFS= read -r f; do CLASS_FILES+=("$f"); done < <(find "$OBJ_DIR" -name "*.class")
if [ -n "$D8_BIN" ]; then
    "$D8_BIN" --min-api 26 --lib "$ANDROID_JAR" "${D8_CP_ARGS[@]}" --output "$DEX_DIR" "${CLASS_FILES[@]}" "$DEPS_DEX_ZIP"
else
    java -cp "$R8_JAR" com.android.tools.r8.D8 \
        --min-api 26 \
        --lib "$ANDROID_JAR" \
        "${D8_CP_ARGS[@]}" \
        --output "$DEX_DIR" \
        "${CLASS_FILES[@]}" "$DEPS_DEX_ZIP"
fi

echo "[4/5] Adding classes.dex and aligning APK..."
(cd "$DEX_DIR" && for dex in classes*.dex; do "$AAPT" add "$UNSIGNED_APK" "$dex"; done)
"$ZIPALIGN" -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

echo "[5/5] Signing APK..."
if [ -n "${FTL_KEYSTORE_PATH:-}" ] && [ ! -f "$KEYSTORE" ]; then
    echo "ERROR: FTL_KEYSTORE_PATH is set but file does not exist: $KEYSTORE" >&2
    exit 1
fi
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass "$KEYSTORE_PASS" \
        -keypass "$KEY_PASS" \
        -alias "$KEY_ALIAS" \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Dursun, OU=TV, O=Home, L=TR, S=TR, C=TR" >/dev/null 2>&1
fi

FTL_SIGN_KS_PASS="$KEYSTORE_PASS" FTL_SIGN_KEY_PASS="$KEY_PASS" "$APKSIGNER" sign \
    --ks "$KEYSTORE" \
    --ks-pass "env:FTL_SIGN_KS_PASS" \
    --key-pass "env:FTL_SIGN_KEY_PASS" \
    --ks-key-alias "$KEY_ALIAS" \
    --out "$FINAL_APK" \
    "$ALIGNED_APK"

"$APKSIGNER" verify "$FINAL_APK"
ls -lh "$FINAL_APK"
if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$FINAL_APK"
fi
echo "Build succeeded: $FINAL_APK"
