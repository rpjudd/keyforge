# KeyForge

A fast, **100% offline**, privacy-first Android password generator built with **Kotlin**, **Jetpack Compose**, and **Material Design 3**.

## Features

- **Three Generation Modes**
  - **Random Password** (6–128 characters) with independent toggles for uppercase, lowercase, numbers, and custom symbols
  - **Passphrase** (3–10 words) from a bundled offline English wordlist with selectable separators (`-`, `_`, `.`, space, none), title-casing, and optional embedded number
  - **Numeric PIN** (4–16 digits) with optional no-consecutive-repeats rule
- **Built-in Rule Presets:** One-tap chips for *Strong* (default), *Full ASCII* (all 95 `LC_ALL=C` `[:print:]` characters, with spaces allowed only in the interior), *Passphrase*, *PIN*, *Strict Web*, and *Wi-Fi*
- **Granular Rules & Constraints:**
  - Minimum quotas per character class (uppercase, lowercase, numbers, symbols) with live conflict validation
  - Optional interior spaces (never at the beginning or end)
  - Exclude ambiguous lookalike characters (`0, O, I, l, 1`)
  - Disallow consecutive duplicate characters (`aa`, `11`)
  - Require starting with a letter
  - Custom allowed symbol list and custom excluded characters
- **Saved Rule Profiles:** Save and reuse custom rule configurations locally via Jetpack DataStore (rules only—passwords are never persisted to disk)
- **In-Memory Session History:** Review and re-copy passwords generated in the current session; cleared automatically on app exit or via one tap
- **Security & Ergonomics:**
  - Cryptographically secure generation via `java.security.SecureRandom` + Fisher–Yates shuffling
  - Live entropy calculation (bits) and 5-segment strength indicator
  - Syntax-highlighted monospace output (letters, digits, symbols) + mask/unmask toggle
  - Android 13+ `ClipDescription.EXTRA_IS_SENSITIVE` clipboard flag + configurable auto-clear timer
  - Zero permissions (`INTERNET` not requested)
  - Dark, Light, System, and Android 12+ Material You dynamic color themes

## Screenshots

| Main Generator | Rules & Constraints | Passphrase & Saved Profiles |
| :---: | :---: | :---: |
| ![Main Generator](docs/screenshots/main_generator.jpg) | ![Rules & Constraints](docs/screenshots/rules_constraints.jpg) | ![Passphrase & Saved Profiles](docs/screenshots/passphrase_profiles.jpg) |

## Building & Testing

### Ubuntu 25.04 / 26.04 LTS Quick Setup

On a stock Ubuntu 25.04 or 26.04 machine, install OpenJDK 21, Android Command-Line Tools, `platform-tools` (`adb`), Android SDK 35, and `build-tools;35.0.0` with:

```bash
./scripts/install-ubuntu-toolchain.sh
source ~/.bashrc
```

Run `./scripts/install-ubuntu-toolchain.sh --help` for options (`--sdk-dir`, `--skip-apt`, `--no-shell-rc`, `--force`).

### Build & Test Commands

```bash
# Build debug APK (outputs app/build/outputs/apk/debug/app-debug.apk)
./build.sh

# Run unit tests, build debug APK, install via ADB, and launch on device
./build.sh --test --install --launch

# See all build/install flags (--serial, --release, --clean, --no-daemon)
./build.sh --help
```

Or invoke Gradle directly:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Requires JDK 17 or 21 and Android SDK 35 (`minSdk = 26`, `targetSdk = 35`).
