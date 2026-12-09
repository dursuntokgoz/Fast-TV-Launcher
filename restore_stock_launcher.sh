#!/usr/bin/env bash
set -euo pipefail

TARGET="${1:-192.168.2.119:5555}"
ADB="${ADB:-/home/dursun/TV/adb}"

"$ADB" connect "$TARGET" || true

# Detect stock launcher installed on target (Android TV vs Google TV)
if "$ADB" -s "$TARGET" shell "pm list packages com.google.android.apps.tv.launcherx" | grep -q launcherx; then
    STOCK="com.google.android.apps.tv.launcherx/.home.HomeActivity"
    echo "Restoring Google TV stock launcher ($STOCK)..."
    "$ADB" -s "$TARGET" shell "cmd package set-home-activity com.google.android.apps.tv.launcherx" || true
elif "$ADB" -s "$TARGET" shell "pm list packages com.google.android.tvlauncher" | grep -q tvlauncher; then
    echo "Restoring Android TV stock launcher (com.google.android.tvlauncher)..."
    "$ADB" -s "$TARGET" shell "cmd package set-home-activity com.google.android.tvlauncher/.MainActivity"
fi

echo "Done! Stock launcher restored."
