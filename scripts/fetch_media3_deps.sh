#!/usr/bin/env bash
set -euo pipefail

# Downloads and SHA-256-verifies minimal Google AndroidX Media3 (ExoPlayer 1.5.1)
# runtime JARs (HLS + DASH + Progressive/MPEG-TS) into build/deps/jars/.
# Keeps the git repository binary-free and compatible with Gradle-less build.sh.

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
DEPS_DIR="$ROOT_DIR/build/deps"
RAW_DIR="$DEPS_DIR/raw"
JARS_DIR="$DEPS_DIR/jars"
STAMP_FILE="$JARS_DIR/.deps-stamp"

sha256_file() {
    if command -v sha256sum >/dev/null 2>&1; then
        sha256sum "$1" | awk '{print $1}'
    elif command -v shasum >/dev/null 2>&1; then
        shasum -a 256 "$1" | awk '{print $1}'
    else
        echo "ERROR: sha256sum or shasum is required" >&2
        exit 1
    fi
}

SELF_HASH="$(sha256_file "$0")"
if [ -f "$STAMP_FILE" ] && [ "$(cat "$STAMP_FILE")" = "$SELF_HASH" ] && [ -n "$(ls -A "$JARS_DIR"/*.jar 2>/dev/null || true)" ]; then
    exit 0
fi

mkdir -p "$RAW_DIR" "$JARS_DIR"
rm -f "$JARS_DIR"/*.jar "$STAMP_FILE"

# Format: groupId|artifactId|version|ext|sha256
ARTIFACTS=(
    "androidx.media3|media3-common|1.5.1|aar|ee69fc48b9ea9c5e1381cbf89bcab96e254fd7bd1f31891642bb4e1c1f6c6fd7"
    "androidx.media3|media3-container|1.5.1|aar|b163c43acbb47244b3ffedc5f216f349cfc8ca9585d3b73b7f32b7228fd63dff"
    "androidx.media3|media3-database|1.5.1|aar|13bf4ccce6bc9e8ef8e04a62e90fa6c1589b89bee8633f0db9f61ae2c23f6ef6"
    "androidx.media3|media3-datasource|1.5.1|aar|b86cfb137a94bf471d6b2802415edd4fe66038dab6986682133786ca7dd43de2"
    "androidx.media3|media3-decoder|1.5.1|aar|6cd78cad4c1ef8aa16876fcd923eefc3894b538960798698a891cc7f419b8b34"
    "androidx.media3|media3-extractor|1.5.1|aar|f2a146209e040409ed2cea3daa74932011c3b4ac451427f1738569821b21d084"
    "androidx.media3|media3-exoplayer|1.5.1|aar|11bb9687acd2c0bdd0a99a32006c8ac632ac138ffd996ae7293f375514721b51"
    "androidx.media3|media3-exoplayer-hls|1.5.1|aar|8c3ebcc8f7b285aade63cdd61721256db6f392e97d09c6c613196f8885c8bc0d"
    "androidx.media3|media3-exoplayer-dash|1.5.1|aar|4cf70e6f0bea18cf30baa055c6ed0af9193426a6d62421a093da2c30a8a48c9f"
    "androidx.annotation|annotation-jvm|1.6.0|jar|60b10b5ef5769b79570172e015b8159405c92f034ba88b9391a977589c9deb4e"
    "androidx.annotation|annotation-experimental|1.3.1|aar|e4d49dc3880b7b7437ea54ce71461e02897faa4e1ecc53e63ecadb1a14c20c9c"
    "androidx.collection|collection|1.2.0|jar|16d77e8c443fa55fe9a6074d00445d520ca5c9f913cefdbf4828356255214e42"
    "com.google.guava|guava|33.3.1-android|jar|2c3e41d1b380f2044d257947a3aa82dabf3ae4b978622745254aa18b6cf89ab0"
    "com.google.guava|failureaccess|1.0.2|jar|8a8f81cf9b359e3f6dfa691a1e776985c061ef2f223c9b2c80753e1b458e8064"
)

REPOS=(
    "https://dl.google.com/dl/android/maven2"
    "https://maven-central.storage-download.googleapis.com/maven2"
    "https://repo1.maven.org/maven2"
)

download_artifact() {
    local rel_path="$1"
    local dest="$2"
    local tmp="${dest}.tmp"
    for base in "${REPOS[@]}"; do
        local url="${base}/${rel_path}"
        if command -v curl >/dev/null 2>&1; then
            if curl -fsSL --retry 2 --connect-timeout 15 --max-time 60 \
                    -A "FastTVLauncher-Build/1.0" -o "$tmp" "$url" 2>/dev/null; then
                mv -f "$tmp" "$dest"
                return 0
            fi
        elif command -v wget >/dev/null 2>&1; then
            if wget -q --timeout=30 -O "$tmp" "$url" 2>/dev/null; then
                mv -f "$tmp" "$dest"
                return 0
            fi
        fi
        rm -f "$tmp"
    done
    return 1
}

extract_aar_jar() {
    local aar="$1"
    local out_jar="$2"
    if command -v unzip >/dev/null 2>&1; then
        unzip -p "$aar" classes.jar > "$out_jar"
    elif command -v python3 >/dev/null 2>&1; then
        python3 -c "import sys,zipfile; z=zipfile.ZipFile(sys.argv[1]); open(sys.argv[2],'wb').write(z.read('classes.jar'))" "$aar" "$out_jar"
    else
        echo "ERROR: unzip or python3 is required to extract classes.jar from AAR" >&2
        exit 1
    fi
}

echo "[Media3] Ensuring pinned Media3 ExoPlayer 1.5.1 dependencies..."
for entry in "${ARTIFACTS[@]}"; do
    IFS='|' read -r group artifact version ext expected_sha <<< "$entry"
    gpath="${group//./\/}"
    fname="${artifact}-${version}.${ext}"
    rel_path="${gpath}/${artifact}/${version}/${fname}"
    raw_file="$RAW_DIR/$fname"
    jar_out="$JARS_DIR/${artifact}-${version}.jar"

    need_dl=1
    if [ -f "$raw_file" ]; then
        actual="$(sha256_file "$raw_file")"
        if [ "$actual" = "$expected_sha" ]; then
            need_dl=0
        else
            rm -f "$raw_file"
        fi
    fi

    if [ "$need_dl" -eq 1 ]; then
        echo "  Fetching ${group}:${artifact}:${version} (${ext})..."
        if ! download_artifact "$rel_path" "$raw_file"; then
            echo "ERROR: Failed to download ${group}:${artifact}:${version}" >&2
            exit 1
        fi
        actual="$(sha256_file "$raw_file")"
        if [ "$actual" != "$expected_sha" ]; then
            echo "ERROR: SHA-256 mismatch for ${fname}!" >&2
            echo "  Expected: $expected_sha" >&2
            echo "  Actual:   $actual" >&2
            rm -f "$raw_file"
            exit 1
        fi
    fi

    if [ "$ext" = "aar" ]; then
        extract_aar_jar "$raw_file" "$jar_out"
    else
        cp "$raw_file" "$jar_out"
    fi
done

printf '%s\n' "$SELF_HASH" > "$STAMP_FILE"
echo "[Media3] Ready ($(ls -1 "$JARS_DIR"/*.jar | wc -l) verified JARs)."
