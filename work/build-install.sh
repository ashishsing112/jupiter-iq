#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_PROJECT="$SCRIPT_DIR/android"
SDK_PATH="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"

if [[ ! -x "$ANDROID_PROJECT/gradlew" ]]; then
  echo "Android project not found beside this script." >&2
  exit 1
fi
if [[ ! -d "$SDK_PATH/platforms/android-35" ]]; then
  echo "Android SDK 35 was not found at: $SDK_PATH" >&2
  echo "Set ANDROID_SDK_ROOT to your SDK directory and run again." >&2
  exit 1
fi
if ! command -v java >/dev/null || ! java -version 2>&1 | head -1 | grep -Eq 'version "(17|18|19|20|21|22|23|24|25)'; then
  echo "Java 17 or newer is required." >&2
  exit 1
fi

export ANDROID_HOME="$SDK_PATH"
export ANDROID_SDK_ROOT="$SDK_PATH"
cd "$ANDROID_PROJECT"
./gradlew assembleDebug

APK="$ANDROID_PROJECT/app/build/outputs/apk/debug/app-debug.apk"
echo "Built: $APK"

if [[ "${1:-}" == "--install" ]]; then
  ADB="$SDK_PATH/platform-tools/adb"
  if [[ ! -x "$ADB" ]]; then
    echo "adb was not found at: $ADB" >&2
    exit 1
  fi
  "$ADB" devices
  "$ADB" install -r "$APK"
  echo "Installed Jupiter IQ v0.6 Alpha. Open it on the phone and grant the requested permissions."
else
  echo "To install on a USB-connected phone, rerun: ./build-install.sh --install"
fi
