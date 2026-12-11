# Jupiter IQ

An independent Android companion app for the **TVS Jupiter 125 SmartXonnect** scooter. It is a local-first alternative to TVS Connect, with no account and no cloud.

It records rides automatically and reads the scooter's own speed, odometer, engine data, fuel economy and range over Bluetooth. It keeps ride history, stats and fuel records, and sends Google Maps turn arrows to the scooter's display.

> **Status:** alpha, v0.31.2, in personal real-world testing. Ride recording, scooter telemetry (with the opt-in status heartbeat, see [Bluetooth](#bluetooth)) and turn arrows on the cluster work on the road.

## Features

| Area | State |
|---|---|
| Automatic ride start and stop on the scooter's speedometer, or GPS without it | Implemented. Without the scooter connected, a ride starts only at 15 km/h on two GPS fixes, so walks aren't recorded (v0.30.1) |
| Monitoring always on: opening the app starts it; a background service with a GPS watchdog | Implemented (v0.18.0) |
| "Let TVS Connect use the scooter" for 30 min to 2 h, still recording by GPS | Implemented (v0.20.0) |
| Home: trip card (today, week, month), riding streak, last seven days, next odometer milestone, last ride | Implemented (v0.19.0, trip card v0.21.0) |
| Riding screen: speed gauge, distance, time, range, top and average speed, RPM, throttle, live economy, engine and air temperature, battery voltage | Implemented (v0.19.0, engine data v0.23.0) |
| Rides: every ride by day; Ride saved and Ride details with route map, figures and speed, engine and temperature charts | Implemented (v0.10.0, redesigned v0.28.0) |
| Mark a ride as "Not a ride" (a walk, say), with Undo; it is left out of totals, stats and streaks | Implemented (v0.31.0–v0.31.2) |
| Stats tab: week, month or all time; time stopped, best-economy speed, engine warm-up; Detailed stats | Implemented (v0.25.0–v0.27.0) |
| Route maps on OpenStreetMap tiles, cached on the phone; can be switched off | Implemented (v0.22.0) |
| Light and dark themes (System, Light or Dark in Settings) and an icon tab bar | Implemented (v0.29.0, v0.30.0) |
| Scooter odometer, speed, range, economy, RPM, throttle, temperatures, battery, idle-stop count, service and fault codes | Implemented (v0.8.0, v0.23.0); odometer, range and economy checked against the dashboard |
| Ride distance from the scooter odometer, beside GPS | Implemented (v0.8.0) |
| Fuel mileage (full tank to full tank), cost per km, odometer filled in from the scooter | Implemented (v0.12.0); first measured 31.7 km/l on 5 Dec 2026 |
| Navigation: Google Maps directions from the app, with turn arrows on the scooter's cluster | Implemented (v0.15.0, v0.16.0); arrows seen on the cluster |
| Phone battery, signal, network type and missed calls on the cluster | Implemented (v0.17.0), opt-in; not yet confirmed on the cluster |
| Backup and restore of all data and settings; JSON export; Free up space | Implemented (v0.11.0, Free up space v0.24.0) |
| Choosing another scooter from a Bluetooth scan | Implemented (v0.14.0); decoding checked on the original scooter only |
| Raw Bluetooth research log and frame statistics | Implemented (v0.7); off by default since v0.24.0 |

The tabs are **Home · Rides · Stats · Navigate · More**. More holds the fuel log, lending the scooter to TVS Connect, **Your data**, **Settings**, **Advanced** and **Stop monitoring and exit**.

## Build

Requirements: Java 17, Android SDK Platform 35 and Build Tools 35.

```bash
ANDROID_HOME=$HOME/Android/Sdk ./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It needs Android 12 (API 31) or newer. The repository root opens directly in Android Studio.

To install on a phone connected over USB or wireless debugging:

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

### Your data: backup, restore and space

Under **More → Your data**:

- **Back up** saves the whole database as one `.db` file wherever you choose (Downloads, a cloud drive). Home warns when there has been no backup for two weeks.
- **Restore a backup** replaces everything on the phone after showing what each side holds. Turn monitoring off first in **More → Settings**.
  - The file is checked first: that it's a Jupiter IQ database, undamaged and not from a newer app version.
  - Older backups are upgraded to the current schema (9), and the replacement happens in one transaction.
- **Export all data** writes one JSON file.
- **Free up space** deletes the raw Bluetooth research log and a restore's leftover copy, then compacts the database. Rides, routes and scooter readings stay. On 10 Dec 2026 this took the app from 169 MB to about 30 MB.

Backups are ordinary SQLite files, so `tools/ride_data_server.py` can read them with `JIQ_DB=path`. A backup also carries the app's settings: status heartbeat and overspeed limit, GPS mode, speed source, scooter address, and a Trip A check in progress. Restoring applies them. Monitoring is never restored; it turns on the next time the app is opened. Backups made with v0.11.0 restore the data and leave the phone's settings alone.

**Moving to a new phone:**

1. Back up on the old phone and copy the file across.
2. Install the APK on the new phone, then **Restore a backup**.
3. Open the app, grant its permissions, and allow unrestricted battery use (**More → Settings → Battery and background**).

The scooter needs no pairing. Use **Stop monitoring and exit** on the old phone: two phones compete for the scooter's single Bluetooth connection.

### Network and privacy

Nothing leaves the phone unless you export or back it up. The only network use is OpenStreetMap map tiles for the area a ride map shows, never the rides themselves. Tiles are cached for 30 days, and **More → Settings → Maps under routes** turns them off.

Phone-state and call-log permissions are used only for the optional phone status on the cluster.

## Bluetooth

The app talks to the cluster's custom GATT service `5456534D-5647-5341-5342-454E544F5251`.

- **Default:** observation only. The only write is the standard notification subscription (CCCD).
- **Optional status heartbeat** (**More → Advanced → Bluetooth intelligence**): the app sends the 20-byte `5B 4A` phone-status packet once a second.
  - It carries time, date and the overspeed alert limit, laid out the way TVS Connect builds it.
  - The scooter streams telemetry only after receiving it, and drops a silent link about 11 s after connecting, so the first heartbeat goes 300 ms after subscribing.
  - The heartbeat is off by default. Optional phone status adds battery, signal, network type and missed calls.
- **Turn arrows:** with navigation on, the next turn from Google Maps' navigation notification is sent to the cluster as a `5A 4E` frame, using TVS Connect's pictogram codes.
- **TVS Connect:** the scooter talks to one app at a time. **More → Let TVS Connect use the scooter** frees it for 30 minutes to 2 hours while rides keep recording by GPS.
- **Which scooter:** monitoring looks for one Bluetooth address, the original scooter's `9A:3E:C9:64:E0:58` unless another is chosen under **More → Advanced → Choose scooter**.
  - That screen scans for 15 seconds with monitoring off and lists likely scooters first: TVS service advertised, or a TVS/Jupiter/Ntorq name.
  - All scooters share one ride and fuel history, and the decoding below has only been checked on the original scooter.
- **Raw log:** the raw research log of every payload is off by default since v0.24.0. Decoded scooter frames are always kept. The raw log can be switched on in Bluetooth intelligence.
- No odometer, calibration, firmware, diagnostic or vehicle-control commands are implemented.

**Decoded fields** (0-based bytes), from TVS Connect's Jupiter frame parsers:

| Frame | Fields |
|---|---|
| `5A 10` | speed (byte 2), odometer (bytes 3–5 ÷ 10), throttle (byte 10 ÷ 2 %), RPM (bytes 17–18) |
| `5A 18` | intake air (byte 7 − 40 °C), engine temperature (byte 8 − 40 °C), battery (byte 11 × 0.1 V) |
| `5A 19` | average economy (byte 8), instant economy (byte 9), range (bytes 11–12), idle start-stop count (bytes 15–17) |
| `5A 11` | service reminder (byte 4), fault code (byte 8) |

See the [protocol evidence register](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) for how each was checked.

## Ride data on the laptop

`tools/ride_data_server.py` copies the app's database from the phone over adb, by USB or wireless debugging, and answers questions from that copy. It needs only Python 3, and never writes to the phone's data.

- **MCP server for Claude:** `.mcp.json` registers it as `jupiter-iq` for Claude Code in this folder. Approve it once when a session starts. Its tools:
  - `sync_from_phone` copies the newest data from the phone.
  - `import_export` loads an app export instead.
  - `list_rides`, `get_ride` and `get_ride_track` (JSON, GeoJSON or GPX) give rides and their routes. Rides marked as not a ride show `marked_walk: true`.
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
app/              Android app module (Java, no runtime libraries)
docs/             Project context, protocol notes, changelogs, ride notes, third-party notices
scripts/          install.sh: back up the phone database and install the debug build
tools/            ride_data_server.py: MCP server and localhost API over the phone's ride data
                  btsnoop_nav.py: decodes TVS Connect's navigation frames from a Bluetooth snoop log
legacy/v0.5/      Earlier v0.5 Bluetooth experiment app, kept for reference
```

Key documents:

- [Master project context](docs/JUPITER-IQ-MASTER-CONTEXT.md): full history, findings, roadmap and development rules
- [BLE protocol evidence](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) and [capture architecture](docs/JUPITER-IQ-BLE-CAPTURE-ARCHITECTURE.md)
- [v0.31.0 changelog](docs/JUPITER-IQ-v0.31.0-CHANGELOG.md), covering v0.31.0–v0.31.2. Earlier changelogs are in `docs/`.
- [Third-party notices](docs/THIRD-PARTY-NOTICES.md): Material Symbols tab icons (Apache 2.0) and OpenStreetMap tiles

APKs, phone databases and photos are deliberately not committed.

## Disclaimer

This is an unofficial personal project, not affiliated with or endorsed by TVS Motor Company. Use it at your own risk, and never interact with the app while riding.
