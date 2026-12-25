#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
TEST_BUILD_DIR="$ROOT_DIR/build/unit-tests"
GEN_DIR="$ROOT_DIR/build/gen"

# Auto-detect Android SDK vs local Pi 5 toolchain (mirrors build.sh)
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT/platforms" ]; then
    ANDROID_JAR="$(ls -d "$SDK_ROOT"/platforms/android-*/android.jar | sort -V | tail -n 1)"
else
    TOOLS_DIR="${TOOLS_DIR:-/home/dursun/TV/tools_bin}"
    ANDROID_JAR="$TOOLS_DIR/android.jar"
fi

if [ ! -f "$ANDROID_JAR" ]; then
    echo "ERROR: android.jar not found at $ANDROID_JAR" >&2
    exit 1
fi

# Ensure Media3 deps and R.java exist
bash "$ROOT_DIR/scripts/fetch_media3_deps.sh"
if [ ! -f "$GEN_DIR/com/dursun/atvlauncher/R.java" ]; then
    "$ROOT_DIR/build.sh" >/dev/null
fi

DEPS_CP=""
for j in "$ROOT_DIR"/build/deps/jars/*.jar; do
    if [ -z "$DEPS_CP" ]; then
        DEPS_CP="$j"
    else
        DEPS_CP="$DEPS_CP:$j"
    fi
done

rm -rf "$TEST_BUILD_DIR"
mkdir -p "$TEST_BUILD_DIR"

JAVA_FILES=()
while IFS= read -r f; do JAVA_FILES+=("$f"); done < <(find "$ROOT_DIR/src" "$GEN_DIR" "$ROOT_DIR/tests" -name "*.java")

echo "[Unit Tests] Compiling JVM test suite..."
javac -encoding UTF-8 -source 1.8 -target 1.8 \
    -classpath "$ANDROID_JAR:$DEPS_CP" \
    -d "$TEST_BUILD_DIR" \
    "${JAVA_FILES[@]}"

echo "[Unit Tests] Running FtlUnitTests..."
java -cp "$TEST_BUILD_DIR:$ANDROID_JAR:$DEPS_CP" com.dursun.atvlauncher.FtlUnitTests
