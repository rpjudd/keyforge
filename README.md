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

## Building on Stock Ubuntu (24.04 / 25.04 / 26.04)

No Android Studio or GitHub Actions required. Everything builds locally from a fresh Ubuntu install in two commands:

```bash
git clone https://github.com/rpjudd/keyforge.git
cd keyforge

# 1. One-time setup: installs OpenJDK 21, build tools, Android SDK 35,
#    and Build-Tools 35.0.0
./scripts/setup-ubuntu.sh

# 2. Build the debug APK (uses bundled ./gradlew)
./scripts/build.sh
```

The compiled APK will be at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Installing on Your Android Device
With USB debugging enabled (or Wireless Debugging via `adb pair` / `adb connect`):
```bash
./scripts/build.sh install
```
Or copy `app/build/outputs/apk/debug/app-debug.apk` to your phone and open it directly.

### Other Build Commands
```bash
./scripts/build.sh debug     # Build debug APK (default)
./scripts/build.sh install   # Build debug APK, adb install -r, and launch
./scripts/build.sh release   # Build unsigned release APK
./scripts/build.sh clean     # Clean Gradle build caches
```

### Running Tests
```bash
./gradlew testDebugUnitTest
```

Requires JDK 17 or 21 and Android SDK 35 (`minSdk = 26`, `targetSdk = 35`).
