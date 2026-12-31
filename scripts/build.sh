#!/usr/bin/env bash
# Build (and optionally adb-install) KeyForge locally.
# Usage:
#   ./scripts/build.sh           # Build debug APK
#   ./scripts/build.sh install   # Build debug APK and install via adb
#   ./scripts/build.sh release   # Build unsigned release APK
#   ./scripts/build.sh clean     # Clean Gradle build caches
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="${1:-debug}"

# Auto-detect JDK 21 (required by AGP 8.6 / Gradle 8.9) if JAVA_HOME is not set
if [ -z "${JAVA_HOME:-}" ]; then
  for candidate in \
    /usr/lib/jvm/java-21-openjdk-amd64 \
    /usr/lib/jvm/java-21-openjdk-arm64 \
    /usr/lib/jvm/java-17-openjdk-amd64 \
    /usr/lib/jvm/java-17-openjdk-arm64; do
    if [ -d "$candidate" ]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"

# Auto-detect Android SDK
if [ -z "${ANDROID_HOME:-}" ]; then
  if [ -f "$ROOT_DIR/local.properties" ]; then
    SDK_FROM_PROPS="$(grep -E '^sdk\.dir=' "$ROOT_DIR/local.properties" | head -n1 | cut -d= -f2- || true)"
    [ -n "$SDK_FROM_PROPS" ] && export ANDROID_HOME="$SDK_FROM_PROPS"
  fi
fi
if [ -z "${ANDROID_HOME:-}" ]; then
  for candidate in "$HOME/Android/Sdk" "/opt/android-sdk"; do
    if [ -d "$candidate" ]; then
      export ANDROID_HOME="$candidate"
      break
    fi
  done
fi

if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "$ANDROID_HOME" ]; then
  echo "ERROR: Android SDK not found. Run ./scripts/setup-ubuntu.sh first." >&2
  exit 1
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"

# Ensure local.properties exists
if [ ! -f "$ROOT_DIR/local.properties" ]; then
  echo "sdk.dir=$ANDROID_HOME" > "$ROOT_DIR/local.properties"
fi

cd "$ROOT_DIR"

case "$MODE" in
  debug)
    ./gradlew assembleDebug
    APK="app/build/outputs/apk/debug/app-debug.apk"
    echo ""
    echo "Built debug APK: $ROOT_DIR/$APK ($(du -h "$APK" | cut -f1))"
    ;;
  install)
    ./gradlew assembleDebug
    APK="$ROOT_DIR/app/build/outputs/apk/debug/app-debug.apk"
    ADB_BIN="$(command -v adb || echo "$ANDROID_HOME/platform-tools/adb")"
    echo "==> Installing $APK via $ADB_BIN..."
    "$ADB_BIN" install -r "$APK"
    "$ADB_BIN" shell am start -n com.keyforge.app/.MainActivity
    ;;
  release)
    ./gradlew assembleRelease
    APK="app/build/outputs/apk/release/app-release-unsigned.apk"
    echo ""
    echo "Built release APK: $ROOT_DIR/$APK ($(du -h "$APK" | cut -f1))"
    ;;
  clean)
    ./gradlew clean
    echo "Cleaned Gradle build directories."
    ;;
  *)
    echo "Usage: $0 [debug|install|release|clean]" >&2
    exit 2
    ;;
esac
