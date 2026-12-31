#!/usr/bin/env bash
#
# Install the Android build toolchain for KeyForge on stock Ubuntu 25.04 or 26.04 LTS.
#
# Installs:
#   - OpenJDK 21 (compatible with Gradle 8.9, AGP 8.6.1, Kotlin 2.0.21)
#   - Core CLI prerequisites (curl, unzip, git, ca-certificates)
#   - Android SDK Command-Line Tools (SHA-1 verified)
#   - Android SDK platform-tools (adb), platforms;android-35, build-tools;35.0.0
#   - Repo local.properties (sdk.dir) and shell PATH/JAVA_HOME/ANDROID_HOME exports
#
# Safe to re-run (idempotent).

set -euo pipefail

readonly CMDLINE_TOOLS_URL_DEFAULT="https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip"
readonly CMDLINE_TOOLS_SHA1_DEFAULT="004febf4fc1c08a429c3a8bb9811ce5b48c69652"
readonly ANDROID_COMPILE_SDK="35"
readonly ANDROID_BUILD_TOOLS="35.0.0"

readonly RC_BEGIN="# >>> KeyForge Android toolchain >>>"
readonly RC_END="# <<< KeyForge Android toolchain <<<"

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd)"

SDK_DIR="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
CMDLINE_TOOLS_URL="$CMDLINE_TOOLS_URL_DEFAULT"
CMDLINE_TOOLS_SHA1="$CMDLINE_TOOLS_SHA1_DEFAULT"
UPDATE_SHELL_RC=true
WRITE_LOCAL_PROPERTIES=true
SKIP_APT=false
FORCE_DOWNLOAD=false

usage() {
    cat <<EOF
Usage: $(basename "$0") [OPTIONS]

Install the Android build toolchain required to build and test KeyForge on
stock Ubuntu 25.04 (Plucky) or Ubuntu 26.04 LTS (Resolute).

Options:
  --sdk-dir <path>         Android SDK install directory
                           (default: \$ANDROID_SDK_ROOT, \$ANDROID_HOME, or \$HOME/Android/Sdk)
  --skip-apt               Skip 'sudo apt-get' package installation
  --no-shell-rc            Do not modify ~/.bashrc or ~/.zshrc
  --no-local-properties    Do not write sdk.dir to <repo>/local.properties
  --force                  Re-download Android Command-Line Tools even if present
  --cmdline-tools-url <url> Override Android Command-Line Tools zip URL (disables pinned SHA-1 check)
  -h, --help               Show this help message

Examples:
  ./scripts/install-ubuntu-toolchain.sh
  ./scripts/install-ubuntu-toolchain.sh --sdk-dir /opt/android-sdk
  ./scripts/install-ubuntu-toolchain.sh --skip-apt --no-shell-rc
EOF
}

log_info() { printf '[keyforge] %s\n' "$*"; }
log_warn() { printf '[keyforge] WARNING: %s\n' "$*" >&2; }
log_err()  { printf '[keyforge] ERROR: %s\n' "$*" >&2; }

parse_args() {
    while [[ $# -gt 0 ]]; do
        case "$1" in
            --sdk-dir)
                [[ $# -ge 2 ]] || { log_err "--sdk-dir requires a path"; exit 2; }
                SDK_DIR="$2"
                shift 2
                ;;
            --skip-apt)
                SKIP_APT=true
                shift
                ;;
            --no-shell-rc)
                UPDATE_SHELL_RC=false
                shift
                ;;
            --no-local-properties)
                WRITE_LOCAL_PROPERTIES=false
                shift
                ;;
            --force)
                FORCE_DOWNLOAD=true
                shift
                ;;
            --cmdline-tools-url)
                [[ $# -ge 2 ]] || { log_err "--cmdline-tools-url requires a URL"; exit 2; }
                CMDLINE_TOOLS_URL="$2"
                CMDLINE_TOOLS_SHA1=""
                shift 2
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

check_platform() {
    if [[ "$(uname -s)" != "Linux" ]]; then
        log_err "This script is intended for Linux (Ubuntu 25.04 / 26.04)."
        exit 1
    fi

    local arch
    arch="$(uname -m)"
    if [[ "$arch" != "x86_64" ]]; then
        log_warn "Detected architecture '$arch'. Android build-tools (aapt2) Linux binaries require x86_64."
    fi

    if [[ -r /etc/os-release ]]; then
        # shellcheck disable=SC1091
        source /etc/os-release
        if [[ "${ID:-}" == "ubuntu" ]]; then
            case "${VERSION_ID:-}" in
                25.04|26.04)
                    log_info "Detected supported OS: ${PRETTY_NAME:-Ubuntu $VERSION_ID}"
                    ;;
                *)
                    log_warn "Detected ${PRETTY_NAME:-Ubuntu ${VERSION_ID:-unknown}} (script is tested for Ubuntu 25.04 and 26.04; continuing)."
                    ;;
            esac
        else
            log_warn "Detected ${PRETTY_NAME:-non-Ubuntu Linux}; proceeding assuming apt-get is available."
        fi
    fi
}

install_apt_packages() {
    if [[ "$SKIP_APT" == true ]]; then
        log_info "Skipping apt package installation (--skip-apt)."
        return
    fi

    if ! command -v apt-get >/dev/null 2>&1; then
        log_err "apt-get not found. Re-run with --skip-apt if prerequisites are already installed."
        exit 1
    fi

    local sudo_cmd=()
    if [[ "${EUID:-$(id -u)}" -ne 0 ]]; then
        if ! command -v sudo >/dev/null 2>&1; then
            log_err "sudo is required to install apt packages (or run as root / pass --skip-apt)."
            exit 1
        fi
        sudo_cmd=(sudo)
    fi

    # Install OpenJDK 21 explicitly (Ubuntu 26.04 default-jdk may be newer than Gradle 8.9 supports).
    local packages=(
        ca-certificates
        curl
        git
        openjdk-21-jdk
        unzip
    )

    local missing=()
    local pkg
    for pkg in "${packages[@]}"; do
        if ! dpkg -s "$pkg" >/dev/null 2>&1; then
            missing+=("$pkg")
        fi
    done

    if [[ ${#missing[@]} -eq 0 ]]; then
        log_info "All required apt packages are already installed."
        return
    fi

    log_info "Installing apt packages: ${missing[*]}"
    "${sudo_cmd[@]}" apt-get update -qq
    DEBIAN_FRONTEND=noninteractive "${sudo_cmd[@]}" apt-get install -y --no-install-recommends "${missing[@]}"
}

resolve_java_home() {
    # Prefer OpenJDK 21, then OpenJDK 17 (both fully supported by Gradle 8.9 + AGP 8.6.1).
    local candidates=(
        "/usr/lib/jvm/java-21-openjdk-amd64"
        "/usr/lib/jvm/java-17-openjdk-amd64"
    )
    local dir
    for dir in "${candidates[@]}"; do
        if [[ -x "$dir/bin/java" ]]; then
            JAVA_HOME_RESOLVED="$dir"
            return
        fi
    done

    if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
        JAVA_HOME_RESOLVED="$JAVA_HOME"
        return
    fi

    if command -v java >/dev/null 2>&1; then
        local java_bin
        java_bin="$(readlink -f "$(command -v java)")"
        JAVA_HOME_RESOLVED="$(dirname "$(dirname "$java_bin")")"
        return
    fi

    log_err "No JDK found. Install openjdk-21-jdk (or openjdk-17-jdk) and re-run."
    exit 1
}

install_cmdline_tools() {
    local latest_dir="$SDK_DIR/cmdline-tools/latest"
    local sdkmanager_bin="$latest_dir/bin/sdkmanager"

    if [[ -x "$sdkmanager_bin" && "$FORCE_DOWNLOAD" == false ]]; then
        log_info "Android Command-Line Tools already present at $latest_dir"
        return
    fi

    mkdir -p "$SDK_DIR/cmdline-tools"

    local tmp_dir
    tmp_dir="$(mktemp -d)"
    # Clean up temp staging directory on exit/error.
    trap 'rm -rf "${tmp_dir:-}"' EXIT

    local zip_path="$tmp_dir/cmdline-tools.zip"
    log_info "Downloading Android Command-Line Tools..."
    curl -fL --retry 3 --retry-delay 2 --progress-bar -o "$zip_path" "$CMDLINE_TOOLS_URL"

    if [[ -n "$CMDLINE_TOOLS_SHA1" ]]; then
        log_info "Verifying SHA-1 checksum..."
        printf '%s  %s\n' "$CMDLINE_TOOLS_SHA1" "$zip_path" | sha1sum -c - >/dev/null
    fi

    log_info "Extracting Command-Line Tools to $latest_dir..."
    unzip -q "$zip_path" -d "$tmp_dir/extract"
    rm -rf "$latest_dir"
    mv "$tmp_dir/extract/cmdline-tools" "$latest_dir"

    rm -rf "$tmp_dir"
    trap - EXIT
}

install_sdk_packages() {
    local sdkmanager_bin="$SDK_DIR/cmdline-tools/latest/bin/sdkmanager"
    if [[ ! -x "$sdkmanager_bin" ]]; then
        log_err "sdkmanager not found at $sdkmanager_bin"
        exit 1
    fi

    export JAVA_HOME="$JAVA_HOME_RESOLVED"
    export ANDROID_HOME="$SDK_DIR"
    export ANDROID_SDK_ROOT="$SDK_DIR"
    export PATH="$JAVA_HOME/bin:$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$PATH"

    log_info "Accepting Android SDK licenses..."
    set +o pipefail
    yes | "$sdkmanager_bin" --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
    set -o pipefail

    local sdk_packages=(
        "platform-tools"
        "platforms;android-${ANDROID_COMPILE_SDK}"
        "build-tools;${ANDROID_BUILD_TOOLS}"
    )

    log_info "Installing Android SDK packages: ${sdk_packages[*]}"
    "$sdkmanager_bin" --sdk_root="$SDK_DIR" --install "${sdk_packages[@]}"
}

write_local_properties() {
    if [[ "$WRITE_LOCAL_PROPERTIES" == false ]]; then
        log_info "Skipping local.properties update (--no-local-properties)."
        return
    fi

    if [[ ! -f "$REPO_ROOT/settings.gradle.kts" ]]; then
        log_warn "Repo root ($REPO_ROOT) does not look like KeyForge; skipping local.properties."
        return
    fi

    local props_file="$REPO_ROOT/local.properties"
    local escaped_sdk_dir="${SDK_DIR//\\/\\\\}"

    if [[ -f "$props_file" ]]; then
        local tmp_props
        tmp_props="$(mktemp)"
        grep -v '^sdk\.dir=' "$props_file" >"$tmp_props" || true
        printf 'sdk.dir=%s\n' "$escaped_sdk_dir" >>"$tmp_props"
        mv "$tmp_props" "$props_file"
    else
        printf 'sdk.dir=%s\n' "$escaped_sdk_dir" >"$props_file"
    fi
    log_info "Configured $props_file (sdk.dir=$SDK_DIR)"
}

upsert_rc_block() {
    local rc_file="$1"
    local block
    block="$(cat <<EOF
$RC_BEGIN
export JAVA_HOME="$JAVA_HOME_RESOLVED"
export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="\$ANDROID_HOME"
export PATH="\$JAVA_HOME/bin:\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH"
$RC_END
EOF
)"

    touch "$rc_file"
    local tmp_rc
    tmp_rc="$(mktemp)"
    awk -v begin="$RC_BEGIN" -v end="$RC_END" '
        $0 == begin { skip = 1; next }
        $0 == end   { skip = 0; next }
        !skip       { print }
    ' "$rc_file" >"$tmp_rc"

    # Ensure trailing newline before appending block
    if [[ -s "$tmp_rc" && "$(tail -c1 "$tmp_rc" | wc -l)" -eq 0 ]]; then
        printf '\n' >>"$tmp_rc"
    fi
    printf '%s\n' "$block" >>"$tmp_rc"
    mv "$tmp_rc" "$rc_file"
    log_info "Updated $rc_file"
}

update_shell_profiles() {
    if [[ "$UPDATE_SHELL_RC" == false ]]; then
        log_info "Skipping shell profile update (--no-shell-rc)."
        return
    fi

    upsert_rc_block "$HOME/.bashrc"
    if [[ -f "$HOME/.zshrc" ]]; then
        upsert_rc_block "$HOME/.zshrc"
    fi
}

verify_installation() {
    log_info "Verifying installed toolchain..."
    "$JAVA_HOME_RESOLVED/bin/java" -version
    "$SDK_DIR/platform-tools/adb" --version | head -n 2
    "$SDK_DIR/build-tools/${ANDROID_BUILD_TOOLS}/aapt2" version

    if [[ ! -d "$SDK_DIR/platforms/android-${ANDROID_COMPILE_SDK}" ]]; then
        log_err "Expected Android platform android-${ANDROID_COMPILE_SDK} not found in $SDK_DIR/platforms"
        exit 1
    fi

    cat <<EOF

[keyforge] Toolchain setup complete!
  JAVA_HOME:    $JAVA_HOME_RESOLVED
  ANDROID_HOME: $SDK_DIR

Next steps:
  source ~/.bashrc
  cd "$REPO_ROOT"
  ./gradlew testDebugUnitTest
  ./gradlew assembleDebug
EOF
}

main() {
    parse_args "$@"
    check_platform
    install_apt_packages
    resolve_java_home
    install_cmdline_tools
    install_sdk_packages
    write_local_properties
    update_shell_profiles
    verify_installation
}

main "$@"
