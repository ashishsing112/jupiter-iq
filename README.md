# Jupiter IQ

An independent Android companion app for the **TVS Jupiter 125 SmartXonnect** scooter. It is a local-first alternative to TVS Connect, with no account and no cloud.

It records rides automatically using GPS, keeps ride history and fuel records, and reads the scooter's own odometer, speed, fuel economy and range over Bluetooth.

> **Status:** alpha, in personal real-world testing. GPS ride tracking works, and scooter telemetry works when the opt-in status heartbeat is on (see [Bluetooth](#bluetooth)).

## Features

| Area | State |
|---|---|
| Automatic ride start/stop on the scooter's speedometer, or GPS without it | Implemented (speedometer-driven since v0.14.1), road validation ongoing |
| Background foreground service with GPS watchdog | Implemented |
| Ride history with day, week and month totals | Implemented (v0.10.0) |
| Route map coloured by speed, and speedometer vs GPS chart, per ride | Implemented (v0.10.0), offline with no map tiles |
| Fuel records and Trip A distance checks | Implemented |
| JSON export of all data | Implemented |
| Backup and restore of all data and settings inside the app | Implemented (v0.11.0, settings v0.11.1) |
| Raw Bluetooth capture and frame statistics | Implemented (v0.7) |
| Opt-in TVS phone-status heartbeat | Implemented, road-tested 30 Nov 2026 (v0.7.1) |
| Scooter odometer, speed, range and fuel economy | Implemented (v0.8.0); odometer, range and economy verified against the dashboard |
| Ride distance from the scooter odometer, beside GPS | Implemented (v0.8.0) |
| Fuel mileage (full tank to full tank), cost per km, odometer filled in from the scooter | Implemented (v0.12.0); first measured 31.7 km/l on 5 Dec 2026 |
| Ride-focused dashboard with plain-word status and fix-it warnings; settings and tools under More | Implemented (v0.13.0) |
| Choosing another scooter from a Bluetooth scan | Implemented (v0.14.0); decoding checked on the original scooter only |
| Navigation: Google Maps directions from the app | Implemented (v0.15.0) |
| Turn arrows on the scooter's cluster, from Google Maps | Implemented (v0.16.0), opt-in; not yet seen on the cluster ([notes](docs/JUPITER-IQ-NAVIGATION-RESEARCH.md)) |
| Phone battery, signal, network type and missed calls on the cluster | Implemented (v0.17.0), opt-in; not yet seen on the cluster |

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

### Signing key

Every build, debug and release, is signed with one permanent key at `~/.config/jupiter-iq/signing.keystore` (override with `-Pjiq.keystore=path` or `JIQ_KEYSTORE`). It began as this laptop's Android debug key, so its passwords are the debug defaults, and it carries the certificate the phone's app was first installed with:

```
SHA-256 c3:0a:8b:1b:c1:6b:b5:4c:2f:bc:f6:03:66:f3:f1:20:6a:bf:d1:b7:25:9f:2a:b9:e1:e2:fa:d1:15:03:83:4a
```

**Keep a copy of the keystore off this laptop.** Android installs an update only if it is signed with the same key, so without this file no build can update the app: the only way forward would be uninstalling, which deletes its data. The build stops with an error if the key is missing, and `scripts/install.sh` refuses any APK not signed with this certificate. On a new laptop, put the file back at the path above before building.

### Backup and restore

On **More**, **Back up data** saves the whole database as one `.db` file wherever you choose (Downloads, a cloud drive). **Restore backup** replaces everything on the phone with a chosen backup after showing what each side holds; monitoring must be off. The file is checked first (that it is a Jupiter IQ database, undamaged and not from a newer app version), older backups are upgraded to the current schema, and the replacement happens in one transaction. A copy of the data from before the last restore is kept inside the app. Backups are ordinary SQLite files, so `tools/ride_data_server.py` can read them with `JIQ_DB=path`.

Since v0.11.1 a backup also carries the app's settings (status heartbeat and overspeed limit, GPS mode, speed source, scooter address, and a Trip A check in progress), and restoring applies them. Monitoring is never restored: turn it on yourself once permissions are granted. Backups made with v0.11.0 restore the data and leave the phone's settings alone.

**Moving to a new phone:** back up on the old phone, copy the file across, install the APK on the new phone, then **Restore backup**. Afterwards grant the permissions when turning on monitoring, and allow unrestricted battery use (Battery and background settings). The scooter needs no pairing. Stop monitoring on the old phone: two phones compete for the scooter's single Bluetooth connection.

## Bluetooth

The app talks to the cluster's custom GATT service `5456534D-5647-5341-5342-454E544F5251`.

- **Default:** observation only. The only write is the standard notification subscription (CCCD).
- **Optional status heartbeat:** under *Bluetooth intelligence*, the app can send the 20-byte `5B 4A` phone-status packet once a second. It carries time, date and the overspeed alert limit, laid out the way TVS Connect builds it. The scooter streams telemetry only after receiving it. It is off by default.
- Every Bluetooth payload the app can see, incoming and outgoing, is stored raw before any decoding.
- **Which scooter:** monitoring looks for one Bluetooth address, the original scooter's `9A:3E:C9:64:E0:58` unless another is chosen under *More → Choose scooter*. That screen scans for 15 seconds with monitoring off, lists likely scooters first (TVS service advertised, or a TVS/Jupiter/Ntorq name), and saves the tapped one; *Switch back* returns to the previous address. All scooters share one ride and fuel history, and the decoding below has only been checked on the original scooter.
- No odometer, calibration, firmware, diagnostic or vehicle-control commands are implemented.

Decoded fields: odometer (`5A 10` bytes 4–5 ÷ 10), speed (`5A 10` byte 2), average economy (`5A 19` byte 8) and range (`5A 19` byte 12). See the [protocol evidence register](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) for how each was checked.

## Ride data on the laptop

`tools/ride_data_server.py` copies the app's database from the phone over adb, by USB or wireless debugging, and answers questions from that copy. It needs only Python 3, and never writes to the phone's data.

- **MCP server for Claude:** `.mcp.json` registers it as `jupiter-iq` for Claude Code in this folder. Approve it once when a session starts. Its tools:
  - `sync_from_phone` copies the newest data from the phone.
  - `import_export` loads an app export instead.
  - `list_rides`, `get_ride` and `get_ride_track` (JSON, GeoJSON or GPX) give rides and their routes.
  - `get_ride_speeds` compares GPS speed with the speedometer.
  - `get_diagnostics` returns diagnostic events.
  - `query_sql` runs read-only SQL.
- **HTTP API:** `python3 tools/ride_data_server.py --http 8765` serves JSON on `http://127.0.0.1:8765`. It answers only on this laptop. Routes:
  - `GET`: `/status`, `/rides`, `/rides/{id}`, `/rides/{id}/track?format=gpx`, `/rides/{id}/speeds`, `/diagnostics?ride_id=`
  - `POST`: `/sync`, `/import`, and `/sql` with a body of `{"sql": "..."}`
- **Without adb:** export from the app and put the file in `~/Downloads`. Then `import_export` (or `python3 tools/ride_data_server.py import`) loads the newest `jupiter-iq-export-*.json`.
- **Command line:** `python3 tools/ride_data_server.py sync` copies the database and prints a summary.

The copy is kept at `outputs/phone/jupiter-iq-latest.db`. Until the first sync, answers come from the newest install backup.

## Repository layout

```
app/              Android app module (Java, no runtime dependencies)
docs/             Project context, protocol notes, changelogs, ride notes, release checksums
scripts/          install.sh: back up the phone database and install the debug build
tools/            ride_data_server.py: MCP server and localhost API over the phone's ride data
                  btsnoop_nav.py: decodes TVS Connect's navigation frames from a Bluetooth snoop log
legacy/v0.5/      Earlier v0.5 Bluetooth experiment app, kept for reference
```

Key documents:

- [Master project context](docs/JUPITER-IQ-MASTER-CONTEXT.md): full history, findings, roadmap and development rules
- [BLE protocol evidence](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) and [capture architecture](docs/JUPITER-IQ-BLE-CAPTURE-ARCHITECTURE.md)
- [v0.13.0 changelog](docs/JUPITER-IQ-v0.13.0-CHANGELOG.md) (earlier changelogs are in `docs/`)

APKs, phone databases and photos are deliberately not committed.

## Disclaimer

This is an unofficial personal project, not affiliated with or endorsed by TVS Motor Company. Use it at your own risk, and never interact with the app while riding.
