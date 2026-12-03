#!/usr/bin/env bash
# Install Jupiter IQ on a USB-connected phone, updating in place.
# Backs up the existing app database first and stops if that backup fails.
#
#   scripts/install.sh            install the last debug build
#   scripts/install.sh --build    run tests, build, then install
#   scripts/install.sh path.apk   install a specific APK
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"

if [[ "${1:-}" == "--build" ]]; then
  (cd "$ROOT" && ANDROID_HOME="$SDK" ./gradlew testDebugUnitTest assembleDebug)
elif [[ -n "${1:-}" ]]; then
  APK="$1"
fi

if command -v adb >/dev/null 2>&1; then ADB="$(command -v adb)"; else ADB="$SDK/platform-tools/adb"; fi
if [[ ! -x "$ADB" ]]; then echo "Android Platform Tools (adb) were not found." >&2; exit 1; fi
if [[ ! -f "$APK" ]]; then echo "APK not found: $APK (run with --build first)" >&2; exit 1; fi

# The phone's app only accepts updates signed with the permanent key. Check before touching the phone, because the
# only way past a signature mismatch is uninstalling, which deletes every ride.
EXPECTED_CERT="c30a8b1bc16bb54c2fbcf60366f3f1206abfd1b7259f2ab9e1e2fad11503834a"
APKSIGNER="$(ls -d "$SDK"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)"
if [[ -x "$APKSIGNER" ]]; then
  CERT="$("$APKSIGNER" verify --print-certs "$APK" | awk -F': ' '/Signer #1 certificate SHA-256 digest/ {print $2}')"
  if [[ "$CERT" != "$EXPECTED_CERT" ]]; then
    echo "This APK is not signed with the Jupiter IQ key (got ${CERT:-no signature}). Not installing." >&2
    echo "Do not uninstall the app to get past this: that deletes its data. Restore the signing key and rebuild." >&2
    exit 1
  fi
else
  echo "apksigner not found; skipping the signing key check." >&2
fi

mapfile -t DEVICES < <("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')
if [[ ${#DEVICES[@]} -ne 1 ]]; then echo "Connect and unlock exactly one USB-debugging phone, then run this again." >&2; "$ADB" devices; exit 1; fi
SERIAL="${DEVICES[0]}"

BACKUP_DIR="$ROOT/outputs/backups"
BACKUP="$BACKUP_DIR/jupiter-iq-$(date +%Y%m%d-%H%M%S).db"
if "$ADB" -s "$SERIAL" shell pm path com.jupiteriq.app >/dev/null 2>&1; then
  mkdir -p "$BACKUP_DIR"
  # Copy on the phone, then pull: streaming the file through exec-out stalls on weak Wi-Fi debugging links.
  TMP=/data/local/tmp/jupiter-iq-backup.db
  fail() { rm -f "$BACKUP"; echo "Existing database backup was unavailable; installation stopped." >&2; exit 1; }
  "$ADB" -s "$SERIAL" shell "run-as com.jupiteriq.app cat databases/jupiter_iq.db > $TMP" || fail
  "$ADB" -s "$SERIAL" pull "$TMP" "$BACKUP" >/dev/null || fail
  REMOTE_MD5="$("$ADB" -s "$SERIAL" shell md5sum "$TMP" | awk '{print $1}')"
  [[ "$REMOTE_MD5" == "$(md5sum "$BACKUP" | awk '{print $1}')" ]] || fail
  "$ADB" -s "$SERIAL" shell rm -f "$TMP"
  echo "Existing Jupiter IQ data backed up to $BACKUP"
fi

"$ADB" -s "$SERIAL" install -r "$APK"
"$ADB" -s "$SERIAL" shell am start -n com.jupiteriq.app/.MainActivity
echo "Jupiter IQ installed in place. Existing application data was preserved."
