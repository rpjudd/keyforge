#!/usr/bin/env bash
# Turnkey development environment setup for KeyForge on stock Ubuntu (24.04 / 25.04 / 26.04).
# Installs OpenJDK 21, build tools, Android SDK (platform 35, build-tools 35.0.0),
# and writes local.properties.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
CMDLINE_TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

echo "==> [1/4] Installing Ubuntu system packages..."
if command -v sudo >/dev/null 2>&1; then
  SUDO="sudo"
else
  SUDO=""
fi

$SUDO apt-get update -y
$SUDO apt-get install -y \
  openjdk-21-jdk-headless \
  git \
  curl \
  unzip \
  ca-certificates

# Optional: install adb if available (for one-command USB/Wi-Fi sideloading)
$SUDO apt-get install -y adb >/dev/null 2>&1 || $SUDO apt-get install -y android-tools-adb >/dev/null 2>&1 || true

# Locate JDK 21 (or fallback to active java)
if [ -d "/usr/lib/jvm/java-21-openjdk-amd64" ]; then
  export JAVA_HOME="/usr/lib/jvm/java-21-openjdk-amd64"
elif [ -d "/usr/lib/jvm/java-21-openjdk-arm64" ]; then
  export JAVA_HOME="/usr/lib/jvm/java-21-openjdk-arm64"
fi
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"

echo "==> [2/4] Setting up Android SDK command-line tools in $SDK_DIR..."
mkdir -p "$SDK_DIR/cmdline-tools"
SDKMANAGER="$SDK_DIR/cmdline-tools/latest/bin/sdkmanager"

if [ ! -x "$SDKMANAGER" ]; then
  TMP_ZIP="$(mktemp --suffix=.zip)"
  TMP_DIR="$(mktemp -d)"
  trap 'rm -rf "$TMP_ZIP" "$TMP_DIR"' EXIT
  curl -fL "$CMDLINE_TOOLS_URL" -o "$TMP_ZIP"
  unzip -q "$TMP_ZIP" -d "$TMP_DIR"
  rm -rf "$SDK_DIR/cmdline-tools/latest"
  mv "$TMP_DIR/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
  rm -rf "$TMP_ZIP" "$TMP_DIR"
  trap - EXIT
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"

echo "==> [3/4] Installing Android SDK 35 and Build-Tools 35.0.0..."
yes | "$SDKMANAGER" --sdk_root="$SDK_DIR" --licenses >/dev/null || true
"$SDKMANAGER" --sdk_root="$SDK_DIR" \
  "platform-tools" \
  "platforms;android-35" \
  "build-tools;35.0.0"

echo "==> [4/4] Writing $ROOT_DIR/local.properties..."
PROPS_FILE="$ROOT_DIR/local.properties"
if [ -f "$PROPS_FILE" ]; then
  TMP_PROPS="$(mktemp)"
  grep -v '^sdk\.dir=' "$PROPS_FILE" > "$TMP_PROPS" || true
  printf 'sdk.dir=%s\n' "$SDK_DIR" >> "$TMP_PROPS"
  mv "$TMP_PROPS" "$PROPS_FILE"
else
  printf 'sdk.dir=%s\n' "$SDK_DIR" > "$PROPS_FILE"
fi

cat <<EOF

Setup complete!

Next step — build the APK:
  cd "$ROOT_DIR"
  ./scripts/build.sh

Optional — add these to your ~/.bashrc if you want adb / sdkmanager in your PATH:
  export ANDROID_HOME="$SDK_DIR"
  export PATH="\$ANDROID_HOME/platform-tools:\$ANDROID_HOME/cmdline-tools/latest/bin:\$PATH"
EOF
