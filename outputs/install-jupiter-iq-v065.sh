#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
APK="$SCRIPT_DIR/jupiter-iq-v06.5-reliability-debug.apk"

if command -v adb >/dev/null 2>&1; then
  ADB="$(command -v adb)"
elif [[ -x /home/cdot/Android/Sdk/platform-tools/adb ]]; then
  ADB=/home/cdot/Android/Sdk/platform-tools/adb
else
  echo "adb was not found. Install Android SDK Platform Tools or add adb to PATH." >&2
  exit 1
fi

if [[ ! -f "$APK" ]]; then
  echo "APK not found: $APK" >&2
  exit 1
fi

"$ADB" start-server
DEVICE_COUNT=$("$ADB" devices | awk 'NR>1 && $2=="device" {count++} END {print count+0}')
if [[ "$DEVICE_COUNT" -ne 1 ]]; then
  echo "Connect exactly one unlocked Android phone with USB debugging authorised, then run this script again." >&2
  "$ADB" devices -l
  exit 1
fi

"$ADB" install -r "$APK"
"$ADB" shell monkey -p com.jupiteriq.app -c android.intent.category.LAUNCHER 1 >/dev/null
echo "Jupiter IQ v0.6.5 installed as an in-place update; existing app data was preserved."
