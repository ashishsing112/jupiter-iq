# Jupiter IQ v0.6 MVP Alpha

This build turns the v0.5 BLE validation project into an offline, foreground ride monitor. It keeps the known working Jupiter BLE service, characteristic, MTU, subscription, and bonding/discovery sequence, but deliberately removes the v0.5 periodic status transmission. No TX characteristic writes or scooter-setting commands are present in the v0.6 monitoring path.

The original uploaded source is preserved unchanged at `legacy-v0.5/jupiter-v05-source.tar.gz`. This package builds in its own directory and does not overwrite `~/jupiter-iq/android`.

## Build and install on Ubuntu

Prerequisites: Java 17+, Android SDK Platform 35, Android Build Tools 35, and USB debugging enabled on the phone.

```bash
tar -xzf jupiter-iq-v06-mvp-alpha-source.tar.gz
cd jupiter-iq-v06-mvp-alpha
chmod +x build-install.sh android/gradlew
./build-install.sh
./build-install.sh --install
```

If the SDK is not under `~/Android/Sdk`:

```bash
ANDROID_SDK_ROOT=/your/android/sdk ./build-install.sh --install
```

The APK is produced at `android/app/build/outputs/apk/debug/app-debug.apk`. A prebuilt debug APK is also included in the release folder for convenience. Android Studio is not required.

## First use

1. Open Jupiter IQ and tap **Enable ride monitoring**.
2. Grant nearby-device/Bluetooth, precise location, and notification permissions.
3. Keep Bluetooth and phone location enabled. A permanent low-priority notification confirms that monitoring is active.
4. Ride normally. Recording begins after two GPS samples above about 5 km/h and ends after about three minutes without detected movement.
5. Use **Ride history**, **Fuel records**, or **Export all data** from the dashboard.

The default scooter address is the address used by v0.5 (`9A:3E:C9:64:E0:58`). It is stored as the `scooter_address` preference so a future settings screen can safely change it; v0.6 does not scan/connect to unrelated devices.

## Implemented MVP scope

- Android Java foreground service that remains active when the dashboard closes
- GPS speed, route points, distance, duration, max speed, and automatic ride detection
- Local SQLite tables for rides, route points, raw BLE telemetry, and fuel refills
- Dashboard, ride history, refill entry/history, and complete streaming JSON export
- Automatic BLE scan, reconnect backoff, bonding wait, service discovery, MTU request, and passive notification subscription
- Raw timestamped telemetry plus a provisional `5A10` byte-2 speed candidate for later GPS comparison
- No account, server, analytics, or internet permission

## Verification boundaries

Verified here:

- The supplied archive was inspected before modification.
- v0.6 compiles successfully with Gradle 8.9, Android Gradle Plugin 8.7.3, Java 17, and Android SDK 35.
- The packaged manifest and code contain the required foreground-service, GPS, Bluetooth, notification, SQLite, export, and reconnection paths.
- There is no application call that writes to the scooter TX characteristic. The only remote GATT write is the standard CCCD notification subscription (`0100`), required to receive telemetry; it does not change a scooter setting.

Not verified without the phone/scooter:

- Real-world BLE reconnection timing across the phone vendor's battery policies
- Background GPS continuity, GPS distance accuracy, and automatic ride thresholds on actual rides
- Whether the scooter requires v0.5's phone-status heartbeat before it emits telemetry for longer sessions
- Exact BLE values beyond the observed `5A10` speed candidate; odometer, fuel, range, RPM, and mileage are not displayed as facts
- Upgrade behavior over the existing debug signature if the earlier APK was signed differently

If Android refuses `adb install -r` because the old APK has a different signature, uninstall the old package only after exporting anything you need from it, then install this APK. Uninstalling deletes that app's private data.

## Module map

- `MainActivity`: dashboard, permissions, navigation, and export destination
- `RideMonitoringService`: foreground lifecycle, GPS sampling, ride session state
- `BleManager`: passive v0.5-compatible BLE discovery/subscription and reconnect
- `RideDetector`: movement thresholds and automatic ride boundaries
- `RideDatabase`: SQLite persistence and summaries
- `TelemetryDecoder`: explicitly provisional, versionable packet interpretation
- `HistoryActivity` / `FuelActivity`: local ride and refill records
- `ExportManager`: streaming JSON export, including raw packets and verification metadata
