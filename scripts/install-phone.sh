#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

APK="${1:-wallet.apk}"
if [ ! -f "$APK" ]; then
    ./scripts/build-android.sh "$APK"
fi

echo "Installing $APK on connected device via adb..."
adb install -r "$APK"
echo "✓ Installed successfully! Launching app..."
adb shell am start -n com.shakilnwz.wallet/.MainActivity
