#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."
ROOT_DIR="$(pwd)"

echo "==> Building Wallet Android APK (Kotlin + Jetpack Compose)..."

# Detect ANDROID_HOME if not set
if [ -z "${ANDROID_HOME:-}" ]; then
    if [ -d "$HOME/Android/Sdk" ]; then
        export ANDROID_HOME="$HOME/Android/Sdk"
    elif [ -d "/opt/android-sdk" ]; then
        export ANDROID_HOME="/opt/android-sdk"
    elif [ -d "$HOME/.android-sdk" ]; then
        export ANDROID_HOME="$HOME/.android-sdk"
    fi
fi

if [ -z "${ANDROID_HOME:-}" ]; then
    echo "Error: ANDROID_HOME environment variable is not set."
    exit 1
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"

# Prefer JDK 21 from mise when available (AGP 8.7 requires JDK 17-21)
if [ -z "${JAVA_HOME:-}" ] && command -v mise >/dev/null 2>&1; then
    MISE_JDK21="$(mise where java@temurin-21 2>/dev/null || true)"
    if [ -n "$MISE_JDK21" ] && [ -d "$MISE_JDK21" ]; then
        export JAVA_HOME="$MISE_JDK21"
    fi
fi

# Ensure android/local.properties points to ANDROID_HOME
if [ ! -f "$ROOT_DIR/android/local.properties" ]; then
    printf 'sdk.dir=%s\n' "$ANDROID_HOME" > "$ROOT_DIR/android/local.properties"
fi

OUT="${1:-wallet.apk}"

# Version from the latest tag: v1.2.3 -> 1.2.3, versionCode 10203.
# Legacy Gio tags (v0.x.y) floor to 1.0.0 (10000) so the Kotlin rewrite always upgrades cleanly.
TAG="$(git describe --tags --abbrev=0 2>/dev/null || echo v1.0.0)"
VERSION="${TAG#v}"
IFS=. read -r MAJOR MINOR PATCH <<< "$VERSION"
MAJOR="${MAJOR:-1}"; MINOR="${MINOR:-0}"; PATCH="${PATCH:-0}"
CODE=$(( MAJOR * 10000 + MINOR * 100 + PATCH ))
if [ "$CODE" -lt 10000 ]; then
    VERSION="1.0.0"
    CODE=10000
fi

export WALLET_KEYSTORE="${WALLET_KEYSTORE:-$HOME/.local/share/wallet-signing/wallet-release.p12}"
export WALLET_KEYSTORE_PASS_FILE="${WALLET_KEYSTORE_PASS_FILE:-$HOME/.local/share/wallet-signing/wallet-release.pass}"
if [ -f "$WALLET_KEYSTORE" ] && { [ -n "${WALLET_KEYSTORE_PASS:-}" ] || [ -n "${WALLET_KEYSTORE_PASSWORD:-}" ] || [ -f "$WALLET_KEYSTORE_PASS_FILE" ]; }; then
    echo "Signing release APK with keystore: $WALLET_KEYSTORE"
else
    echo "Warning: release keystore not found; release APK will use debug signing."
fi

(
    cd "$ROOT_DIR/android"
    ./gradlew :app:assembleRelease \
        "-PwalletVersionName=$VERSION" \
        "-PwalletVersionCode=$CODE"
)

APK_PATH="$ROOT_DIR/android/app/build/outputs/apk/release/app-release.apk"
cp "$APK_PATH" "$OUT"
echo "✓ Built $OUT ($VERSION, versionCode $CODE)"
ls -lh "$OUT"
