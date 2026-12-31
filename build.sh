#!/usr/bin/env bash
#
# Build KeyForge APK and optionally install/launch it on a connected device via ADB.
#
# Usage:
#   ./build.sh                 # Build debug APK
#   ./build.sh -t -i           # Run unit tests, build debug APK, and install via ADB
#   ./build.sh -i -l           # Build debug APK, install via ADB, and launch app

set -euo pipefail

readonly APP_PACKAGE="com.keyforge.app"
readonly MAIN_ACTIVITY="com.keyforge.app/.MainActivity"

REPO_ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

BUILD_VARIANT="debug"
RUN_TESTS=false
RUN_CLEAN=false
DO_INSTALL=false
DO_LAUNCH=false
NO_DAEMON=false
ADB_SERIAL=""

usage() {
    cat <<EOF
Usage: $(basename "$0") [OPTIONS]

Build the KeyForge Android APK and optionally install/launch it via ADB.

Options:
  -i, --install            Install the built APK onto a connected device via ADB
  -l, --launch             Launch KeyForge after installing (implies --install)
  -s, --serial <id>        Target a specific ADB device serial (see 'adb devices')
  -t, --test               Run unit tests (testDebugUnitTest) before building
      --release            Build release variant instead of debug
      --clean              Run Gradle clean before building
      --no-daemon          Run Gradle with --no-daemon
  -h, --help               Show this help message

Examples:
  ./build.sh
  ./build.sh --test --install --launch
  ./build.sh -i -s emulator-5554
EOF
}

log_info() { printf '[keyforge] %s\n' "$*"; }
log_err()  { printf '[keyforge] ERROR: %s\n' "$*" >&2; }

parse_args() {
    while [[ $# -gt 0 ]]; do
        case "$1" in
            -i|--install)
                DO_INSTALL=true
                shift
                ;;
            -l|--launch)
                DO_INSTALL=true
                DO_LAUNCH=true
                shift
                ;;
            -s|--serial)
                [[ $# -ge 2 ]] || { log_err "--serial requires a device ID"; exit 2; }
                ADB_SERIAL="$2"
                shift 2
                ;;
            -t|--test)
                RUN_TESTS=true
                shift
                ;;
            --release)
                BUILD_VARIANT="release"
                shift
                ;;
            --clean)
                RUN_CLEAN=true
                shift
                ;;
            --no-daemon)
                NO_DAEMON=true
                shift
                ;;
            -h|--help)
                usage
                exit 0
                ;;
            *)
                log_err "Unknown option: $1"
                usage >&2
                exit 2
                ;;
        esac
    done
}

resolve_environment() {
    # Resolve JAVA_HOME (prefer OpenJDK 21 / 17 for Gradle 8.9 compatibility)
    if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" ]]; then
        local jdk_candidate
        for jdk_candidate in \
            "/usr/lib/jvm/java-21-openjdk-amd64" \
            "/usr/lib/jvm/java-17-openjdk-amd64"; do
            if [[ -x "$jdk_candidate/bin/java" ]]; then
                export JAVA_HOME="$jdk_candidate"
                break
            fi
        done
    fi

    if [[ -n "${JAVA_HOME:-}" && -d "${JAVA_HOME}/bin" ]]; then
        export PATH="${JAVA_HOME}/bin:$PATH"
    fi

    if ! command -v java >/dev/null 2>&1; then
        log_err "Java not found. Run ./scripts/install-ubuntu-toolchain.sh first."
        exit 1
    fi

    # Resolve ANDROID_HOME / ANDROID_SDK_ROOT
    local sdk_dir="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
    if [[ -z "$sdk_dir" && -f "$REPO_ROOT/local.properties" ]]; then
        sdk_dir="$(awk -F= '/^sdk\.dir=/{sub(/^sdk\.dir=/, ""); print; exit}' "$REPO_ROOT/local.properties" | sed 's/\\\\/\\/g')"
    fi
    if [[ -z "$sdk_dir" ]]; then
        local sdk_candidate
        for sdk_candidate in "$HOME/Android/Sdk" "/opt/android-sdk"; do
            if [[ -d "$sdk_candidate/platforms" ]]; then
                sdk_dir="$sdk_candidate"
                break
            fi
        done
    fi

    if [[ -z "$sdk_dir" || ! -d "$sdk_dir" ]]; then
        log_err "Android SDK not found. Run ./scripts/install-ubuntu-toolchain.sh or set ANDROID_HOME."
        exit 1
    fi

    export ANDROID_HOME="$sdk_dir"
    export ANDROID_SDK_ROOT="$sdk_dir"
    if [[ -d "$sdk_dir/platform-tools" ]]; then
        export PATH="$sdk_dir/platform-tools:$PATH"
    fi
}

build_apk() {
    local gradle_tasks=()
    if [[ "$RUN_CLEAN" == true ]]; then
        gradle_tasks+=("clean")
    fi
    if [[ "$RUN_TESTS" == true ]]; then
        gradle_tasks+=("testDebugUnitTest")
    fi
    if [[ "$BUILD_VARIANT" == "release" ]]; then
        gradle_tasks+=("assembleRelease")
    else
        gradle_tasks+=("assembleDebug")
    fi

    local gradle_args=()
    if [[ "$NO_DAEMON" == true ]]; then
        gradle_args+=("--no-daemon")
    fi

    log_info "Running Gradle tasks: ${gradle_tasks[*]}"
    (
        cd "$REPO_ROOT"
        ./gradlew "${gradle_tasks[@]}" "${gradle_args[@]}"
    )

    if [[ "$BUILD_VARIANT" == "release" ]]; then
        APK_PATH="$REPO_ROOT/app/build/outputs/apk/release/app-release.apk"
        if [[ ! -f "$APK_PATH" && -f "$REPO_ROOT/app/build/outputs/apk/release/app-release-unsigned.apk" ]]; then
            APK_PATH="$REPO_ROOT/app/build/outputs/apk/release/app-release-unsigned.apk"
        fi
    else
        APK_PATH="$REPO_ROOT/app/build/outputs/apk/debug/app-debug.apk"
    fi

    if [[ ! -f "$APK_PATH" ]]; then
        log_err "Expected APK not found at $APK_PATH"
        exit 1
    fi

    local apk_size
    apk_size="$(du -h "$APK_PATH" | awk '{print $1}')"
    log_info "Built APK: $APK_PATH ($apk_size)"
}

install_via_adb() {
    if [[ "$DO_INSTALL" == false ]]; then
        return
    fi

    if ! command -v adb >/dev/null 2>&1; then
        log_err "adb not found on PATH. Install Android platform-tools (./scripts/install-ubuntu-toolchain.sh)."
        exit 1
    fi

    if [[ "$APK_PATH" == *-unsigned.apk ]]; then
        log_err "Cannot install unsigned release APK ($APK_PATH). Configure release signing or build debug."
        exit 1
    fi

    local adb_cmd=(adb)
    if [[ -n "$ADB_SERIAL" ]]; then
        adb_cmd+=(-s "$ADB_SERIAL")
    else
        local devices=()
        local unauthorized=()
        local line serial state
        while IFS=$'\t' read -r serial state; do
            [[ -z "$serial" || "$serial" == "List of devices attached" ]] && continue
            case "$state" in
                device)       devices+=("$serial") ;;
                unauthorized) unauthorized+=("$serial") ;;
            esac
        done < <(adb devices | tr -d '\r')

        if [[ ${#devices[@]} -eq 0 ]]; then
            if [[ ${#unauthorized[@]} -gt 0 ]]; then
                log_err "Connected device(s) are unauthorized (${unauthorized[*]}). Unlock your phone and accept the USB debugging prompt."
            else
                log_err "No online Android devices found. Enable USB debugging and check 'adb devices'."
            fi
            log_info "APK is ready at: $APK_PATH"
            exit 1
        elif [[ ${#devices[@]} -gt 1 ]]; then
            log_err "Multiple Android devices connected: ${devices[*]}"
            log_err "Re-run with --serial <id> to select a target device."
            exit 1
        fi
        ADB_SERIAL="${devices[0]}"
        adb_cmd+=(-s "$ADB_SERIAL")
    fi

    log_info "Installing APK on device '$ADB_SERIAL'..."
    "${adb_cmd[@]}" install -r "$APK_PATH"
    log_info "Installed $APP_PACKAGE on '$ADB_SERIAL'."

    if [[ "$DO_LAUNCH" == true ]]; then
        log_info "Launching $MAIN_ACTIVITY..."
        "${adb_cmd[@]}" shell am start -n "$MAIN_ACTIVITY" >/dev/null
    fi
}

main() {
    parse_args "$@"
    resolve_environment
    build_apk
    install_via_adb
}

main "$@"
