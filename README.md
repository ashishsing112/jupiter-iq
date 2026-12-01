# Jupiter IQ

An independent Android companion app for the **TVS Jupiter 125 SmartXonnect** scooter. It is a local-first alternative to TVS Connect, with no account and no cloud.

It records rides automatically using GPS, keeps ride history and fuel records, and reads the scooter's own odometer, speed, fuel economy and range over Bluetooth.

> **Status:** alpha, in personal real-world testing. GPS ride tracking works, and scooter telemetry works when the opt-in status heartbeat is on (see [Bluetooth](#bluetooth)).

## Features

| Area | State |
|---|---|
| Automatic ride start/stop (GPS + Bluetooth link) | Implemented, road validation ongoing |
| Background foreground service with GPS watchdog | Implemented |
| Ride history, distance, duration, max speed | Implemented |
| Fuel records and Trip A distance checks | Implemented |
| JSON export of all data | Implemented |
| Raw Bluetooth capture and frame statistics | Implemented (v0.7) |
| Opt-in TVS phone-status heartbeat | Implemented, road-tested 30 Nov 2026 (v0.7.1) |
| Scooter odometer, speed, range and fuel economy | Implemented (v0.8.0); odometer, range and economy verified against the dashboard |
| Ride distance from the scooter odometer, beside GPS | Implemented (v0.8.0) |
| Fuel analytics, navigation, cluster turn-by-turn | Planned |

## Build

Requirements: Java 17, Android SDK Platform 35 and Build Tools 35.

```bash
ANDROID_HOME=$HOME/Android/Sdk ./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It needs Android 12 (API 31) or newer. The repository root opens directly in Android Studio.

To install on a phone connected over USB with debugging enabled:

```bash
scripts/install.sh --build
```

The script backs up the app's existing database to `outputs/backups/` and then updates in place, keeping ride data.

## Bluetooth

The app talks to the cluster's custom GATT service `5456534D-5647-5341-5342-454E544F5251`.

- **Default:** observation only. The only write is the standard notification subscription (CCCD).
- **Optional status heartbeat:** under *Bluetooth intelligence*, the app can send the 20-byte `5B 4A` phone-status packet once a second. It carries time, date and the overspeed alert limit, laid out the way TVS Connect builds it. The scooter streams telemetry only after receiving it. It is off by default.
- Every Bluetooth payload the app can see, incoming and outgoing, is stored raw before any decoding.
- No odometer, calibration, firmware, diagnostic or vehicle-control commands are implemented.

Decoded fields: odometer (`5A 10` bytes 4–5 ÷ 10), speed (`5A 10` byte 2), average economy (`5A 19` byte 8) and range (`5A 19` byte 12). See the [protocol evidence register](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) for how each was checked.

## Repository layout

```
app/              Android app module (Java, no runtime dependencies)
docs/             Project context, protocol notes, changelogs, ride notes, release checksums
scripts/          install.sh: back up the phone database and install the debug build
legacy/v0.5/      Earlier v0.5 Bluetooth experiment app, kept for reference
```

Key documents:

- [Master project context](docs/JUPITER-IQ-MASTER-CONTEXT.md): full history, findings, roadmap and development rules
- [BLE protocol evidence](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) and [capture architecture](docs/JUPITER-IQ-BLE-CAPTURE-ARCHITECTURE.md)
- [v0.8.0 changelog](docs/JUPITER-IQ-v0.8.0-CHANGELOG.md) (earlier changelogs are in `docs/`)

APKs, phone databases and photos are deliberately not committed.

## Disclaimer

This is an unofficial personal project, not affiliated with or endorsed by TVS Motor Company. Use it at your own risk, and never interact with the app while riding.
