#!/usr/bin/env bash
set -euo pipefail

TARGET="${1:-}"
if [ -z "$TARGET" ]; then
    echo "Usage: $0 <TV_IP>:5555"
    exit 1
fi
ADB="${ADB:-adb}"
APK="$(cd "$(dirname "$0")" && pwd)/build/atv-launcher.apk"

if [ ! -f "$APK" ]; then
    echo "APK not found. Run ./build.sh first."
    exit 1
fi

echo "Connecting to $TARGET..."
"$ADB" connect "$TARGET" || true

echo "Installing Fast TV Launcher (FTL)..."
"$ADB" -s "$TARGET" install -r "$APK"

echo "Setting com.dursun.atvlauncher/.MainActivity as default HOME..."
"$ADB" -s "$TARGET" shell "cmd package set-home-activity com.dursun.atvlauncher/.MainActivity"

echo "Verifying Voice Assistant (Katniss) stays active..."
"$ADB" -s "$TARGET" shell "settings get secure voice_interaction_service"
"$ADB" -s "$TARGET" shell "cmd package resolve-activity -a android.intent.action.ASSIST | head -n 5"

echo "Done! Press HOME on your TV remote."
